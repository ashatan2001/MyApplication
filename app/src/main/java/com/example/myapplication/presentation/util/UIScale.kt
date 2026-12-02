package com.example.myapplication.presentation.util

import com.example.myapplication.presentation.util.UiScale.Current


/**
 * Developer-параметр масштабирования интерфейса.
 *
 * В UI не выносится и не персистится. Рабочий процесс: в debug-сборке подобрать
 * значение плавающим тюнером (DebugScaleHost), затем зафиксировать его в [Current].
 * В release-сборке масштаб всегда равен [Current].
 */
object UiScale {
    /** Рабочий множитель всех дизайн-токенов: +15% к базовым размерам. */
    const val Current = 1.15f

    /** Нижняя граница debug-тюнера. */
    const val Min = 1.0f

    /** Верхняя граница debug-тюнера (+50%). */
    const val Max = 1.5f

    /** Шаг debug-тюнера. */
    const val Step = 0.05f
}