package com.example.myapplication.presentation.util

import androidx.compose.ui.unit.dp

/**
 * Стандартные размеры иконок приложения.
 *
 * Все значения масштабированы множителем [UiScale.Current],
 * поэтому меняются централизованно из одного места.
 */
object IconSize {
    /** Очень маленькая: индикаторы статуса подключения (SettingsScreen). */
    val Xs = 16.dp.scaled()

    /** Маленькая: иконки внутри кнопок (AuthScreen, SettingsScreen, PickerFieldButton). */
    val Sm = 18.dp.scaled()

    /** Инлайн-иконки в текстовых кнопках (DstPointListScreen). */
    val Inline = 20.dp.scaled()

    /** Стандартная: иконки статусов, шевроны раскрытия (QueueScreen, BucketScreen). */
    val Md = 24.dp.scaled()

    /** Крупная: иконка заказа продукта (ProductListScreen). */
    val Lg = 28.dp.scaled()

    /** Компактная кнопка-действие (IconButton в ProductListScreen). */
    val Action = 40.dp.scaled()

    /** Очень крупная: иконки ошибок и большие индикаторы загрузки. */
    val Xl = 48.dp.scaled()

    /** Аватар пользователя (PersonScreen). */
    val Avatar = 100.dp.scaled()
}