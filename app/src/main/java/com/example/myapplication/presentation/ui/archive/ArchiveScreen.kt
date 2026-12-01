package com.example.myapplication.presentation.ui.archive

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myapplication.presentation.ui.NativeDateTimePickerDialog
import com.example.myapplication.presentation.util.DateTimeFormatters.parseToUtcMillis
import com.example.myapplication.presentation.util.LayoutSize
import com.example.myapplication.presentation.util.Spacing
import com.example.myapplication.presentation.util.WindowSize
import com.example.myapplication.presentation.util.rememberWindowSize
import com.example.myapplication.presentation.viewmodel.ArchiveViewModel

/**
 * Экран архива: только адаптивная раскладка и диалоги выбора периода.
 *
 * Разметка по [WindowSize]:
 * - [WindowSize.COMPACT] — сворачиваемая карточка фильтров над таблицей;
 * - [WindowSize.MEDIUM] — то же, поля дат в форме идут в две колонки;
 * - [WindowSize.EXPANDED] — скрываемая боковая панель слева, таблица справа.
 *
 * Содержимое вынесено по файлам: панель фильтров — [FiltersCard] /
 * [FiltersPanelHeader], форма — [ArchiveForm], результат — [ArchiveContent].
 * Состояние раскрытия панели и флаги пикеров хранятся в rememberSaveable
 * и переживают смену конфигурации и смерть процесса.
 *
 * @param viewModel [ArchiveViewModel] для управления состоянием экрана.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(viewModel: ArchiveViewModel = hiltViewModel()) {
    // collectAsStateWithLifecycle — сбор останавливается, когда экран уходит из STARTED.
    val state by viewModel.state.collectAsStateWithLifecycle()
    val windowSize = rememberWindowSize()

    var showStartPicker by rememberSaveable { mutableStateOf(false) }
    var showEndPicker by rememberSaveable { mutableStateOf(false) }
    var filtersExpanded by rememberSaveable { mutableStateOf(true) }

    when (windowSize) {
        // Планшет горизонтально: скрываемая форма слева, таблица справа.
        WindowSize.EXPANDED -> {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                // AnimatedVisibility — непосредственный ребёнок Row (RowScope),
                // поэтому резолвится RowScope-перегрузка без конфликта областей видимости.
                AnimatedVisibility(
                    visible = filtersExpanded,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut() + shrinkHorizontally(),
                    label = "filters_side_panel",
                ) {
                    Row(modifier = Modifier.fillMaxHeight()) {
                        Column(
                            modifier = Modifier
                                .width(LayoutSize.FormSidePanelWidth)
                                .fillMaxHeight(),
                        ) {
                            FiltersPanelHeader(
                                expanded = true,
                                state = state,
                                onToggle = { filtersExpanded = false },
                                isSidePanel = true
                            )
                            HorizontalDivider()
                            ArchiveForm(
                                state = state,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = Spacing.Smd, vertical = Spacing.Sm),
                                onTypeChange = viewModel::updateType,
                                onRecordsChange = viewModel::updateRecords,
                                onLoadClick = viewModel::loadArchive,
                                onShowStartPicker = { showStartPicker = true },
                                onShowEndPicker = { showEndPicker = true },
                            )
                        }
                        VerticalDivider(modifier = Modifier.fillMaxHeight())
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    // Свёрнутая панель: строка-заголовок с кнопкой раскрытия над таблицей.
                    if (!filtersExpanded) {
                        FiltersPanelHeader(
                            expanded = false,
                            state = state,
                            onToggle = { filtersExpanded = true },
                            isSidePanel = true
                        )
                    }
                    ArchiveContent(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onPreviousPage = viewModel::previousPage,
                        onNextPage = viewModel::nextPage,
                        onClearError = viewModel::clearError,
                    )
                }
            }
        }

        // Телефон и планшет вертикально: сворачиваемая карточка фильтров над таблицей.
        else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Spacing.Smd, vertical = Spacing.Sm),
            ) {
                FiltersCard(
                    expanded = filtersExpanded,
                    onToggle = { filtersExpanded = !filtersExpanded },
                    state = state,
                    onTypeChange = viewModel::updateType,
                    onRecordsChange = viewModel::updateRecords,
                    onLoadClick = viewModel::loadArchive,
                    onShowStartPicker = { showStartPicker = true },
                    onShowEndPicker = { showEndPicker = true },
                )
                Spacer(modifier = Modifier.height(Spacing.Sm))
                ArchiveContent(
                    state = state,
                    modifier = Modifier.weight(1f),
                    onPreviousPage = viewModel::previousPage,
                    onNextPage = viewModel::nextPage,
                    onClearError = viewModel::clearError,
                )
            }
        }
    }

    // null (вместо System.currentTimeMillis) открывает пикер на «сегодня»,
    // а не подсвечивает случайно выбранный день при пустом поле.
    if (showStartPicker) {
        NativeDateTimePickerDialog(
            initialDateMillis = parseToUtcMillis(state.startDate),
            onDismiss = { showStartPicker = false },
            onDateTimeSelected = { formattedString ->
                viewModel.updateStartDate(formattedString)
                showStartPicker = false
            },
        )
    }
    if (showEndPicker) {
        NativeDateTimePickerDialog(
            initialDateMillis = parseToUtcMillis(state.endDate),
            onDismiss = { showEndPicker = false },
            onDateTimeSelected = { formattedString ->
                viewModel.updateEndDate(formattedString)
                showEndPicker = false
            },
        )
    }
}