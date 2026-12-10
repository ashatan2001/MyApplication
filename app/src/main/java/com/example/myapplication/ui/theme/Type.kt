package com.example.myapplication.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.myapplication.presentation.util.scaled

/**
 * Базовая типографика приложения — эталонные размеры при масштабе 1.0.
 * Не используется напрямую: в тему попадает масштабированная копия [Typography].
 */
private val BaseTypography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
)

/**
 * Возвращает копию текстового стиля с размерами, умноженными на UiScale.Current.
 *
 * Масштабируются fontSize, lineHeight и letterSpacing; неопределённые
 * значения (Unspecified) остаются нетронутыми.
 *
 * @return Копия стиля с масштабированными метриками текста.
 */
private fun TextStyle.scaled(): TextStyle = copy(
    fontSize = fontSize.scaled(),
    lineHeight = lineHeight.scaled(),
    letterSpacing = letterSpacing.scaled(),
)

/**
 * Возвращает копию типографики со всеми пятнадцатью стилями Material 3,
 * масштабированными рабочим множителем UiScale.Current.
 *
 * @return Новая типографика для MaterialTheme.
 */
private fun Typography.scaled(): Typography = Typography(
    displayLarge = displayLarge.scaled(),
    displayMedium = displayMedium.scaled(),
    displaySmall = displaySmall.scaled(),
    headlineLarge = headlineLarge.scaled(),
    headlineMedium = headlineMedium.scaled(),
    headlineSmall = headlineSmall.scaled(),
    titleLarge = titleLarge.scaled(),
    titleMedium = titleMedium.scaled(),
    titleSmall = titleSmall.scaled(),
    bodyLarge = bodyLarge.scaled(),
    bodyMedium = bodyMedium.scaled(),
    bodySmall = bodySmall.scaled(),
    labelLarge = labelLarge.scaled(),
    labelMedium = labelMedium.scaled(),
    labelSmall = labelSmall.scaled(),
)

/**
 * Типографика, применяемая в MaterialTheme: базовая шкала, умноженная
 * на developer-множитель UiScale.Current.
 */
val Typography: Typography = BaseTypography.scaled()