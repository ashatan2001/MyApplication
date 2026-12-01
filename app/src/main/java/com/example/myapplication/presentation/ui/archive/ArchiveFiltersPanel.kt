package com.example.myapplication.presentation.ui.archive

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.myapplication.presentation.util.*

/**
 * Сворачиваемая карточка «Фильтры и сортировка» для компактной вёрстки.
 *
 * Оформлена по паттерну раскрывающихся карточек проекта (BucketItem, TerminalCard):
 * кликабельная шапка с вращающимся шевроном, тело — [ArchiveForm] под разделителем.
 * Сворачивание анимировано (fade + expand/shrinkVertically); свёрнутая шапка
 * показывает сводку активных фильтров.
 *
 * AnimatedVisibility — непосредственный ребёнок ColumnScope-лямбды Card,
 * поэтому выбирается перегрузка ColumnScope.AnimatedVisibility.
 *
 * @param expanded Раскрыта ли панель фильтров.
 * @param onToggle Колбэк переключения раскрытия.
 * @param state Текущее состояние экрана (для формы и сводки фильтров).
 * @param onTypeChange Смена типа архива.
 * @param onRecordsChange Смена количества записей на странице.
 * @param onLoadClick Запуск загрузки архива.
 * @param onShowStartPicker Открытие диалога выбора даты начала.
 * @param onShowEndPicker Открытие диалога выбора даты окончания.
 */
@Composable
internal fun FiltersCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    state: ArchiveScreenState,
    onTypeChange: (ArchiveType) -> Unit,
    onRecordsChange: (String) -> Unit,
    onLoadClick: () -> Unit,
    onShowStartPicker: () -> Unit,
    onShowEndPicker: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = AppElevation.Card),
    ) {
        FiltersPanelHeader(
            expanded = expanded,
            state = state,
            onToggle = onToggle,
        )
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            label = "filters_form",
        ) {
            Column {
                HorizontalDivider()
                ArchiveForm(
                    state = state,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.Smd),
                    onTypeChange = onTypeChange,
                    onRecordsChange = onRecordsChange,
                    onLoadClick = onLoadClick,
                    onShowStartPicker = onShowStartPicker,
                    onShowEndPicker = onShowEndPicker,
                )
            }
        }
    }
}

/**
 * Кликабельная шапка панели «Фильтры и сортировка».
 *
 * Для компактной карточки используется стрелка вниз, которая поворачивается
 * при раскрытии. Для боковой панели используется горизонтальная стрелка:
 * в раскрытом состоянии — вправо, чтобы скрыть панель.
 *
 * @param expanded Раскрыта ли панель фильтров.
 * @param state Текущее состояние экрана для сводки фильтров.
 * @param onToggle Колбэк нажатия на шапку.
 * @param modifier Модификатор контейнера шапки.
 * @param isSidePanel Флаг боковой панели фильтров.
 */
@Composable
internal fun FiltersPanelHeader(
    expanded: Boolean,
    state: ArchiveScreenState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    isSidePanel: Boolean = false,
) {
    val rotation by animateFloatAsState(
        targetValue = if (!isSidePanel && expanded) 180f else 0f,
        label = "filters_arrow_rotation",
    )

    /**
     * Для боковой панели используем горизонтальную стрелку:
     * - если панель раскрыта — стрелка вправо, чтобы скрыть фильтры;
     * - если панель свёрнута — стрелка влево, чтобы раскрыть фильтры.
     *
     * Для обычной карточки оставляем стрелку вниз.
     */
    val arrowIcon = when {
        isSidePanel && expanded -> Icons.AutoMirrored.Filled.KeyboardArrowRight
        else -> Icons.Filled.KeyboardArrowDown
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = if (expanded) "Скрыть фильтры" else "Показать фильтры",
                onClick = onToggle,
            )
            .padding(horizontal = Spacing.Smd, vertical = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.FilterList,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(IconSize.Inline),
        )

        Spacer(modifier = Modifier.width(Spacing.Sm))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Фильтры и сортировка",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (!expanded) {
                Text(
                    text = filtersSummary(state),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.width(Spacing.Sm))

        Icon(
            imageVector = arrowIcon,
            contentDescription = if (expanded) "Скрыть фильтры" else "Показать фильтры",
            modifier = Modifier
                .size(IconSize.Md)
                .rotate(rotation),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Собирает короткую сводку активных фильтров для свёрнутой шапки.
 *
 * @param state Текущее состояние экрана.
 * @return Строка вида «Тип архива · период · N зап.»; незаполненные даты
 *   показываются многоточием, полностью пустой период — «период не задан».
 */
private fun filtersSummary(state: ArchiveScreenState): String {
    val period = if (state.startDate.isBlank() && state.endDate.isBlank()) {
        "период не задан"
    } else {
        "${state.startDate.ifBlank { "…" }} — ${state.endDate.ifBlank { "…" }}"
    }
    return "${state.selectedType.title} · $period · ${state.records} зап."
}