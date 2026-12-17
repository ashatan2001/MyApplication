package com.example.data.network

import com.example.data.network.TokenInterceptor.Companion.REFRESH_TOKEN_PATH
import com.example.data.network.TokenInterceptor.Companion.SIGN_IN_PATH
import com.example.data.util.SessionCleaner
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Перехватчик HTTP-запросов для автоматического обновления токена аутентификации.
 *
 * Перехватывает ответы 401 (Unauthorized) и 419 (Session Expired), синхронно
 * обновляет токен и повторяет исходный запрос с новыми куками.
 *
 * ## Почему не переиспользуется AuthRepository.refreshToken()
 * Репозиторий предоставляет `suspend`-метод, а [Interceptor.intercept] — синхронный
 * блокирующий контракт OkHttp. Мост через `runBlocking` внутри интерсептора
 * дал бы риск дедлока на диспетчерах, поэтому здесь собственный лёгкий клиент.
 * Путь эндпоинта вынесен в [REFRESH_TOKEN_PATH] как единственный источник истины.
 *
 * ## Защита от лишних обновлений
 * - **Double-check**: токен, с которым ушёл запрос, сравнивается с текущим внутри
 *   [lock]. Если другой поток уже обновил токен, выполняется только повтор запроса.
 * - **Один повтор**: повторный 401/419 после успешного refresh завершает сессию,
 *   а не запускает новый цикл.
 * - **Сетевые ошибки**: при [IOException] сессия не очищается — недоступность сети
 *   не означает невалидность токена.
 * - **auth/sign-in**: 401 здесь означает неверные учётные данные, а не истёкшую
 *   сессию; refresh не запускается и событие «Сессия истекла» не отправляется.
 *
 * @param cookieJar Хранилище кук аутентификации.
 * @param dynamicBaseUrlInterceptor Интерсептор подмены URL, добавляемый в [refreshClient].
 */
/**
 * @param cookieJar Хранилище кук аутентификации.
 * @param dynamicBaseUrlInterceptor Подмена URL для клиента обновления токена.
 * @param sessionCleaner Полная очистка сессии при отказе сервера.
 */
@Singleton
class TokenInterceptor @Inject constructor(
    private val cookieJar: CustomCookieJar,
    private val dynamicBaseUrlInterceptor: DynamicBaseUrlInterceptor,
    private val sessionCleaner: SessionCleaner
) : Interceptor {

    private companion object {
        /** Относительный путь эндпоинта обновления токена. */
        const val REFRESH_TOKEN_PATH = "auth/get-token"

        /** Относительный путь эндпоинта входа: его 401 не требует refresh. */
        const val SIGN_IN_PATH = "auth/sign-in"

        /** Коды ответа, означающие невалидность access-токена. */
        val UNAUTHORIZED_CODES = setOf(401, 419)

        /** Таймауты отдельного клиента обновления токена (секунды). */
        const val REFRESH_TIMEOUT_SEC = 10L

        /** Полный таймаут вызова обновления токена (секунды). */
        const val REFRESH_CALL_TIMEOUT_SEC = 15L

        /**
         * Заголовки, которые нельзя копировать в запрос обновления.
         *
         * Тело и соединение относятся к исходному запросу; `Cookie` подставляет
         * BridgeInterceptor из [cookieJar] уже после прикладных интерсепторов.
         */
        val SKIPPED_HEADERS = setOf(
            "host", "content-length", "content-type", "transfer-encoding", "connection", "cookie"
        )
    }

    /** Блокировка, сериализующая попытки обновления токена между потоками OkHttp. */
    private val lock = Any()

    /**
     * Отдельный клиент для запроса обновления токена.
     *
     * Создаётся лениво и **без** [TokenInterceptor], чтобы исключить рекурсию.
     * Включает [dynamicBaseUrlInterceptor], чтобы запрос шёл на актуальный сервер.
     */
    private val refreshClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .addInterceptor(dynamicBaseUrlInterceptor)
            .connectTimeout(REFRESH_TIMEOUT_SEC, TimeUnit.SECONDS)
            .readTimeout(REFRESH_TIMEOUT_SEC, TimeUnit.SECONDS)
            .writeTimeout(REFRESH_TIMEOUT_SEC, TimeUnit.SECONDS)
            .callTimeout(REFRESH_CALL_TIMEOUT_SEC, TimeUnit.SECONDS)
            .build()
    }

     /**
     * Перехватчик HTTP-запросов для автоматического обновления токена аутентификации.
     *
     * При сетевой ошибке refresh возвращает исходный ответ 401/419 **через IOException**,
     * а не через обычный `Response`. Это позволяет `SafeApiCall` корректно мапить
     * такую ситуацию в [NetworkException] без преждевременного выхода из сессии.
     */
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val tokenBeforeRequest = cookieJar.getAccessToken()
        var response = chain.proceed(request)

        if (response.code !in UNAUTHORIZED_CODES) return response

        if (isRefreshRequest(request) || isSignInRequest(request)) {
            return response
        }

        synchronized(lock) {
            val currentToken = cookieJar.getAccessToken()
            if (currentToken != null && currentToken != tokenBeforeRequest) {
                response.close()
                return chain.proceed(request)
            }

            // Возвращаем результат refresh как Triple
            // true — обновлён; false — сервер отказал; null — сетевая ошибка.
            when (val refreshResult = refreshToken(request)) {
                true -> {
                    response.close()
                    response = chain.proceed(request)
                    if (response.code in UNAUTHORIZED_CODES) {
                        sessionCleaner.expireAsync()
                    }
                }

                false -> {
                    // Сессия мертва: повтор гарантированно вернёт 401 и лишь тратит запрос.
                    // Возвращаем исходный ответ как есть (не закрываем) — safeApiCall смапит 401/419.
                    sessionCleaner.expireAsync()
                }

                null -> {
                    response.close()
                    throw IOException(
                        "Не удалось обновить токен: сеть недоступна. " +
                                "Исходный код ответа: ${response.code}"
                    )
                }
            }
        }

        return response
    }

    /**
     * Выполняет синхронный запрос обновления токена.
     *
     * @param originalRequest Исходный запрос — источник хоста и заголовков.
     * @return true — токен обновлён; false — сервер отказал; null — сетевая ошибка.
     */
    private fun refreshToken(originalRequest: Request): Boolean? = try {
        refreshClient.newCall(buildRefreshRequest(originalRequest)).execute().use { refreshResponse ->
            if (refreshResponse.isSuccessful) {
                Timber.d("Токен успешно обновлён")
                true
            } else {
                Timber.w("Не удалось обновить токен, код ${refreshResponse.code}")
                false
            }
        }
    } catch (e: IOException) {
        Timber.w(e, "Сетевая ошибка при обновлении токена")
        null
    } catch (e: Exception) {
        Timber.e(e, "Неожиданная ошибка при обновлении токена")
        false
    }

    /**
     * Проверяет, является ли запрос вызовом эндпоинта обновления токена.
     *
     * @param request Проверяемый запрос.
     * @return true, если путь заканчивается на [REFRESH_TOKEN_PATH].
     */
    private fun isRefreshRequest(request: Request): Boolean =
        request.url.encodedPath.endsWith(REFRESH_TOKEN_PATH)

    /**
     * Проверяет, является ли запрос отправкой формы входа.
     *
     * @param request Проверяемый запрос.
     * @return true, если путь заканчивается на [SIGN_IN_PATH].
     */
    private fun isSignInRequest(request: Request): Boolean =
        request.url.encodedPath.endsWith(SIGN_IN_PATH)

    /**
     * Строит GET-запрос на [REFRESH_TOKEN_PATH] того же хоста.
     *
     * Путь и query исходного бизнес-запроса не используются — иначе запрос ушёл бы
     * в сам бизнес-эндпоинт. Прикладные заголовки (в частности `Accept` с версией API)
     * копируются, чтобы сервер вернул ответ в ожидаемом формате.
     *
     * @param originalRequest Исходный запрос-донор хоста и заголовков.
     * @return Готовый запрос обновления токена.
     */
    private fun buildRefreshRequest(originalRequest: Request): Request {
        val refreshUrl = originalRequest.url.newBuilder()
            .encodedPath("/$REFRESH_TOKEN_PATH")
            .query(null)
            .build()

        return Request.Builder()
            .url(refreshUrl)
            .get()
            .apply {
                originalRequest.headers.forEach { (name, value) ->
                    if (name.lowercase() !in SKIPPED_HEADERS) addHeader(name, value)
                }
            }
            .build()
    }
}