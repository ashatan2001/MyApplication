package com.example.myapplication.presentation.util

import androidx.compose.ui.unit.dp

/**
 * Размеры типовых компонентов UI: кнопки, поля, строки списков, индикаторы загрузки.
 */
object ComponentSize {
    /** Высота основной кнопки (AuthScreen, ArchiveScreen, SettingsScreen). */
    val ButtonHeight = 48.dp.scaled()

    /** Высота компактной кнопки (пагинация архива). */
    val SmallButtonHeight = 40.dp.scaled()

    /** Высота поля выбора даты/времени (PickerFieldButton). */
    val PickerFieldHeight = 44.dp.scaled()

    /** Минимальная высота строки списка (ProductListScreen). */
    val ListRowMinHeight = 56.dp.scaled()

    /** Минимальная зона нажатия IconButton по Material-гайдлайнам (Spacer в MainTopBar). */
    val IconButtonTouchTarget = 48.dp.scaled()

    /** Маленький индикатор загрузки (статус подключения в SettingsScreen). */
    val ProgressSm = 16.dp.scaled()

    /** Средний индикатор загрузки (пагинация архива). */
    val ProgressMd = 24.dp.scaled()

    /** Крупный индикатор загрузки (контент архива). */
    val ProgressLg = 32.dp.scaled()

    /** Очень крупный индикатор загрузки (оверлеи QueueScreen/ArchiveScreen). */
    val ProgressXl = 48.dp.scaled()

    /** Тонкая линия индикатора загрузки. */
    val ProgressStrokeThin = 2.dp.scaled()

    /** Толстая линия индикатора загрузки (оверлей QueueScreen). */
    val ProgressStrokeThick = 4.dp.scaled()

    /** Ширина и высота выпадающего поля количества записей (ArchiveScreen). */
    val RecordsFieldWidth = 90.dp.scaled()
    val RecordsFieldHeight = ButtonHeight

    /** Толщина рамки поля выбора даты (PickerFieldButton). */
    val BorderWidth = 1.dp.scaled()

    /**
     * Ширина цветной полосы-акцента слева от карточки списка.
     * Читается периферийным зрением и не крадёт ширину у контента (BucketList).
     */
    val AccentStripeWidth = 4.dp.scaled()
}