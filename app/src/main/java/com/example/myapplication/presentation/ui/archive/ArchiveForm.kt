package com.example.myapplication.presentation.ui.archive

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.example.myapplication.presentation.ui.PickerFieldButton
import com.example.myapplication.presentation.util.*

/**
 * Форма фильтров архива: тип архива, период, размер страницы и кнопка загрузки.
 *
 * На [WindowSize.MEDIUM] поля дат размещаются в две колонки для экономии высоты.
 * Состояние раскрытия выпадающих списков локальное ([remember]): при сворачивании
 * панели фильтров меню должно закрываться, переживать смерть процесса ему не нужно.
 *
 * @param state Текущее состояние экрана.
 * @param modifier Модификатор контейнера формы.
 * @param onTypeChange Смена типа архива.
 * @param onRecordsChange Смена количества записей на странице.
 * @param onLoadClick Запуск загрузки архива.
 * @param onShowStartPicker Открытие диалога выбора даты начала.
 * @param onShowEndPicker Открытие диалога выбора даты окончания.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArchiveForm(
    state: ArchiveScreenState,
    modifier: Modifier = Modifier,
    onTypeChange: (ArchiveType) -> Unit,
    onRecordsChange: (String) -> Unit,
    onLoadClick: () -> Unit,
    onShowStartPicker: () -> Unit,
    onShowEndPicker: () -> Unit,
) {
    val windowSize = rememberWindowSize()
    var typeExpanded by remember { mutableStateOf(false) }
    var recordsExpanded by remember { mutableStateOf(false) }
    val recordsOptions = listOf("25", "50", "100", "200")

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        ExposedDropdownMenuBox(
            expanded = typeExpanded,
            onExpandedChange = { typeExpanded = !typeExpanded },
        ) {
            OutlinedTextField(
                value = state.selectedType.title,
                onValueChange = {},
                readOnly = true,
                label = { Text("Тип архива", fontSize = AppFontSize.Body) },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    .clip(AppShape.Medium),
                shape = AppShape.Medium,
                textStyle = LocalTextStyle.current.copy(fontSize = AppFontSize.Field),
            )
            ExposedDropdownMenu(
                expanded = typeExpanded,
                onDismissRequest = { typeExpanded = false },
            ) {
                ArchiveType.entries.forEach { type ->
                    DropdownMenuItem(
                        text = { Text(type.title, fontSize = AppFontSize.Field) },
                        onClick = {
                            onTypeChange(type)
                            typeExpanded = false
                        },
                    )
                }
            }
        }

        if (windowSize == WindowSize.MEDIUM) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                DateField(
                    label = "Дата и время начала",
                    value = state.startDate,
                    onClick = onShowStartPicker,
                    modifier = Modifier.weight(1f),
                )
                DateField(
                    label = "Дата и время окончания",
                    value = state.endDate,
                    onClick = onShowEndPicker,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            DateField(
                label = "Дата и время начала",
                value = state.startDate,
                onClick = onShowStartPicker,
                modifier = Modifier.fillMaxWidth(),
            )
            DateField(
                label = "Дата и время окончания",
                value = state.endDate,
                onClick = onShowEndPicker,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xsm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExposedDropdownMenuBox(
                expanded = recordsExpanded,
                onExpandedChange = { recordsExpanded = !recordsExpanded },
            ) {
                OutlinedTextField(
                    value = state.records,
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = recordsExpanded)
                    },
                    modifier = Modifier
                        .width(ComponentSize.RecordsFieldWidth)
                        .height(ComponentSize.RecordsFieldHeight)
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                        .clip(AppShape.Medium),
                    shape = AppShape.Medium,
                    textStyle = LocalTextStyle.current.copy(fontSize = AppFontSize.Field),
                )
                ExposedDropdownMenu(
                    expanded = recordsExpanded,
                    onDismissRequest = { recordsExpanded = false },
                ) {
                    recordsOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option, fontSize = AppFontSize.Field) },
                            onClick = {
                                onRecordsChange(option)
                                recordsExpanded = false
                            },
                        )
                    }
                }
            }
            Button(
                onClick = onLoadClick,
                enabled = !state.isLoading,
                modifier = Modifier
                    .height(ComponentSize.ButtonHeight)
                    .weight(1f)
                    .clip(AppShape.Medium),
                shape = AppShape.Medium,
                contentPadding = PaddingValues(horizontal = Spacing.Smd),
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(IconSize.Sm),
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text(
                        "Загрузить",
                        fontSize = AppFontSize.Field,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

/**
 * Подписанное поле выбора даты/времени периода.
 *
 * @param label Подпись над полем.
 * @param value Текущее значение даты (пустое — показывается плейсхолдер).
 * @param onClick Открытие диалога выбора.
 * @param modifier Модификатор контейнера поля.
 */
@Composable
private fun DateField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            label,
            fontSize = AppFontSize.Caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PickerFieldButton(
            value = value.ifBlank { "дд.мм.гггг чч:мм" },
            icon = Icons.Default.CalendarToday,
            onClick = onClick,
            shape = AppShape.Medium,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}