package com.example.myapplication.presentation.util

import androidx.compose.ui.unit.dp

/**
 * Шкала отступов приложения.
 *
 * Все значения масштабированы множителем [UiScale.Current],
 * поэтому меняются централизованно из одного места.
 */
object Spacing {
    /** Минимальный отступ. */
    val Xs = 4.dp.scaled()
    /** Промежуточный шаг: зазор между иконкой и текстом в текстовых кнопках. */
    val Xsm = 6.dp.scaled()
    /** Малый отступ. */
    val Sm = 8.dp.scaled()
    /** Промежуточный шаг: паддинги компактных таблиц, диалогов, баннеров. */
    val Smd = 12.dp.scaled()
    /** Средний отступ. */
    val Md = 16.dp.scaled()
    /** Большой отступ. */
    val Lg = 24.dp.scaled()
    /** Очень большой отступ. */
    val Xl = 32.dp.scaled()
    /** Максимальный отступ. */
    val Xxl = 48.dp.scaled()
}