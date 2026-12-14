package com.example.data.network

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.domain.event.AuthEventBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Реализация [CookieJar] с персистентным хранением кук аутентификации.
 *
 * ## Архитектура хранения
 * - [cookieStore] (`ConcurrentHashMap`) — быстрое in-memory хранилище для синхронных OkHttp-вызовов.
 * - [DataStore] — персистентное хранилище для восстановления сессии после перезапуска.
 *
 * ## Потокобезопасность
 * ### In-memory слой
 * Все модификации выполняются через [ConcurrentHashMap.compute] — атомарный
 * read-modify-write для ключа, исключающий потерю кук при параллельных `Set-Cookie`.
 *
 * ### Персистентный слой (единственный писатель)
 * И запись, и очистка идут **только** через [persistenceChannel]; обрабатывает их
 * один корутин-актор. Прямых обращений к DataStore в обход канала нет — иначе
 * отложенная запись могла бы выполниться после очистки и «воскресить» куки.
 *
 * Снапшот захватывается **в момент записи**, а не в момент планирования:
 * команда [PersistenceCommand.Save] — это лишь сигнал «состояние изменилось»,
 * поэтому в DataStore всегда попадает актуальное состояние, а не устаревшее.
 *
 * ## Холодный старт
 * [loadLatch] блокирует первый [loadForRequest] до завершения загрузки кук.
 * Без этого первые запросы уходили бы без токена → ложный logout.
 *
 * @param json Экземпляр kotlinx.serialization.Json для сериализации DTO кук.
 * @param dataStore Персистентное хранилище Preferences.
 * @param authEventBus Шина событий аутентификации.
 */
@Singleton
class CustomCookieJar @Inject constructor(
    private val json: Json,
    private val dataStore: DataStore<Preferences>,
    private val authEventBus: AuthEventBus
) : CookieJar {

    /**
     * Команда для актора персистентности.
     *
     * Обе команды — сигналы без полезной нагрузки: актор сам снимает актуальное
     * состояние [cookieStore] перед записью, что исключает гонку снимков.
     */
    private sealed interface PersistenceCommand {
        /** Состояние кук изменилось — требуется запись (коалесцируется в окне [SAVE_COALESCE_WINDOW_MS]). */
        data object Save : PersistenceCommand

        /** Куки очищены — требуется удалить запись из DataStore (выполняется немедленно). */
        data object Clear : PersistenceCommand
    }

    private companion object {
        /** Имя куки, содержащей access-токен. */
        const val ACCESS_TOKEN_COOKIE_NAME = "lexACCToken"

        /** Ключ для хранения сериализованных кук в DataStore. */
        val COOKIES_KEY = stringPreferencesKey("cookies")

        /** Максимальное время ожидания загрузки кук из DataStore на холодном старте (мс). */
        const val LOAD_TIMEOUT_MS = 3000L

        /**
         * Окно коалесцирования записей (мс).
         *
         * Отсчитывается от первой команды [PersistenceCommand.Save] и не продлевается,
         * поэтому непрерывный поток `Set-Cookie` не может откладывать запись бесконечно.
         */
        const val SAVE_COALESCE_WINDOW_MS = 50L
    }

    /** Потокобезопасное хранилище кук в памяти. Ключ — хост. */
    private val cookieStore = ConcurrentHashMap<String, List<Cookie>>()

    /** Scope для фоновых операций с DataStore. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Канал команд актора персистентности.
     *
     * [Channel.UNLIMITED] гарантирует, что `trySend` из синхронного кода OkHttp
     * никогда не завершится отказом и не потребует блокировки.
     */
    private val persistenceChannel = Channel<PersistenceCommand>(Channel.UNLIMITED)

    /** Синхронизатор холодного старта: обнуляется после [loadFromStorage]. */
    private val loadLatch = CountDownLatch(1)

    init {
        scope.launch {
            try {
                loadFromStorage()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Не удалось загрузить куки из DataStore")
            } finally {
                loadLatch.countDown()
            }
        }

        scope.launch { runPersistenceActor() }
    }

    /**
     * Вызывается OkHttp при получении ответа от сервера.
     *
     * Атомарно обновляет куки хоста через [ConcurrentHashMap.compute]:
     * удаляет старые версии с тем же `name + path`, добавляет новые
     * и отбрасывает протухшие.
     *
     * @param url URL ответа — из него извлекается хост для ключа хранилища.
     * @param cookies Список кук из заголовков `Set-Cookie`.
     */
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val host = url.host
        val now = System.currentTimeMillis()

        cookieStore.compute(host) { _, existing ->
            val merged = existing.orEmpty().toMutableList()
            merged.removeAll { old ->
                cookies.any { new -> new.name == old.name && new.path == old.path }
            }
            (merged + cookies).filter { it.isAlive(now) }
        }

        if (cookies.isNotEmpty()) {
            Timber.d("Сохранено ${cookies.size} кук для хоста $host")
        }

        persistenceChannel.trySend(PersistenceCommand.Save)
    }

    /**
     * Вызывается OkHttp перед отправкой запроса.
     *
     * На холодном старте блокируется до готовности in-memory хранилища
     * (максимум [LOAD_TIMEOUT_MS]). Перебор всех хостов нужен потому, что куки
     * с wildcard-доменом (`.example.com`) подходят и для поддоменов.
     *
     * @param url URL, для которого подбираются куки.
     * @return Список кук, удовлетворяющих политике сопоставления [Cookie.matches].
     */
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (loadLatch.count > 0L) {
            val loaded = loadLatch.await(LOAD_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            if (!loaded) {
                Timber.w("Превышен таймаут ожидания загрузки кук ($LOAD_TIMEOUT_MS мс)")
            }
        }

        val now = System.currentTimeMillis()
        return cookieStore.values.asSequence()
            .flatten()
            .filter { it.isAlive(now) && it.matches(url) }
            .toList()
    }

    /**
     * Возвращает текущий access-токен из кук.
     *
     * @return Значение токена или null, если кука не найдена или истекла.
     */
    fun getAccessToken(): String? {
        val now = System.currentTimeMillis()
        return cookieStore.values.asSequence()
            .flatten()
            .firstOrNull { it.name == ACCESS_TOKEN_COOKIE_NAME && it.isAlive(now) }
            ?.value
    }

    /**
     * Очищает куки в памяти и планирует удаление записи из DataStore.
     *
     * Не трогает профиль и не отправляет события — полную очистку сессии
     * оркестрирует [com.example.data.util.SessionCleaner]. Очистка идёт через
     * тот же канал, что и запись, поэтому отложенный `Save` не может
     * перезаписать уже очищенное состояние устаревшим снимком.
     */
    fun clearCookiesOnly() {
        cookieStore.clear()
        persistenceChannel.trySend(PersistenceCommand.Clear)
        Timber.d("Куки очищены (без события)")
    }

    /**
     * Очищает куки и отправляет событие принудительного завершения сессии.
     *
     * Используется из [TokenInterceptor] при неудачном обновлении токена,
     * когда рядом нет use-case слоя, способного отправить событие.
     */
    fun clearAndNotifySessionExpired() {
        clearCookiesOnly()
        scope.launch { authEventBus.notifySessionExpired() }
    }

    /**
     * Единственный писатель в DataStore: разбирает очередь команд по порядку.
     *
     * [PersistenceCommand.Clear] выполняется немедленно. Для
     * [PersistenceCommand.Save] открывается окно [SAVE_COALESCE_WINDOW_MS]:
     * все команды, пришедшие внутри окна, схлопываются в одну запись,
     * а `Clear` прерывает ожидание и выполняется без задержки.
     */
    private suspend fun CoroutineScope.runPersistenceActor() {
        while (isActive) {
            var command: PersistenceCommand = persistenceChannel.receive()

            if (command is PersistenceCommand.Save) {
                val deadline = System.currentTimeMillis() + SAVE_COALESCE_WINDOW_MS
                while (isActive) {
                    val remaining = deadline - System.currentTimeMillis()
                    if (remaining <= 0L) break
                    val next = withTimeoutOrNull(remaining) { persistenceChannel.receive() } ?: break
                    command = next
                    if (next is PersistenceCommand.Clear) break
                }
            }

            try {
                when (command) {
                    is PersistenceCommand.Save -> writeSnapshot(captureSnapshot())
                    is PersistenceCommand.Clear -> removeStoredCookies()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Ошибка персистентности кук (команда $command)")
            }
        }
    }

    /**
     * Захватывает текущее состояние [cookieStore] в сериализуемом виде.
     *
     * Протухшие куки в снимок не попадают.
     *
     * @return Immutable-словарь host → список DTO кук.
     */
    private fun captureSnapshot(): Map<String, List<CookieData>> {
        val now = System.currentTimeMillis()
        return cookieStore.mapValues { (_, cookies) ->
            cookies.filter { it.isAlive(now) }.map { it.toData() }
        }
    }

    /**
     * Записывает снимок кук в DataStore.
     *
     * @param snapshot Захваченный через [captureSnapshot] словарь кук.
     */
    private suspend fun writeSnapshot(snapshot: Map<String, List<CookieData>>) {
        val jsonStr = json.encodeToString(snapshot)
        dataStore.edit { preferences -> preferences[COOKIES_KEY] = jsonStr }
        Timber.v("Снапшот кук (${snapshot.size} хостов) записан в DataStore")
    }

    /**
     * Удаляет из DataStore только ключ кук.
     *
     * Остальные настройки этого хранилища не затрагиваются — раньше
     * `preferences.clear()` стирал всё подряд.
     */
    private suspend fun removeStoredCookies() {
        dataStore.edit { preferences -> preferences.remove(COOKIES_KEY) }
        Timber.d("Запись кук удалена из DataStore")
    }

    /**
     * Загружает куки из DataStore при холодном старте приложения.
     *
     * `dataStore.data` — это `Flow<Preferences>`, а `first()` — его suspend-расширение,
     * поэтому вызывается на самом потоке, а не как функция с аргументом.
     * Ошибки чтения и невалидный JSON перехватываются в `init`: приложение
     * не падает, пользователь просто увидит экран входа.
     */
    private suspend fun loadFromStorage() {
        val preferences = dataStore.data.first()
        val jsonStr = preferences[COOKIES_KEY] ?: return
        val map = json.decodeFromString<Map<String, List<CookieData>>>(jsonStr)
        val now = System.currentTimeMillis()

        cookieStore.putAll(
            map.mapValues { (_, cookies) ->
                cookies.filter { !it.persistent || it.expiresAt > now }.map { it.toCookie() }
            }
        )

        Timber.d("Загружено ${cookieStore.size} хостов с куками из DataStore")
    }

    /**
     * Проверяет, не истёк ли срок действия куки.
     *
     * OkHttp для сессионных кук использует `expiresAt = HttpDate.MAX_DATE`
     * и `persistent = false`, а не `-1L` (конвенция java.net.HttpCookie),
     * поэтому проверка на `-1L` была бы мёртвой веткой.
     *
     * @param now Текущее время в миллисекундах от эпохи Unix.
     * @return true, если куку ещё можно отправлять.
     */
    private fun Cookie.isAlive(now: Long): Boolean = !persistent || expiresAt > now

    /**
     * Преобразует куку OkHttp в персистентный DTO.
     *
     * @return DTO для сериализации в DataStore.
     */
    private fun Cookie.toData(): CookieData = CookieData(
        name = name,
        value = value,
        domain = domain,
        path = path,
        expiresAt = expiresAt,
        secure = secure,
        httpOnly = httpOnly,
        hostOnly = hostOnly,
        persistent = persistent
    )

    /**
     * Восстанавливает куку OkHttp из DTO.
     *
     * Для сессионных кук `expiresAt` не выставляется: OkHttp сам подставит
     * `HttpDate.MAX_DATE` и сохранит признак `persistent = false`.
     *
     * @return Восстановленный объект [Cookie].
     */
    private fun CookieData.toCookie(): Cookie = Cookie.Builder()
        .name(name)
        .value(value)
        .domain(domain)
        .path(path)
        .apply {
            if (persistent) expiresAt(expiresAt)
            if (secure) secure()
            if (httpOnly) httpOnly()
            if (hostOnly) hostOnlyDomain(domain)
        }
        .build()
}

/**
 * Сериализуемое представление куки для хранения в DataStore.
 *
 * Сам [Cookie] из OkHttp не имеет стабильного kotlinx.serialization-формата,
 * поэтому используется этот DTO как «персистентная тень» куки.
 *
 * @property name Имя куки (например, `lexACCToken`).
 * @property value Значение куки.
 * @property domain Домен, к которому привязана кука.
 * @property path Путь, к которому привязана кука.
 * @property expiresAt Абсолютное время истечения в миллисекундах от эпохи Unix.
 * @property secure Признак `Secure` (передавать только по HTTPS).
 * @property httpOnly Признак `HttpOnly` (недоступна из JavaScript).
 * @property hostOnly Признак host-only куки (только точный домен, без поддоменов).
 * @property persistent Признак постоянной куки; false — сессионная.
 *           Значение по умолчанию обеспечивает совместимость с ранее сохранённым JSON.
 */
@Serializable
data class CookieData(
    val name: String,
    val value: String,
    val domain: String,
    val path: String,
    val expiresAt: Long,
    val secure: Boolean,
    val httpOnly: Boolean,
    val hostOnly: Boolean,
    val persistent: Boolean = true
)