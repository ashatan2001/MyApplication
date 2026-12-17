package com.example.data.network

import com.example.data.di.ApplicationScope
import com.example.data.network.DynamicBaseUrlInterceptor.Companion.LOAD_TIMEOUT_MS
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Перехватчик для динамической подмены базового URL (схемы, хоста и порта) в запросах.
 *
 * Позволяет менять адрес сервера «на лету» без пересоздания экземпляров
 * [okhttp3.OkHttpClient] и [retrofit2.Retrofit], сохраняя пул соединений.
 *
 * **Важно:** должен добавляться **первым** в цепочку интерсепторов [OkHttpClient],
 * чтобы все последующие интерсепторы (включая [TokenInterceptor]) работали
 * уже с актуальным (новым) URL.
 *
 * ## Источник истины
 * Единственный источник адреса — [SettingsRepository.serverUrl], то есть выбор
 * пользователя в настройках. Дефолтного сервера в сборке больше нет:
 * пустая строка означает «адрес не задан», и такой запрос отклоняется
 * с [IOException] вместо отправки на placeholder-адрес Retrofit
 * (`http://localhost/`), который на устройстве указывает на сам телефон.
 *
 * ## Холодный старт
 * [loadLatch] блокирует первый [intercept] до получения значения из DataStore.
 * Без этого первый запрос уходил бы до того, как сохранённый адрес прочитан.
 * Поток [SettingsRepository.serverUrl] эмитит значение всегда (пустое, если ключа нет),
 * поэтому защёлка открывается быстро и не зависит от наличия настройки.
 *
 * ## Архитектура
 * - При инициализации подписывается на [SettingsRepository.serverUrl].
 * - Кэширует актуальный URL в памяти ([cachedBaseUrl]), включая пустое значение —
 *   иначе сброс настройки не применялся бы к уже созданному клиенту.
 * - При каждом запросе подменяет схему, хост и порт на кэшированные значения.
 * - Путь (path) и параметры запроса (query) сохраняются без изменений.
 *
 * @param settingsRepository Репозиторий для получения актуального URL.
 */
@Singleton
class DynamicBaseUrlInterceptor @Inject constructor(
    private val settingsRepository: SettingsRepository,
    @ApplicationScope private val scope: CoroutineScope
) : Interceptor {

    private companion object {
        /** Максимальное время ожидания первого чтения URL из DataStore (мс). */
        const val LOAD_TIMEOUT_MS = 3000L

        /** Сообщение для случая, когда адрес сервера ещё не задан в настройках. */
        const val NOT_CONFIGURED_MESSAGE =
            "Адрес сервера не задан. Укажите его в настройках подключения."
    }

    /**
     * Кэшированный актуальный URL сервера.
     *
     * Пустая строка — валидное состояние «не настроено», а не дефолтный адрес.
     * Аннотация [@Volatile] гарантирует видимость изменений между потоками:
     * collect работает в [Dispatchers.IO], а [intercept] вызывается в потоках OkHttp.
     */
    @Volatile
    private var cachedBaseUrl: String = ""

    /** Признак ошибки чтения настроек: сообщение отличается от «адрес не задан». */
    @Volatile
    private var loadFailed = false

    /**
     * Синхронизатор холодного старта. Счётчик = 1, обнуляется после первой
     * эмиссии [SettingsRepository.serverUrl] либо после ошибки чтения.
     * Потоки OkHttp блокируются в [intercept] до завершения инициализации.
     */
    private val loadLatch = CountDownLatch(1)

    init {
        scope.launch {
            try {
                settingsRepository.serverUrl.collect { url ->
                    // Присваиваем безусловно: пустое значение — это сброс настройки,
                    // и он должен дойти до интерсептора, а не остаться старым хостом.
                    cachedBaseUrl = url
                    Timber.d("DynamicBaseUrlInterceptor: кэш URL обновлён -> '${url.ifEmpty { "<не задан>" }}'")
                    // countDown идемпотентен: повторные вызовы безвредны.
                    loadLatch.countDown()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "DynamicBaseUrlInterceptor: не удалось прочитать URL сервера")
                loadFailed = true
            } finally {
                // Разблокируем запросы даже при ошибке чтения: они будут отклонены
                // с внятным сообщением, а не зависнут навсегда на защёлке.
                loadLatch.countDown()
            }
        }
    }

    /**
     * Перехватывает исходящий запрос и подменяет хост/порт на актуальные.
     *
     * На холодном старте блокируется до готовности кэша (максимум [LOAD_TIMEOUT_MS]).
     *
     * @param chain Цепочка перехватчиков OkHttp.
     * @return [Response] от сервера.
     * @throws IOException если настройки не загружены, адрес не задан или некорректен.
     *         Разные сообщения нужны для диагностики: сбой диска и отсутствие
     *         настройки — разные причины отказа запроса.
     */
    override fun intercept(chain: Interceptor.Chain): Response {
        if (loadLatch.count > 0L &&
            !loadLatch.await(LOAD_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        ) {
            throw IOException("Настройки подключения ещё не загружены, повторите запрос")
        }
        if (loadFailed) {
            throw IOException("Не удалось прочитать настройки подключения")
        }
        val baseUrl = cachedBaseUrl
        if (baseUrl.isBlank()) {
            Timber.e("DynamicBaseUrlInterceptor: запрос отклонён — адрес сервера не задан")
            throw IOException(NOT_CONFIGURED_MESSAGE)
        }

        val targetHttpUrl = baseUrl.toHttpUrlOrNull()
            ?: throw IOException("Некорректный адрес сервера: '$baseUrl'. Проверьте настройки подключения.")

        val originalRequest = chain.request()
        val originalUrl = originalRequest.url
        val newUrlBuilder = originalUrl.newBuilder()
            .scheme(targetHttpUrl.scheme)
            .host(targetHttpUrl.host)
            .port(targetHttpUrl.port)

        // Префикс пути базового URL (например, /api/v1) сохраняется.
        val targetPath = targetHttpUrl.encodedPath
        if (targetPath.isNotEmpty() && targetPath != "/") {
            newUrlBuilder.encodedPath(targetPath.trimEnd('/') + originalUrl.encodedPath)
        }

        return chain.proceed(originalRequest.newBuilder().url(newUrlBuilder.build()).build())
    }
}