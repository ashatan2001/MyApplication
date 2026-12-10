package com.example.data.util

import timber.log.Timber
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Предварительно созданные форматтеры дат.
 *
 * Создание [DateTimeFormatter] — дорогая операция; экземпляры потокобезопасны
 * и переиспользуются между вызовами. [Locale.ROOT] гарантирует парсинг
 * ASCII-цифр независимо от локали устройства.
 */
private object DateFormatters {
    /** ISO-8601 с миллисекундами: 2026-11-19T12:00:00.000 */
    val ISO_WITH_MILLIS: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS", Locale.ROOT)

    /** ISO-8601 без миллисекунд: 2026-11-19T12:00:00 */
    val ISO_WITHOUT_MILLIS: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT)

    /** Дата и время для отображения: 19.11.2026 12:00 */
    val DISPLAY_DATE_TIME: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss", Locale.ROOT)
}

/**
 * Парсит строку даты в [LocalDateTime].
 *
 * Пробует форматы в порядке убывания точности: с миллисекундами,
 * без миллисекунд. При неудаче возвращает null без логирования ошибки
 * (ошибки парсинга ожидаемы для старых записей и не являются
 * исключительной ситуацией).
 *
 * @param dateStr Строковое представление даты.
 * @return Распарсенная дата или null, если строка не соответствует
 *         ни одному поддерживаемому формату.
 */
fun parseDate(dateStr: String?): LocalDateTime? {
    if (dateStr.isNullOrBlank()) return null
    return try {
        LocalDateTime.parse(dateStr, DateFormatters.ISO_WITH_MILLIS)
    } catch (_: DateTimeParseException) {
        try {
            LocalDateTime.parse(dateStr, DateFormatters.ISO_WITHOUT_MILLIS)
        } catch (_: DateTimeParseException) {
            try {
                LocalDateTime.parse(dateStr, DateFormatters.DISPLAY_DATE_TIME)
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }
}