package com.example.myapplication.presentation.util

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Утилитарный объект для валидации и нормализации URL-адресов сервера.
 *
 * Нормализация совпадает с data-слоем (SettingsRepositoryImpl.normalizeUrl):
 * одинаковый дефолт схемы и завершающий слэш. Парсер — OkHttp [okhttp3.HttpUrl],
 * тот же, что в DynamicBaseUrlInterceptor: прошедший валидацию адрес
 * гарантированно обрабатывается сетевым слоем (java.net.URI был строже и
 * отклонял, например, хосты с подчёркиванием, допустимые для OkHttp).
 */
object UrlValidator {

    /**
     * Схема, подставляемая при отсутствии явной схемы во вводе.
     *
     * http:// — потому что целевой сервер не поддерживает TLS.
     * При появлении HTTPS на сервере заменить на "https" СИНХРОННО
     * с SettingsRepositoryImpl.normalizeUrl, иначе валидация и сохранение разойдутся.
     */
    private const val DEFAULT_SCHEME = "http"

    /**
     * Результат валидации адреса.
     */
    sealed class ValidationResult {
        /**
         * Адрес корректен.
         *
         * @property normalizedUrl Адрес с гарантированной схемой и завершающим слэшем.
         * @property isCleartext true, если итоговая схема — http: трафик не шифруется.
         */
        data class Valid(
            val normalizedUrl: String,
            val isCleartext: Boolean
        ) : ValidationResult()

        /**
         * Адрес некорректен.
         *
         * @property message Человекочитаемая причина отказа для показа в UI.
         */
        data class Invalid(val message: String) : ValidationResult()
    }

    /**
     * Валидирует введённый адрес сервера.
     *
     * Проверяет: непустоту, парсинг OkHttp (схема http/https, непустой хост,
     * корректный порт), отсутствие учётных данных в URL (user:pass@ утекает в логи).
     *
     * @param url Строка, введённая пользователем (схема необязательна).
     * @return [ValidationResult.Valid] с нормализованным адресом и флагом cleartext,
     *         либо [ValidationResult.Invalid] с причиной.
     */
    fun validate(url: String): ValidationResult {
        if (url.isBlank()) {
            return ValidationResult.Invalid("URL не может быть пустым")
        }
        val normalized = normalize(url)
        val httpUrl = normalized.toHttpUrlOrNull()
            ?: return ValidationResult.Invalid("Некорректный формат URL (поддерживаются http и https)")
        if (httpUrl.username.isNotEmpty() || httpUrl.password.isNotEmpty()) {
            return ValidationResult.Invalid("URL не должен содержать логин/пароль вида user:pass@host")
        }
        return ValidationResult.Valid(
            normalizedUrl = normalized,
            isCleartext = httpUrl.scheme == "http"
        )
    }

    /**
     * Нормализует URL: обрезает пробелы, подставляет схему по умолчанию
     * при её отсутствии (регистронезависимо) и добавляет завершающий слэш.
     *
     * @param url Исходная строка адреса.
     * @return Нормализованный адрес; поведение идентично data-слою.
     */
    fun normalize(url: String): String {
        val trimmed = url.trim()
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "$DEFAULT_SCHEME://$trimmed"
        }
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }

    /**
     * Проверяет, приведёт ли ввод к незашифрованному HTTP-соединению.
     *
     * Пустой ввод не считается HTTP — баннер не показывается на пустом поле.
     *
     * @param url Строка, введённая пользователем.
     * @return true, если итоговый адрес использует схему http.
     */
    fun isCleartext(url: String): Boolean =
        url.isNotBlank() && normalize(url).startsWith("http://", ignoreCase = true)
}