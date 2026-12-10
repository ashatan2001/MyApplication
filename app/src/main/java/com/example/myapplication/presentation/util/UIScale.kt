package com.example.myapplication.presentation.util

import androidx.compose.ui.unit.*
import com.example.myapplication.presentation.util.UiScale.Current

/**
 * Developer-параметр масштабирования интерфейса.
 *
 * Единственная точка управления размером всего UI: множитель применяется
 * к дизайн-токенам (Spacing, IconSize, ComponentSize, LayoutSize, AppFontSize,
 * AppShape) и типографике (Type.kt) при инициализации приложения.
 *
 * В UI не выносится и не персистится: значение меняется только правкой
 * константы [Current] в коде с последующей пересборкой.
 * Рекомендованный диапазон: 1.0 (базовый размер) … 1.5 (+50%).
 */
object UiScale {
    /** Рабочий множитель всех дизайн-токенов. */
    const val Current: Float = 1.25f
}

/**
 * Масштабирует размер в dp рабочим множителем [UiScale.Current].
 *
 * Используется при объявлении дизайн-токенов и фичевых констант
 * (например, ширин колонок таблицы архива).
 *
 * @return Размер, умноженный на [UiScale.Current].
 */
fun Dp.scaled(): Dp = this * Current

/**
 * Масштабирует размер текста в sp рабочим множителем [UiScale.Current].
 *
 * Значения в em и неопределённые (TextUnit.Unspecified) возвращаются без
 * изменений, чтобы не ломать стили с наследуемыми размерами. Системный
 * масштаб шрифта пользователя (fontScale) сохраняется и применяется поверх.
 *
 * @return Размер в sp, умноженный на [UiScale.Current], либо исходное значение.
 */
fun TextUnit.scaled(): TextUnit =
    if (isSpecified && type == TextUnitType.Sp) (value * Current).sp else this