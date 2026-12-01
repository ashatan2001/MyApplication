package com.example.myapplication.presentation.ui.archive

import android.annotation.SuppressLint
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.presentation.util.*

/**
 * Таблица архива с постраничной навигацией.
 *
 * Поведение колонок адаптивное: если доступная ширина не меньше суммарной
 * ширины колонок, колонки растягиваются пропорционально базовым ширинам
 * ([Modifier.weight]); иначе таблица прокручивается горизонтально общим
 * [ScrollState] для шапки и строк. Скрытие панели фильтров автоматически
 * переключает таблицу в режим растяжения, когда ширины начинает хватать.
 *
 * @param type Тип архива, определяющий набор колонок.
 * @param rows Строки текущей страницы.
 * @param isLoadingPage Флаг загрузки страницы (оверлей с индикатором).
 * @param currentPage Номер текущей страницы.
 * @param totalPages Общее количество страниц.
 * @param onPreviousPage Переход на предыдущую страницу.
 * @param onNextPage Переход на следующую страницу.
 * @param modifier Модификатор контейнера таблицы.
 */
@Composable
internal fun ArchiveTable(
    type: ArchiveType,
    rows: List<ArchiveRow>,
    isLoadingPage: Boolean,
    currentPage: Int,
    totalPages: Int,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val columns = remember(type) { tableColumns(type) }
    val requiredWidth = DateColumnWidth + columns.fold(0.dp) { acc, c -> acc + c.width }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val stretch = this.maxWidth >= requiredWidth

        Column(modifier = Modifier.fillMaxWidth()) {
            TableHeader(columns = columns, stretch = stretch, scrollState = scrollState)
            HorizontalDivider()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    itemsIndexed(
                        items = rows,
                        key = { index, row ->
                            when (row) {
                                is ArchiveRow.EventRow -> "event_${row.event.id}_$index"
                                is ArchiveRow.HandLoadRow -> "handload_${row.handLoad.id}_$index"
                            }
                        },
                    ) { _, row ->
                        TableRow(
                            row = row,
                            columns = columns,
                            stretch = stretch,
                            scrollState = scrollState,
                        )
                    }
                }
                // Оверлей лоадера при переключении страниц.
                if (isLoadingPage) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                MaterialTheme.colorScheme.surface.copy(alpha = AppAlpha.Scrim),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(ComponentSize.ProgressXl))
                    }
                }
            }
            PaginationRow(
                currentPage = currentPage,
                totalPages = totalPages,
                isLoadingPage = isLoadingPage,
                centered = stretch,
                onPreviousPage = onPreviousPage,
                onNextPage = onNextPage,
            )
        }
    }
}

/**
 * Шапка таблицы.
 *
 * В режиме [stretch] колонки растягиваются на всю ширину,
 * иначе прокручиваются горизонтально синхронно со строками.
 *
 * @param columns Описание колонок.
 * @param stretch Режим растяжения колонок.
 * @param scrollState Общий state горизонтальной прокрутки шапки и строк.
 */
@Composable
private fun TableHeader(
    columns: List<TableColumn>,
    stretch: Boolean,
    scrollState: ScrollState,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = Spacing.Sm),
    ) {
        HeaderCell("Дата и время", Modifier.width(DateColumnWidth))
        if (stretch) {
            columns.forEach { column ->
                HeaderCell(column.title, Modifier.weight(column.width.value))
            }
        } else {
            Row(modifier = Modifier.horizontalScroll(scrollState)) {
                columns.forEach { column ->
                    HeaderCell(column.title, Modifier.width(column.width))
                }
            }
        }
    }
}

/**
 * Ячейка шапки таблицы.
 *
 * @param text Заголовок колонки.
 * @param modifier Модификатор, задающий ширину или вес колонки.
 */
@Composable
private fun HeaderCell(
    text: String,
    modifier: Modifier,
) {
    Text(
        text = text,
        modifier = modifier.padding(horizontal = Spacing.Sm),
        fontWeight = FontWeight.Bold,
        fontSize = AppFontSize.Caption,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Строка таблицы: фиксированная колонка даты и ячейки данных,
 * растягиваемые или прокручиваемые в зависимости от режима [stretch].
 *
 * @param row Строка архива.
 * @param columns Описание колонок.
 * @param stretch Режим растяжения колонок.
 * @param scrollState Общий state горизонтальной прокрутки шапки и строк.
 */
@Composable
private fun TableRow(
    row: ArchiveRow,
    columns: List<TableColumn>,
    stretch: Boolean,
    scrollState: ScrollState,
) {
    val values = cellValues(row)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.Xsm),
    ) {
        Box(
            modifier = Modifier
                .width(DateColumnWidth)
                .padding(horizontal = Spacing.Sm),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = dateText(row),
                fontSize = AppFontSize.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (stretch) {
            values.forEachIndexed { index, text ->
                CellText(text, Modifier.weight(columns[index].width.value))
            }
        } else {
            Row(modifier = Modifier.horizontalScroll(scrollState)) {
                values.forEachIndexed { index, text ->
                    CellText(text, Modifier.width(columns[index].width))
                }
            }
        }
    }
}

/**
 * Ячейка данных таблицы.
 *
 * @param text Значение ячейки.
 * @param modifier Модификатор, задающий ширину или вес колонки.
 */
@Composable
private fun CellText(
    text: String,
    modifier: Modifier,
) {
    Box(
        modifier = modifier.padding(horizontal = Spacing.Sm),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            fontSize = AppFontSize.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}