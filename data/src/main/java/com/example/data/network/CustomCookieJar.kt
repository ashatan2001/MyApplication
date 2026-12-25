package com.example.data.network

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.data.di.ApplicationScope
import com.example.data.di.CookieDataStore
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Реализация [CookieJar] с персистентным хранением кук аутентификации.
 *
 * ## Потокобезопасность
 * In-memory слой — `ConcurrentHashMap.compute`; персистентный — единственный
 * писатель-актор над [persistenceChannel]. Команды несут эпоху сессии: снимки
 * прошлых эпох отбрасываются и не «воскрешают» куки после выхода.
 *
 * Эпоха защищает не только диск, но и память: вставка кук в [saveFromResponse]
 * и восстановление в [loadFromStorage] повторно сверяют эпоху под блокировкой
 * корзины, поэтому запоздавший `Set-Cookie` или завершившаяся загрузка не
 * возвращают куки старой сессии после [beginSession] / очистки.
 *
 * ## Приём кук
 * [acceptingCookies] закрывается очисткой и открывается [beginSession] перед
 * логином: запоздавший `Set-Cookie` после выхода не возвращается в хранилище.
 *
 * @param json Сериализатор DTO кук.
 * @param dataStore Хранилище кук (файл `auth_cookies`).
 * @param scope Скоуп времени жизни приложения для актора персистентности.
 */
@Singleton
class CustomCookieJar
@Inject
constructor(
    private val json: Json,
    @CookieDataStore private val dataStore: DataStore<Preferences>,
    @ApplicationScope private val scope: CoroutineScope,
) : CookieJar {
    /**
     * Команда актора персистентности.
     *
     * @property epoch Эпоха сессии на момент постановки: команды прошлых эпох отбрасываются.
     */
    private sealed interface PersistenceCommand {
        val epoch: Long

        /** Состояние кук изменилось — требуется запись (коалесцируется). */
        data class Save(
            override val epoch: Long,
        ) : PersistenceCommand

        /**
         * Куки очищены — требуется удалить запись.
         *
         * @property ack Сигнал завершения записи на диск; null для fire-and-forget.
         */
        data class Clear(
            override val epoch: Long,
            val ack: CompletableDeferred<Unit>? = null,
        ) : PersistenceCommand
    }

    private companion object {
        /** Имя куки с access-токеном. */
        const val ACCESS_TOKEN_COOKIE_NAME = "lexACCToken"

        /** Ключ сериализованных кук в DataStore. */
        val COOKIES_KEY = stringPreferencesKey("cookies")

        /** Таймаут ожидания загрузки кук на холодном старте (мс). */
        const val LOAD_TIMEOUT_MS = 3000L

        /** Окно коалесцирования записей (мс). */
        const val SAVE_COALESCE_WINDOW_MS = 50L

        /** Таймаут ожидания подтверждения очистки на диске (мс). */
        const val CLEAR_ACK_TIMEOUT_MS = 5000L
    }

    /** Потокобезопасное in-memory хранилище кук. Ключ — хост. */
    private val cookieStore = ConcurrentHashMap<String, List<Cookie>>()

    /** Канал команд актора: UNLIMITED — trySend из синхронного кода OkHttp не блокирует. */
    private val persistenceChannel = Channel<PersistenceCommand>(Channel.UNLIMITED)

    /** Синхронизатор холодного старта для синхронных OkHttp-вызовов. */
    private val loadLatch = CountDownLatch(1)

    /** Сигнал готовности для suspend-вызывающих: true — загружено, false — сбой. */
    private val loadedSignal = CompletableDeferred<Boolean>()

    /** Счётчик эпох сессии: инкремент при входе и при очистке. */
    private val sessionEpoch = AtomicLong(0L)

    /**
     * Текущая эпоха сессии.
     *
     * Инкрементируется при [beginSession] и при любой очистке кук. Потребители
     * ([com.example.data.util.SessionCleaner], [TokenInterceptor]) фиксируют эпоху
     * до операции и сверяют её перед отложенными действиями: несовпадение означает,
     * что сессия уже сменилась (новый вход или другая очистка), и устаревшее
     * действие должно быть пропущено, чтобы не разрушить свежую сессию.
     */
    val currentEpoch: Long
        get() = sessionEpoch.get()

    /**
     * Разрешение принимать `Set-Cookie`.
     *
     * Закрывается очисткой, открывается [beginSession] перед запросом логина.
     */
    @Volatile
    private var acceptingCookies = true

    init {
        scope.launch {
            var ok = false
            try {
                loadFromStorage()
                ok = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Не удалось загрузить куки из DataStore")
            } finally {
                // Гарантируем открытие защёлки даже при отмене — иначе запросы зависнут.
                loadedSignal.complete(ok)
                loadLatch.countDown()
            }
        }
        scope.launch { runPersistenceActor() }
    }

    /**
     * Открывает новую сессионную эпоху перед запросом логина.
     *
     * Вызывается ДО сетевого вызова: иначе `Set-Cookie` самого логина был бы
     * отброшен закрытым приёмником. Инкремент эпохи выполняется первым, чтобы
     * параллельные вставки кук и восстановление из DataStore увидели новую эпоху
     * и отбросили устаревшие данные.
     */
    fun beginSession() {
        val newEpoch = sessionEpoch.incrementAndGet()
        cookieStore.clear()
        acceptingCookies = true
        persistenceChannel.trySend(PersistenceCommand.Clear(newEpoch))
    }

    /**
     * Сохраняет куки из ответа сервера.
     *
     * После завершения сессии приём закрыт — запоздавшие `Set-Cookie` игнорируются.
     * Эпоха и флаг приёма повторно проверяются внутри `compute` под блокировкой
     * корзины: это закрывает окно между входом в метод и мутацией памяти, в котором
     * мог начаться [beginSession] или выполнена очистка.
     *
     * @param url URL ответа (источник хоста).
     * @param cookies Куки из заголовков `Set-Cookie`.
     */
    override fun saveFromResponse(
        url: HttpUrl,
        cookies: List<Cookie>,
    ) {
        if (!acceptingCookies) {
            Timber.d("Set-Cookie проигнорирован: сессия завершена")
            return
        }
        val epoch = sessionEpoch.get()
        val host = url.host
        val now = System.currentTimeMillis()
        cookieStore.compute(host) { _, existing ->
            if (epoch != sessionEpoch.get() || !acceptingCookies) {
                // Сессия сменилась, пока ответ был в пути — не воскрешаем куки.
                existing
            } else {
                val merged = existing.orEmpty().toMutableList()
                merged.removeAll { old ->
                    cookies.any { new -> new.name == old.name && new.path == old.path }
                }
                (merged + cookies).filter { it.isAlive(now) }
            }
        }
        if (epoch == sessionEpoch.get()) {
            persistenceChannel.trySend(PersistenceCommand.Save(epoch))
        }
    }

    /**
     * Подбирает куки для запроса.
     *
     * По таймауту загрузки бросает [IOException] (retryable): запрос без кук дал бы
     * 401 и ложный logout. При сбое загрузки НЕ бросает — возвращает пустой список,
     * чтобы логин мог выдать новые куки (иначе восстановление невозможно).
     *
     * @param url URL запроса.
     * @return Список живых кук, подходящих по политике сопоставления.
     * @throws IOException если хранилище ещё не загружено (медленный диск).
     */
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (loadLatch.count > 0L &&
            !loadLatch.await(LOAD_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        ) {
            throw IOException("Хранилище сессии ещё не загружено, повторите запрос")
        }
        val now = System.currentTimeMillis()
        return cookieStore.values
            .asSequence()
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
        return cookieStore.values
            .asSequence()
            .flatten()
            .firstOrNull { it.name == ACCESS_TOKEN_COOKIE_NAME && it.isAlive(now) }
            ?.value
    }

    /**
     * Признак наличия живых кук (access или refresh).
     *
     * Используется кросс-проверкой «флаг ↔ куки» и дедупликацией истечения сессии:
     * истёкший access при живом refresh — восстановимая сессия, не повод для logout.
     *
     * @return true, если есть хотя бы одна живая кука.
     */
    fun hasAliveCookies(): Boolean {
        val now = System.currentTimeMillis()
        return cookieStore.values
            .asSequence()
            .flatten()
            .any { it.isAlive(now) }
    }

    /**
     * Ожидает завершения загрузки кук.
     *
     * @return true, если куки прочитаны успешно; false при сбое или таймауте.
     */
    suspend fun awaitLoaded(): Boolean = withTimeoutOrNull(LOAD_TIMEOUT_MS) { loadedSignal.await() } ?: false

    /**
     * Очищает куки в памяти и планирует удаление записи (без ожидания диска).
     *
     * Инкремент эпохи выполняется до очистки памяти, чтобы параллельные вставки
     * кук увидели новую эпоху и были отброшены.
     */
    fun clearCookiesOnly() {
        acceptingCookies = false
        val newEpoch = sessionEpoch.incrementAndGet()
        cookieStore.clear()
        persistenceChannel.trySend(PersistenceCommand.Clear(newEpoch))
    }

    /**
     * Очищает куки и дожидается удаления записи из DataStore (с таймаутом).
     *
     * После возврата процесс можно убивать — куки не переживут рестарт.
     * Таймаут ожидания логируется: очистка в памяти уже выполнена.
     */
    suspend fun clearCookiesAwaited() {
        acceptingCookies = false
        val newEpoch = sessionEpoch.incrementAndGet()
        cookieStore.clear()
        val ack = CompletableDeferred<Unit>()
        persistenceChannel.send(PersistenceCommand.Clear(newEpoch, ack))
        withTimeoutOrNull(CLEAR_ACK_TIMEOUT_MS) { ack.await() }
            ?: Timber.w("Таймаут ожидания очистки кук в DataStore")
    }

    /**
     * Актор-писатель: единственный владелец записи в DataStore.
     *
     * Отбрасывает команды устаревших эпох и подтверждает выполнение `Clear`.
     */
    private suspend fun runPersistenceActor() {
        while (currentCoroutineContext().isActive) {
            var command: PersistenceCommand = persistenceChannel.receive()
            if (command is PersistenceCommand.Save) {
                val deadline = System.currentTimeMillis() + SAVE_COALESCE_WINDOW_MS
                while (currentCoroutineContext().isActive) {
                    val remaining = deadline - System.currentTimeMillis()
                    if (remaining <= 0L) break
                    val next = withTimeoutOrNull(remaining) { persistenceChannel.receive() } ?: break
                    command = next
                    if (next is PersistenceCommand.Clear) break
                }
            }
            try {
                when (command) {
                    is PersistenceCommand.Save -> {
                        if (command.epoch == sessionEpoch.get()) {
                            writeSnapshot(captureSnapshot())
                        } else {
                            Timber.d("Снимок эпохи ${command.epoch} отброшен: сессия сменилась")
                        }
                    }

                    is PersistenceCommand.Clear -> {
                        removeStoredCookies()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Ошибка персистентности кук (команда $command)")
            } finally {
                (command as? PersistenceCommand.Clear)?.ack?.complete(Unit)
            }
        }
    }

    /**
     * Захватывает текущее состояние [cookieStore] в сериализуемом виде.
     *
     * @return Immutable-словарь host → список DTO живых кук.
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
     * @param snapshot Захваченный словарь кук.
     */
    private suspend fun writeSnapshot(snapshot: Map<String, List<CookieData>>) {
        val jsonStr = json.encodeToString(snapshot)
        dataStore.edit { it[COOKIES_KEY] = jsonStr }
    }

    /**
     * Удаляет из DataStore только ключ кук, не затрагивая прочие настройки.
     */
    private suspend fun removeStoredCookies() {
        dataStore.edit { it.remove(COOKIES_KEY) }
    }

    /**
     * Загружает куки из DataStore при холодном старте.
     *
     * Эпоха фиксируется до чтения: если за время медленного чтения начался
     * [beginSession] или выполнена очистка, восстановленные куки НЕ применяются
     * (иначе старая сессия воскресала бы в памяти поверх новой). Куки, уже
     * полученные из сети до завершения загрузки, имеют приоритет над восстановленными.
     */
    private suspend fun loadFromStorage() {
        val epochAtStart = sessionEpoch.get()
        val preferences = dataStore.data.first()
        val jsonStr = preferences[COOKIES_KEY] ?: return
        val map = json.decodeFromString<Map<String, List<CookieData>>>(jsonStr)
        val now = System.currentTimeMillis()
        map.forEach { (host, cookies) ->
            val restored = cookies
                .filter { !it.persistent || it.expiresAt > now }
                .map { it.toCookie() }
            if (restored.isEmpty()) return@forEach
            cookieStore.compute(host) { _, existing ->
                if (epochAtStart != sessionEpoch.get()) {
                    existing
                } else {
                    val current = existing.orEmpty()
                    val fresh = restored.filter { loaded ->
                        current.none { old ->
                            old.name == loaded.name &&
                                    old.path == loaded.path &&
                                    old.domain == loaded.domain
                        }
                    }
                    current + fresh
                }
            }
        }
    }

    /**
     * Проверяет, не истёк ли срок действия куки.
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
    private fun Cookie.toData(): CookieData =
        CookieData(
            name = name,
            value = value,
            domain = domain,
            path = path,
            expiresAt = expiresAt,
            secure = secure,
            httpOnly = httpOnly,
            hostOnly = hostOnly,
            persistent = persistent,
        )

    /**
     * Восстанавливает куку OkHttp из DTO.
     *
     * @return Восстановленный объект [Cookie].
     */
    private fun CookieData.toCookie(): Cookie =
        Cookie
            .Builder()
            .name(name)
            .value(value)
            .domain(domain)
            .path(path)
            .apply {
                if (persistent) expiresAt(expiresAt)
                if (secure) secure()
                if (httpOnly) httpOnly()
                if (hostOnly) hostOnlyDomain(domain)
            }.build()
}

/**
 * Сериализуемое представление куки для хранения в DataStore.
 *
 * @property persistent Признак постоянной куки; false — сессионная.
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
    val persistent: Boolean = true,
)