package com.example.myapplication.presentation.util

/**
 * Уровни прозрачности для оверлеев, подложек и рамок.
 */
object AppAlpha {
    /** Плотный оверлей блокировки экрана при сетевой операции (QueueScreen). */
    const val ScrimStrong = 0.85f

    /** Оверлей загрузки страницы (ArchiveScreen). */
    const val Scrim = 0.6f

    /** Полупрозрачная подложка поля выбора даты (PickerFieldButton). */
    const val SubtleContainer = 0.3f

    /** Полупрозрачная рамка поля выбора даты (PickerFieldButton). */
    const val SubtleBorder = 0.5f

    /**
     * Приглушённый контент в заблокированном состоянии (стандарт Material 3 — 38 %).
     * Применяется к иконкам и тексту недоступных действий (BucketList).
     */
    const val DisabledContent = 0.38f

    /**
     * Тонированная подложка chip: цвет статуса остаётся узнаваемым,
     * но текст поверх него читается (chip состояния телеги).
     */
    const val TonalContainer = 0.12f

    /**
     * Подложка обособленной плашки действий: отделяет блок от основного
     * содержимого, не перетягивая внимание (плашка «Разгрузка»).
     */
    const val PanelContainer = 0.6f

    /** Прозрачность подсветки строки: фон не мешает читать текст. */
    const val ArrivalHightlight = 0.2f
}