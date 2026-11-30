package com.example.myapplication.presentation.ui.archive

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.presentation.util.ArchiveRow
import com.example.myapplication.presentation.util.ArchiveType
import com.example.myapplication.presentation.util.DateTimeFormatters

/**
 * Ширина фиксированной колонки с датой в таблице.
 * Специфична для экрана архива, поэтому остаётся константой фичи.
 */
internal val DateColumnWidth: Dp = 160.dp

/**
 * Описание колонки таблицы: заголовок и базовая ширина.
 *
 * @property title Заголовок колонки.
 * @property width Базовая ширина колонки (используется и как вес при растяжении).
 */
internal data class TableColumn(
    val title: String,
    val width: Dp,
)

/**
 * Возвращает описание колонок таблицы для выбранного типа архива.
 *
 * Ширины колонок — данные конкретного экрана, поэтому заданы локально.
 *
 * @param type Тип архива.
 * @return Список колонок с заголовками и базовыми ширинами.
 */
internal fun tableColumns(type: ArchiveType): List<TableColumn> =
    when (type) {
        ArchiveType.EVENTS -> {
            listOf(
                TableColumn("Сотрудник", 150.dp),
                TableColumn("Оборудование", 200.dp),
                TableColumn("Упр. служба", 150.dp),
                TableColumn("Место", 150.dp),
                TableColumn("Класс", 120.dp),
                TableColumn("Текст", 250.dp),
            )
        }
        ArchiveType.HAND_LOADS -> {
            listOf(
                TableColumn("Место", 150.dp),
                TableColumn("Статус", 120.dp),
                TableColumn("Оборудование", 150.dp),
                TableColumn("Вместимость дозатора, кг", 200.dp),
                TableColumn("Компонент", 150.dp),
            )
        }
    }

/**
 * Извлекает текстовые значения ячеек строки таблицы.
 *
 * @param row Строка архива.
 * @return Список значений ячеек в порядке колонок [tableColumns].
 */
internal fun cellValues(row: ArchiveRow): List<String> =
    when (row) {
        is ArchiveRow.EventRow -> {
            listOf(
                row.event.person?.fullName ?: "—",
                row.event.equipment?.name ?: "—",
                row.event.deviceName ?: "—",
                row.event.workPlaceName ?: "—",
                row.event.className ?: "—",
                row.event.text ?: "—",
            )
        }
        is ArchiveRow.HandLoadRow -> {
            listOf(
                row.handLoad.workPlaceName ?: "—",
                row.handLoad.status.toString(),
                row.handLoad.equipment?.name ?: "—",
                row.handLoad.equipmentCapacity.toString(),
                row.handLoad.component?.name ?: "—",
            )
        }
    }

/**
 * Извлекает строковое представление даты события для фиксированной колонки.
 *
 * @param row Строка архива.
 * @return Дата в формате "dd.MM.yyyy HH:mm:ss" либо заглушка, если даты нет.
 */
internal fun dateText(row: ArchiveRow): String =
    when (row) {
        is ArchiveRow.EventRow -> {
            row.event.date?.format(DateTimeFormatters.dateTimeFormatter) ?: "Дата не указана"
        }
        is ArchiveRow.HandLoadRow -> {
            row.handLoad.date?.format(DateTimeFormatters.dateTimeFormatter) ?: "Дата не указана"
        }
    }