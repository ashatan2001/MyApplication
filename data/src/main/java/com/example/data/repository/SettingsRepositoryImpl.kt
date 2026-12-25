package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.network.HeadersInterceptor
import com.example.data.repository.SettingsRepositoryImpl.Companion.ALIVE_CODES
import com.example.data.repository.SettingsRepositoryImpl.Companion.PROBE_PATH
import com.example.domain.exception.NetworkConnectionException
import com.example.domain.exception.ServerApiException
import com.example.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import timber.log.Timber
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * DataStore настроек; повреждённый файл пересоздаётся пустыми настройками.
 */
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

/**
 * Реализация репозитория настроек на Jetpack DataStore.
 *
 * Хранит пользовательский URL сервера и умеет проверять его доступность
 * реальным запросом к существующему эндпоинту API.
 *
 * `@Singleton` обязателен: без него Hilt создавал новый экземпляр на каждую
 * точку инъекции вместе с отдельным `probeClient` и пулом соединений.
 *
 * @param context Контекст приложения для доступа к DataStore.
 * @param headersInterceptor Добавляет заголовок Accept с версией API.
 */
@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val headersInterceptor: HeadersInterceptor
) : SettingsRepository {

    /** Ключ для хранения URL сервера в DataStore. */
    private val serverUrlKey = stringPreferencesKey("server_url")

    private companion object {
        /**
         * Эндпоинт-«пробник»: существует на сервере и отвечает даже без сессии.
         * Корень "/" не используется — там нет маршрута, сервер вернёт 404.
         */
        const val PROBE_PATH = "auth/get-token"

        /**
         * Коды, доказывающие, что API развёрнут и отвечает.
         * 401/403/419 означают «нет авторизации», но сервер при этом полностью доступен.
         */
        val ALIVE_CODES = setOf(200, 204, 401, 403, 419)
    }

    /**
     * HTTP-клиент исключительно для проверки доступности.
     *
     * Намеренно НЕ содержит DynamicBaseUrlInterceptor: тот подменил бы хост
     * на сохранённый в DataStore, и проверялся бы старый адрес вместо введённого.
     * HeadersInterceptor нужен, чтобы сервер получил корректную версию API.
     */
    private val probeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .addInterceptor(headersInterceptor)
            .build()
    }

    /**
     * Поток URL сервера, устойчивый к ошибкам ввода-вывода.
     *
     * Без `catch` исключение уходило в `stateIn(viewModelScope)` и роняло приложение.
     */
    override val serverUrl: Flow<String> = context.settingsDataStore.data
        .catch { e ->
            if (e is IOException) {
                Timber.e(e, "Сбой чтения app_settings, считаем адрес не заданным")
                emit(emptyPreferences())
            } else throw e
        }
        .map { it[serverUrlKey].orEmpty() }

    /**
     * Сохраняет новый URL сервера после нормализации и проверки парсинга.
     *
     * Последний рубеж валидации (первый — UrlValidator во ViewModel): адрес,
     * который не разбирается OkHttp или содержит учётные данные, не попадает
     * в DataStore и не уходит в DynamicBaseUrlInterceptor.
     *
     * @param url Новый адрес сервера.
     * @throws IllegalArgumentException если адрес не парсится как http/https URL
     *         или содержит логин/пароль вида user:pass@host.
     */
    override suspend fun saveServerUrl(url: String) {
        val normalizedUrl = normalizeUrl(url)
        val parsed = normalizedUrl.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Некорректный адрес сервера: $url")
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
            throw IllegalArgumentException("URL не должен содержать логин/пароль вида user:pass@host")
        }
        context.settingsDataStore.edit { it[serverUrlKey] = normalizedUrl }
    }

    /** Сбрасывает URL, удаляя сохранённое значение. */
    override suspend fun resetToDefault() {
        context.settingsDataStore.edit { it.remove(serverUrlKey) }
    }

    /**
     * Проверяет доступность API по указанному адресу.
     *
     * Выполняет GET к [PROBE_PATH] с заголовком версии API. Успехом считаются
     * коды из [ALIVE_CODES]: они подтверждают, что сервер жив и маршрут существует.
     * 404 на этом пути означает неверный базовый адрес (например, забыт префикс).
     *
     * Запрос выполняется асинхронно через `enqueue` и подвешен на
     * [suspendCancellableCoroutine]: отмена корутины (уход с экрана) отменяет
     * OkHttp-вызов, освобождая соединение и поток, а не дожидаясь таймаута.
     *
     * @param url Адрес сервера, введённый пользователем (схема необязательна).
     * @throws NetworkConnectionException при сетевой ошибке или некорректном адресе.
     * @throws ServerApiException если сервер ответил неожиданным кодом.
     */
    override suspend fun testConnection(url: String) = withContext(Dispatchers.IO) {
        val baseUrl = normalizeUrl(url).toHttpUrlOrNull()
            ?: throw NetworkConnectionException("Некорректный адрес сервера: $url")

        val probeUrl = baseUrl.newBuilder().addPathSegments(PROBE_PATH).build()
        val request = Request.Builder().url(probeUrl).get().build()
        val call = probeClient.newCall(request)

        try {
            val code = suspendCancellableCoroutine { continuation ->
                continuation.invokeOnCancellation { call.cancel() }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(e)
                        }
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use {
                            if (continuation.isActive) {
                                continuation.resume(it.code)
                            }
                        }
                    }
                })
            }
            Timber.d("Проверка сервера $probeUrl → HTTP $code")
            if (code !in ALIVE_CODES) {
                throw ServerApiException(
                    "Сервер ответил HTTP $code. Проверьте адрес и версию API"
                )
            }
        } catch (e: SocketTimeoutException) {
            throw NetworkConnectionException("Превышено время ожидания ответа от сервера", e)
        } catch (e: UnknownHostException) {
            throw NetworkConnectionException("Хост не найден. Проверьте адрес сервера", e)
        } catch (e: IOException) {
            throw NetworkConnectionException("Не удалось соединиться с сервером: ${e.message}", e)
        }
    }

    /**
     * Нормализует введённый адрес: подставляет схему и завершающий слэш.
     *
     * ВНИМАНИЕ: схема по умолчанию — http://, это НАМЕРЕННОЕ решение:
     * целевой сервер не поддерживает HTTPS. Риск открытой передачи данных
     * компенсируется UI-предупреждением (HttpWarningBanner) и сетевой средой
     * (доверенная LAN/VPN). Поведение синхронизировано с UrlValidator.normalize
     * в presentation-слое; при появлении TLS на сервере менять ОБА места.
     *
     * Распознавание схемы регистронезависимо: "HTTP://host" не превращается
     * в "http://HTTP://host".
     *
     * @param raw Строка, введённая пользователем.
     * @return Нормализованный адрес с гарантированной схемой и завершающим слэшем.
     */
    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }
}