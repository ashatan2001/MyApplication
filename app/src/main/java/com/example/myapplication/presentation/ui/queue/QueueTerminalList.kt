package com.example.myapplication.presentation.ui.queue

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.domain.model.Load
import com.example.domain.model.LoadStatus
import com.example.domain.model.Terminal
import com.example.myapplication.presentation.util.*
import kotlinx.coroutines.launch

/**
 * Список терминалов с раскрывающимися вложенными списками заявок.
 *
 * Прокрутка и раскрытие карточек доступны всегда (просмотр безопасен),
 * состояние раскрытых терминалов переживает смену конфигурации.
 *
 * @param loadsByTerminal Сгруппированные по терминалу заявки.
 * @param actionsEnabled Разрешены ли действия с заявками.
 * @param onEdit Колбэк открытия диалога изменения заявки.
 * @param onMove Колбэк открытия диалога перемещения (заявка, размер очереди).
 * @param onDelete Колбэк открытия диалога подтверждения удаления.
 */
@Composable
internal fun TerminalGroupedList(
    loadsByTerminal: Map<Terminal, List<Load>>,
    actionsEnabled: Boolean,
    onEdit: (Load) -> Unit,
    onMove: (Load, Int) -> Unit,
    onDelete: (Load) -> Unit,
) {
    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var expandedTerminalIds by rememberSaveable { mutableStateOf(setOf<String>()) }
    val terminalList = remember(loadsByTerminal) { loadsByTerminal.entries.toList() }

    LazyColumn(
        state = lazyListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = Spacing.Sm),
    ) {
        itemsIndexed(terminalList, key = { _, entry -> "terminal_${entry.key.id}" }) { index, entry ->
            val (terminal, loads) = entry
            val isExpanded = terminal.id in expandedTerminalIds

            TerminalCard(
                terminal = terminal,
                loads = loads,
                isExpanded = isExpanded,
                onExpandClick = {
                    val willExpand = !isExpanded
                    expandedTerminalIds =
                        if (willExpand) {
                            expandedTerminalIds + terminal.id
                        } else {
                            expandedTerminalIds - terminal.id
                        }
                    if (willExpand) {
                        coroutineScope.launch { lazyListState.animateScrollToItem(index) }
                    }
                },
                actionsEnabled = actionsEnabled,
                onEdit = onEdit,
                onMove = onMove,
                onDelete = onDelete,
            )
        }
    }
}

/**
 * Определяет сводный статус терминала для полосы-акцента и chip.
 *
 * Приоритет: идёт загрузка → есть заявки в очереди → статус первой заявки.
 * Пустая очередь трактуется как [LoadStatus.UNKNOWN].
 *
 * Внимание: в текущей разметке [TerminalCard] не используется (chip терминала
 * был убран). Оставлена как готовая логика для сводного chip; если он не
 * планируется — функцию можно удалить.
 *
 * @param loads Заявки терминала.
 * @return Статус, задающий цвет и подпись сводного chip.
 */
internal fun terminalAccentStatus(loads: List<Load>): LoadStatus =
    when {
        loads.any { it.status == LoadStatus.LOADING } -> LoadStatus.LOADING
        loads.any { it.status == LoadStatus.IN_QUEUE } -> LoadStatus.IN_QUEUE
        loads.isEmpty() -> LoadStatus.UNKNOWN
        else -> loads.first().status
    }

/**
 * Карточка терминала с раскрывающимся списком заявок.
 *
 * Шапка карточки: имя и число заявок, справа — шеврон раскрытия.
 * Заголовок кликабелен всегда: раскрытие — просмотр, а не мутация.
 *
 * @param terminal Модель терминала.
 * @param loads Список заявок терминала.
 * @param isExpanded Признак раскрытого состояния карточки.
 * @param onExpandClick Колбэк нажатия на заголовок.
 * @param actionsEnabled Разрешены ли действия с заявками.
 * @param onEdit Колбэк открытия диалога изменения заявки.
 * @param onMove Колбэк открытия диалога перемещения.
 * @param onDelete Колбэк открытия диалога подтверждения удаления.
 */
@Composable
private fun TerminalCard(
    terminal: Terminal,
    loads: List<Load>,
    isExpanded: Boolean,
    onExpandClick: () -> Unit,
    actionsEnabled: Boolean,
    onEdit: (Load) -> Unit,
    onMove: (Load, Int) -> Unit,
    onDelete: (Load) -> Unit,
) {
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "arrow_rotation",
    )
    val showLabels = rememberWindowSize() != WindowSize.COMPACT

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
        elevation = CardDefaults.cardElevation(defaultElevation = AppElevation.Card),
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            onClickLabel = if (isExpanded) "Свернуть" else "Развернуть",
                            onClick = onExpandClick,
                        )
                        .padding(Spacing.Md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = terminal.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(Spacing.Xs))
                        Text(
                            text = "Заявок в очереди: ${loads.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(Spacing.Sm))
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                        modifier = Modifier
                            .size(IconSize.Md)
                            .rotate(rotation),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isExpanded) {
                    HorizontalDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Spacing.Md),
                        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    ) {
                        Text(
                            text = "Список заявок",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        loads.forEach { load ->
                            LoadRow(
                                load = load,
                                canMove = loads.size > 1,
                                actionsEnabled = actionsEnabled,
                                showStatusLabel = showLabels,
                                onEdit = { onEdit(load) },
                                onMove = { onMove(load, loads.size) },
                                onDelete = { onDelete(load) },
                            )
                        }
                    }
                }
            }
        }
    }
}