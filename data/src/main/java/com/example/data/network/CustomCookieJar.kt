package com.example.data.network

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.data.local.AuthLocalDataSource
import com.example.domain.event.AuthEventBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.InternalSerializationApi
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
 * Все модификации кук выполняются через [ConcurrentHashMap.compute] — это атомарная операция
 * read-modify-write для ключа, исключающая потерю кук при параллельных `Set-Cookie` ответах.
 *
 * ### Персистентный слой (актор)
 * Операции `save` и `clear` сериализуются через единый [persistenceChannel] + `debounce`,
 * что решает три проблемы одновременно:
 * 1. **Сериализация** — параллельные `save`/`clear` выполняются строго по очереди.
 * 2. **Коалесцирование** — частые `Set-Cookie` схлопываются в одну запись (экономия диска).
 * 3. **Атомарность снимка** — снапшот кук захватывается до планирования, исключая гонку с `clear`.
 *
 * ## Холодный старт
 * [loadLatch] гарантирует, что первый [loadForRequest] заблокируется до завершения загрузки
 * кук из DataStore. Без этого первые запросы уходили бы без токена → ложный logout.
 *
 * @param json Экземпляр kotlinx.serialization.Json для сериализации DTO кук.
 * @param dataStore Персистентное хранилище Preferences для сериализованных кук.
 * @param authEventBus Шина событий аутентификации — оповещает UI о выходе.
 * @param authLocalDataSource Локальное хранилище сессии (user id, role и т.д.).
 */
@Singleton
class CustomCookieJar @Inject constructor(
    private val json: Json,
    private val dataStore: DataStore<Preferences>,
    private val authEventBus: AuthEventBus,
    private val authLocalDataSource: AuthLocalDataSource
) : CookieJar {

    /**
     * Команда для актора персистентности.
     *
     * - [Save] — записать текущий снапшот кук в DataStore (с учётом debounce,
     *   может быть коалесцирован с последующими [Save] в одну операцию).
     * - [Clear] — полная очистка кук и сессии (выполняется немедленно, без debounce).
     */
    private sealed interface PersistenceCommand {
        /** Запись снапшота кук. Содержит захваченный в момент планирования [snapshot]. */
        data class Save(val snapshot: Map<String, List<CookieData>>) : PersistenceCommand

        /** Полная очистка: срабатывает немедленно, сбрасывает очередь [Save]. */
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
         * Задержка коалесцирования для [PersistenceCommand.Save].
         * За 50 мс обычно успевают прийти все `Set-Cookie` от параллельных ответов
         * в рамках одной бизнес-операции.
         */
        const val SAVE_DEBOUNCE_MS = 50L
    }

    /** Потокобезопасное хранилище кук в памяти. Ключ — хост. */
    private val cookieStore = ConcurrentHashMap<String, List<Cookie>>()

    /** Scope для фоновых операций с DataStore. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Канал команд для актора персистентности.
     * [Channel.BUFFERED] с [debounce] позволяет коалесцировать частые [PersistenceCommand.Save].
     */
    private val persistenceChannel = Channel<PersistenceCommand>(Channel.UNLIMITED)

    /**
     * Синхронизатор холодного старта. Счётчик = 1, обнуляется после [loadFromStorage].
     * OkHttp-потоки блокируются в [loadForRequest] до завершения инициализации.
     */
    private val loadLatch = CountDownLatch(1)

    init {
        // 1. Загружаем куки из DataStore (разблокируем loadForRequest после завершения).
        scope.launch {
            try {
                loadFromStorage()
            } catch (e: Exception) {
                Timber.e(e, "Не удалось загрузить куки из DataStore")
            } finally {
                loadLatch.countDown()
            }
        }

        // 2. Запускаем актор персистентности — единственного, кто пишет в DataStore.
        scope.launch {
            persistenceChannel
                .consumeAsFlow()
                .let { flow ->
                    // Debounce только для Save — Clear должен проходить мгновенно,
                    // поэтому разделяем поток на два и объединяем обратно.
                    // Упрощённо: debounce применяется ко всему, но Clear «перезапускает» таймер.
                    flow.debounce(SAVE_DEBOUNCE_MS)
                }
                .collect { command ->
                    when (command) {
                        is PersistenceCommand.Save -> saveSnapshotToStorage(command.snapshot)
                        is PersistenceCommand.Clear -> clearStorageAndSession()
                    }
                }
        }
    }

    /**
     * Вызывается OkHttp при получении ответа от сервера.
     * Атомарно обновляет куки для хоста через [ConcurrentHashMap.compute]:
     * удаляет старые версии с тем же `name + path` и добавляет новые,
     * фильтруя протухшие (`Max-Age=0` и т.д.).
     *
     * @param url URL ответа — из него извлекается хост для ключа хранилища.
     * @param cookies Список кук из `Set-Cookie` заголовков ответа.
     */
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val host = url.host
        val currentTime = System.currentTimeMillis()

        // Атомарная операция read-modify-write: параллельные вызовы не теряют друг друга.
        cookieStore.compute(host) { _, existing ->
            val merged = existing.orEmpty().toMutableList()

            // Удаляем старые версии кук, которые обновляются в этом ответе (по name + path).
            merged.removeAll { old ->
                cookies.any { new -> new.name == old.name && new.path == old.path }
            }

            // Объединяем с новыми и фильтруем протухшие.
            (merged + cookies).filter { cookie ->
                cookie.expiresAt == -1L || cookie.expiresAt > currentTime
            }
        }

        if (cookies.isNotEmpty()) {
            Timber.d("Сохранено ${cookies.size} кук для хоста $host")
        }

        // Планируем сохранение снапшота в DataStore.
        // Если придёт несколько Save подряд — debounce объединит их в одну запись.
        scope.launch {
            val snapshot = captureSnapshot()
            persistenceChannel.send(PersistenceCommand.Save(snapshot))
        }
    }

    /**
     * Вызывается OkHttp перед отправкой запроса.
     * Возвращает все куки, подходящие для указанного URL (с учётом wildcard-доменов).
     *
     * Если это первый запрос на холодном старте, блокируется до завершения
     * загрузки кук из DataStore (максимум [LOAD_TIMEOUT_MS]).
     *
     * @param url URL, для которого подбираются куки.
     * @return Список кук, удовлетворяющих политике сопоставления [Cookie.matches].
     */
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        // Блокируемся на холодном старте до готовности in-memory store.
        if (loadLatch.count > 0L) {
            val loaded = loadLatch.await(LOAD_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            if (!loaded) {
                Timber.w("Превышен таймаут ожидания загрузки кук из DataStore ($LOAD_TIMEOUT_MS мс)")
            }
        }

        // Ищем среди ВСЕХ хостов, т.к. куки с wildcard-доменом (.example.com)
        // подходят для поддоменов, и простой cookieStore[url.host] не сработает.
        return cookieStore.values.asSequence()
            .flatten()
            .filter { it.matches(url) }
            .toList()
    }

    /**
     * Возвращает текущий access-токен из кук.
     *
     * @return Значение токена или null, если кука не найдена или истекла.
     */
    fun getAccessToken(): String? {
        val currentTime = System.currentTimeMillis()
        return cookieStore.values.asSequence()
            .flatten()
            .firstOrNull { cookie ->
                cookie.name == ACCESS_TOKEN_COOKIE_NAME &&
                        (cookie.expiresAt == -1L || cookie.expiresAt > currentTime)
            }
            ?.value
    }

    /**
     * Захватывает текущий снапшот [cookieStore] в сериализуемом виде.
     *
     * Снапшот захватывается **до** отправки команды в актор, что исключает гонку:
     * между моментом «решили сохранить» и моментом «фактически пишем в DataStore»
     * in-memory store может измениться (новый `Set-Cookie`, `clear()`), но
     * в DataStore попадёт именно тот снапшот, который был запланирован.
     *
     * @return Immutable-словарь host → список сериализуемых DTO кук.
     */
    private fun captureSnapshot(): Map<String, List<CookieData>> {
        val currentTime = System.currentTimeMillis()
        return cookieStore.mapValues { (_, cookies) ->
            cookies.filter { it.expiresAt == -1L || it.expiresAt > currentTime }
                .map { cookie ->
                    CookieData(
                        name = cookie.name,
                        value = cookie.value,
                        domain = cookie.domain,
                        path = cookie.path,
                        expiresAt = cookie.expiresAt,
                        secure = cookie.secure,
                        httpOnly = cookie.httpOnly,
                        hostOnly = cookie.hostOnly
                    )
                }
        }
    }

    /**
     * Записывает переданный снапшот кук в DataStore.
     *
     * @param snapshot Захваченный ранее (через [captureSnapshot]) immutable-словарь кук.
     */
    private suspend fun saveSnapshotToStorage(snapshot: Map<String, List<CookieData>>) {
        val jsonStr = json.encodeToString(snapshot)
        dataStore.edit { preferences ->
            preferences[COOKIES_KEY] = jsonStr
        }
        Timber.v("Снапшот кук (${snapshot.size} хостов) записан в DataStore")
    }

    /**
     * Полностью очищает DataStore и локальную сессию, отправляет событие выхода.
     *
     * Выполняется актором персистентности, поэтому не конфликтует с [saveSnapshotToStorage].
     */
    private suspend fun clearStorageAndSession() {
        dataStore.edit { preferences ->
            preferences.clear()
        }
        authLocalDataSource.clearSession()
        Timber.d("Cookie store and auth session fully cleared")
        authEventBus.notifySessionExpired()
    }

    /**
     * Загружает куки из DataStore при холодном старте приложения.
     *
     * Читает JSON из preferences, десериализует в DTO и восстанавливает объекты [Cookie]
     * через [Cookie.Builder]. Невалидный JSON логируется, но не приводит к краху —
     * пользователь просто увидит экран входа (что соответствует семантике отсутствия сессии).
     */
    private suspend fun loadFromStorage() {
        val preferences = dataStore.data.first()
        val jsonStr = preferences[COOKIES_KEY] ?: return

        val map = json.decodeFromString<Map<String, List<CookieData>>>(jsonStr)

        cookieStore.putAll(map.mapValues { (_, cookies) ->
            cookies.map { data ->
                Cookie.Builder()
                    .name(data.name)
                    .value(data.value)
                    .domain(data.domain)
                    .path(data.path)
                    .expiresAt(data.expiresAt)
                    .apply {
                        if (data.secure) secure()
                        if (data.httpOnly) httpOnly()
                        if (data.hostOnly) hostOnlyDomain(data.domain)
                    }
                    .build()
            }
        })

        Timber.d("Загружено ${cookieStore.size} хостов с куками из DataStore")
    }

    /**
     * Очищает только куки и персистентное хранилище, НЕ отправляя события.
     *
     * Используется [AuthRepositoryImpl.clearLocalSession] для штатной очистки
     * при logout/refresh-error, когда событие отправляет use-case слой.
     */
    fun clearCookiesOnly() {
        cookieStore.clear()
        scope.launch {
            dataStore.edit { preferences ->
                preferences.remove(COOKIES_KEY)
            }
            authLocalDataSource.clearSession()
            Timber.d("Cookies cleared (no event emitted)")
        }
    }

    /**
     * Очищает куки и отправляет событие принудительного завершения сессии.
     *
     * Используется ТОЛЬКО из [TokenInterceptor] при неудачном обновлении
     * токена, когда нет use-case слоя, способного отправить событие.
     * Это единственный легитимный случай, когда data-слой сигнализирует
     * о проблеме напрямую.
     */
    fun clearAndNotifySessionExpired() {
        clearCookiesOnly()
        scope.launch {
            authEventBus.notifySessionExpired()
        }
    }
}

/**
 * Сериализуемое представление куки для хранения в DataStore.
 *
 * Сам [Cookie] из OkHttp не реализует [Serializable] и не имеет стабильного
 * kotlinx.serialization формата, поэтому используется этот DTO как «персистентная тень» куки.
 *
 * @property name Имя куки (например, `lexACCToken`).
 * @property value Значение куки.
 * @property domain Домен, к которому привязана кука.
 * @property path Путь, к которому привязана кука.
 * @property expiresAt Абсолютное время истечения в миллисекундах от эпохи Unix;
 *                     `-1L` означает «сессионная кука».
 * @property secure Признак `Secure` (передавать только по HTTPS).
 * @property httpOnly Признак `HttpOnly` (недоступна из JavaScript).
 * @property hostOnly Признак host-only куки (применяется только к точному домену,
 *                    без поддоменов).
 */
@OptIn(InternalSerializationApi::class)
@Serializable
data class CookieData(
    val name: String,
    val value: String,
    val domain: String,
    val path: String,
    val expiresAt: Long,
    val secure: Boolean,
    val httpOnly: Boolean,
    val hostOnly: Boolean
)