package com.example.myapplication.presentation.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.Load
import com.example.domain.model.LoadStatus
import com.example.domain.model.Terminal
import com.example.myapplication.presentation.ui.load.loadStatusLegendItem
import com.example.myapplication.presentation.ui.load.loadStatusLegendSections
import com.example.myapplication.presentation.util.AppAlpha
import com.example.myapplication.presentation.util.AppElevation
import com.example.myapplication.presentation.util.AppShape
import com.example.myapplication.presentation.util.ComponentSize
import com.example.myapplication.presentation.util.IconSize
import com.example.myapplication.presentation.util.Spacing
import com.example.myapplication.presentation.util.WindowSize
import com.example.myapplication.presentation.util.rememberWindowSize
import com.example.myapplication.presentation.viewmodel.QueueEvent
import com.example.myapplication.presentation.viewmodel.QueueUiState
import com.example.myapplication.presentation.viewmodel.QueueViewModel
import kotlinx.coroutines.launch

/**
 * Экран очереди заявок на отгрузку, сгруппированных по терминалам.
 *
 * Поведение по Material 3 сохранено: вместо блокирующего скрима — линейный
 * индикатор у верхней кромки списка; контент остаётся видимым и прокручиваемым;
 * отключаются только конфликтующие действия; обновление — pull-to-refresh;
 * результаты операций — Snackbar с окраской по типу сообщения; удаление —
 * через модальный диалог подтверждения.
 *
 * @param viewModel [QueueViewModel] для управления состоянием экрана.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueScreen(viewModel: QueueViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
    val state = uiState
    val snackbarHostState = remember { SnackbarHostState() }

    // Цели диалогов; null — диалог закрыт.
    var loadToEdit by remember { mutableStateOf<Load?>(null) }
    var loadToDelete by remember { mutableStateOf<Load?>(null) }
    var moveTarget by remember { mutableStateOf<MoveTarget?>(null) }

    var showStatusLegend by rememberSaveable { mutableStateOf(false) }

    // Кэш последних успешно загруженных данных: контент не исчезает под спиннером.
    var cachedLoads by remember { mutableStateOf<Map<Terminal, List<Load>>?>(null) }

    LaunchedEffect(state) {
        if (state is QueueUiState.Success) {
            cachedLoads = state.loadsByTerminal
        }
    }

    LaunchedEffect(Unit) { viewModel.loadQueue() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is QueueEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(
                        QueueSnackbarVisuals(message = event.text, isError = event.isError),
                    )
                }
            }
        }
    }

    val isRefreshing = state is QueueUiState.Loading && cachedLoads != null
    val actionsEnabled = !isProcessing && state !is QueueUiState.Loading

    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                val isError = (data.visuals as? QueueSnackbarVisuals)?.isError == true
                Snackbar(
                    snackbarData = data,
                    containerColor =
                        if (isError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.inverseSurface
                        },
                    contentColor =
                        if (isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.inverseOnSurface
                        },
                    dismissActionContentColor =
                        if (isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.inverseOnSurface
                        },
                )
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            // Кнопки управления представлением списка.
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
                horizontalArrangement = Arrangement.End,
            ) {
                StatusLegendButton(onClick = { showStatusLegend = true })
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { if (!isProcessing) viewModel.loadQueue() },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
            ) {
                val displayLoads =
                    when (state) {
                        is QueueUiState.Success -> state.loadsByTerminal
                        is QueueUiState.Loading -> cachedLoads
                        is QueueUiState.Error -> null
                    }

                when {
                    state is QueueUiState.Error -> {
                        QueueErrorState(
                            message = state.message,
                            onRetry = viewModel::loadQueue,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    displayLoads == null -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    displayLoads.isEmpty() -> {
                        QueueEmptyState(
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    else -> {
                        TerminalGroupedList(
                            loadsByTerminal = displayLoads,
                            actionsEnabled = actionsEnabled,
                            onEdit = { load -> loadToEdit = load },
                            onMove = { load, maxPosition -> moveTarget = MoveTarget(load, maxPosition) },
                            onDelete = { load -> loadToDelete = load },
                        )
                    }
                }

                QueueProcessingIndicator(visible = isProcessing)
            }
        }
    }

    loadToEdit?.let { load ->
        EditLoadDialog(
            load = load,
            onConfirm = { quantity ->
                loadToEdit = null
                viewModel.updateLoad(load, quantity)
            },
            onDismiss = { loadToEdit = null },
        )
    }

    loadToDelete?.let { load ->
        ConfirmDeleteLoadDialog(
            loadId = load.id,
            onConfirm = {
                loadToDelete = null
                viewModel.deleteLoad(load)
            },
            onDismiss = { loadToDelete = null },
        )
    }

    moveTarget?.let { target ->
        MoveLoadDialog(
            load = target.load,
            maxPosition = target.maxPosition,
            onConfirm = { number ->
                moveTarget = null
                viewModel.moveLoad(target.load, number)
            },
            onDismiss = { moveTarget = null },
        )
    }

    if (showStatusLegend) {
        StatusLegendDialog(
            title = "Обозначения статусов заявок",
            sections = loadStatusLegendSections(),
            onDismiss = { showStatusLegend = false },
        )
    }
}

/**
 * Цель диалога перемещения заявки.
 *
 * @property load Перемещаемая заявка.
 * @property maxPosition Размер очереди терминала — верхняя граница новой позиции.
 */
private data class MoveTarget(
    val load: Load,
    val maxPosition: Int,
)

/**
 * Визуальные параметры Snackbar для сообщений очереди.
 *
 * Признак ошибки хранится в самом сообщении, а не в изменяемом состоянии экрана:
 * окраска гарантированно соответствует конкретному сообщению.
 *
 * @property message Текст сообщения.
 * @property isError true — сообщение об ошибке: errorContainer, большая длительность.
 * @property actionLabel Подпись действия (не используется).
 * @property duration Длительность показа: ошибки дольше, чтобы их успели прочитать.
 * @property withDismissAction Кнопка закрытия показывается для ошибок.
 */
private data class QueueSnackbarVisuals(
    override val message: String,
    val isError: Boolean,
    override val actionLabel: String? = null,
    override val duration: SnackbarDuration =
        if (isError) SnackbarDuration.Long else SnackbarDuration.Short,
    override val withDismissAction: Boolean = isError,
) : SnackbarVisuals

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
private fun TerminalGroupedList(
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
 * @param loads Заявки терминала.
 * @return Статус, задающий цвет и подпись сводного chip.
 */
private fun terminalAccentStatus(loads: List<Load>): LoadStatus =
    when {
        loads.any { it.status == LoadStatus.LOADING } -> LoadStatus.LOADING
        loads.any { it.status == LoadStatus.IN_QUEUE } -> LoadStatus.IN_QUEUE
        loads.isEmpty() -> LoadStatus.UNKNOWN
        else -> loads.first().status
    }

/**
 * Карточка терминала с цветной полосой-акцентом и раскрывающимся списком заявок.
 *
 * Шапка карточки разделена на:
 * зона A — имя и число заявок,
 * зона B — chip сводного состояния, справа — шеврон раскрытия. Заголовок
 * кликабелен всегда: раскрытие — просмотр, а не мутация.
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
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
        elevation = CardDefaults.cardElevation(defaultElevation = AppElevation.Card),
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable(
                                onClickLabel = if (isExpanded) "Свернуть" else "Развернуть",
                                onClick = onExpandClick,
                            ).padding(Spacing.Md),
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
                        modifier =
                            Modifier
                                .size(IconSize.Md)
                                .rotate(rotation),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (isExpanded) {
                    HorizontalDivider()
                    Column(
                        modifier =
                            Modifier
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

/**
 * Строка заявки: полоса-акцент по статусу, идентификация, количество,
 * chip состояния и плашка действий.
 *
 * Действия вызываются видимой кнопкой «⋮» или тапом по строке; long-press
 * с виброоткликом сохранён как дополнительный ярлык. Во время операции строка
 * переводится в disabled-состояние штатно (через enabled), что корректно
 * озвучивается сервисами accessibility.
 *
 * @param load Модель заявки.
 * @param canMove Доступно ли перемещение (в очереди терминала больше одной заявки).
 * @param actionsEnabled Разрешены ли действия с заявкой.
 * @param showStatusLabel Показывать ли текстовую подпись chip; на телефоне false.
 * @param onEdit Колбэк открытия диалога изменения заявки.
 * @param onMove Колбэк открытия диалога перемещения.
 * @param onDelete Колбэк открытия диалога подтверждения удаления.
 */
@Composable
private fun LoadRow(
    load: Load,
    canMove: Boolean,
    actionsEnabled: Boolean,
    showStatusLabel: Boolean,
    onEdit: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
) {
    var showMenu by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val item = loadStatusLegendItem(status = load.status)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .combinedClickable(
                    enabled = actionsEnabled,
                    onClick = { showMenu = true },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showMenu = true
                    },
                ),
    ) {
        Box(
            modifier =
                Modifier
                    .width(ComponentSize.AccentStripeWidth)
                    .fillMaxHeight()
                    .background(item.tint),
        )

        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = Spacing.Sm, vertical = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Позиция в очереди — компактный бейдж.
            Surface(
                shape = AppShape.Small,
                color = MaterialTheme.colorScheme.primary.copy(alpha = AppAlpha.TonalContainer),
                contentColor = MaterialTheme.colorScheme.primary,
            ) {
                Text(
                    text = load.queueNum?.toString() ?: "—",
                    modifier = Modifier.padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.width(Spacing.Sm))

            // Зона A — идентификация заявки.
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = load.product?.name ?: "Без наименования",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(Spacing.Xs))
                Text(
                    text = "Заявка №${load.id} · ${load.quality} ${load.terminal?.measure ?: ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(Spacing.Sm))

            // Зона B — состояние заявки.
            QueueStatusChip(status = load.status, showLabel = showStatusLabel)

            Spacer(modifier = Modifier.width(Spacing.Sm))

            // Зона C — действия на обособленной плашке.

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    enabled = actionsEnabled,
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Действия с заявкой №${load.id}",
                        modifier = Modifier.size(IconSize.Md),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Изменить") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        enabled = actionsEnabled,
                        onClick = {
                            showMenu = false
                            onEdit()
                        },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Переместить в очереди") },
                        leadingIcon = { Icon(Icons.Default.SwapVert, contentDescription = null) },
                        enabled = actionsEnabled && canMove,
                        onClick = {
                            showMenu = false
                            onMove()
                        },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Удалить", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        enabled = actionsEnabled,
                        onClick = {
                            showMenu = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

/**
 * Chip статуса заявки: иконка на тонированной подложке, опционально с подписью.
 *
 * Иконка, цвет и текст берутся из [loadStatusLegendItem] — того же источника,
 * что использует полоса-акцент и карточка-легенда. Когда подпись скрыта,
 * её текст переезжает в contentDescription иконки.
 *
 * @param status Статус заявки.
 * @param showLabel Показывать ли текстовую подпись рядом с иконкой.
 * @param modifier Модификатор контейнера chip.
 */
@Composable
private fun QueueStatusChip(
    status: LoadStatus,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
) {
    val item = loadStatusLegendItem(status = status)

    Surface(
        modifier = modifier,
        shape = AppShape.Medium,
        color = item.tint.copy(alpha = AppAlpha.TonalContainer),
        contentColor = item.tint,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xsm),
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = if (showLabel) null else item.title,
                modifier = Modifier.size(IconSize.Inline),
            )
            if (showLabel) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Диалог изменения количества продукции в заявке.
 *
 * Поле хранит сырой текст: его можно очистить и ввести дробное значение
 * с любым разделителем; подтверждение блокируется при невалидном значении
 * и доступно с клавиатуры (ImeAction.Done).
 *
 * @param load Изменяемая заявка.
 * @param onConfirm Колбэк с новым количеством.
 * @param onDismiss Колбэк закрытия диалога без изменений.
 */
@Composable
private fun EditLoadDialog(
    load: Load,
    onConfirm: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    var quantityText by rememberSaveable { mutableStateOf(load.quality.toString()) }
    val quantity = quantityText.replace(',', '.').toFloatOrNull()
    val isValid = quantity != null && quantity > 0f
    val isError = quantityText.isNotBlank() && !isValid
    val measure = load.terminal?.measure

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        title = { Text("Заявка №${load.id}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Smd)) {
                Text(
                    text = load.product?.name ?: "Без наименования",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Терминал: ${load.terminal?.name ?: "—"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { input ->
                        if (input.count { it == '.' || it == ',' } <= 1 &&
                            input.all { it.isDigit() || it == '.' || it == ',' }
                        ) {
                            quantityText = input
                        }
                    },
                    label = { Text(if (measure != null) "Количество, $measure" else "Количество") },
                    isError = isError,
                    supportingText = { if (isError) Text("Введите число больше нуля") },
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done,
                        ),
                    keyboardActions =
                        KeyboardActions(
                            onDone = { if (isValid) quantity?.let(onConfirm) },
                        ),
                    singleLine = true,
                    shape = AppShape.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { quantity?.let(onConfirm) },
                enabled = isValid,
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

/**
 * Диалог перемещения заявки в очереди её терминала.
 *
 * Валидирует позицию на клиенте: целое число от 1 до размера очереди.
 * Кнопка подтверждения недоступна при невалидном значении.
 *
 * @param load Перемещаемая заявка.
 * @param maxPosition Размер очереди терминала — верхняя граница позиции.
 * @param onConfirm Колбэк с выбранной новой позицией.
 * @param onDismiss Колбэк закрытия диалога без изменений.
 */
@Composable
private fun MoveLoadDialog(
    load: Load,
    maxPosition: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var numberText by rememberSaveable { mutableStateOf(load.queueNum?.toString() ?: "1") }
    val number = numberText.toIntOrNull()
    val isValid = number != null && number in 1..maxPosition
    val isError = numberText.isNotBlank() && !isValid

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        title = { Text("Переместить заявку №${load.id}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Smd)) {
                Text(
                    text = "Текущая позиция: ${load.queueNum ?: "—"}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = numberText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() }) numberText = input
                    },
                    label = { Text("Новая позиция (1–$maxPosition)") },
                    isError = isError,
                    supportingText = { if (isError) Text("Введите число от 1 до $maxPosition") },
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                    keyboardActions =
                        KeyboardActions(
                            onDone = { if (isValid) number?.let(onConfirm) },
                        ),
                    singleLine = true,
                    shape = AppShape.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { number?.let(onConfirm) },
                enabled = isValid,
            ) { Text("Переместить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

/**
 * Диалог подтверждения удаления заявки.
 *
 * @param loadId Идентификатор заявки для отображения в тексте.
 * @param onConfirm Колбэк подтверждения удаления.
 * @param onDismiss Колбэк отказа от удаления.
 */
@Composable
private fun ConfirmDeleteLoadDialog(
    loadId: Long,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Delete, contentDescription = null) },
        title = { Text("Удалить заявку №$loadId?") },
        text = { Text("Заявка будет удалена из очереди. Это действие нельзя отменить.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Удалить", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

/**
 * Пустое состояние очереди: иконка, заголовок и пояснение с подсказкой о жесте обновления.
 *
 * @param modifier Модификатор контейнера.
 */
@Composable
private fun QueueEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(Spacing.Lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Icon(
            imageVector = Icons.Default.PendingActions,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(IconSize.Xl),
        )
        Text(
            text = "Очередь заявок пуста",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = "Новые заявки на отгрузку появятся здесь. Потяните вниз, чтобы обновить.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Состояние ошибки загрузки с кнопкой повтора.
 *
 * @param message Человекочитаемый текст ошибки.
 * @param onRetry Колбэк повторной загрузки.
 * @param modifier Модификатор контейнера.
 */
@Composable
private fun QueueErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(Spacing.Lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(IconSize.Xl),
        )
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onRetry) { Text("Повторить") }
    }
}

/**
 * Линейный индикатор выполняющейся операции у верхней кромки контейнера.
 *
 * Вынесен в функцию с приёмником [androidx.compose.foundation.layout.BoxScope]
 * намеренно: внутри вложенных лямбд Column + PullToRefreshBox компилятор разрешает
 * вызов AnimatedVisibility в расширение ColumnScope. В теле этой функции в области
 * видимости только BoxScope, поэтому выбирается базовая перегрузка,
 * а Modifier.align(TopCenter) позиционирует индикатор поверх списка без скрима.
 *
 * @param visible true — операция выполняется, индикатор показывается.
 */
@Composable
private fun BoxScope.QueueProcessingIndicator(visible: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter),
    ) {
        LinearProgressIndicator(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Выполняется операция с заявкой" },
        )
    }
}

/**
 * Визуальное обозначение статуса заявки для карточки заявки (LoadCardDialog).
 *
 * Иконка, цвет и подпись берутся из [loadStatusLegendItem] — единого источника
 * для иконок списка и карточки-легенды. contentDescription — человекочитаемая
 * подпись статуса, чтобы TalkBack озвучивал «В очереди», а не «IN_QUEUE».
 *
 * @param status Статус заявки ([LoadStatus]).
 */
@Composable
fun StatusIcon(status: LoadStatus) {
    val item = loadStatusLegendItem(status = status)

    Icon(
        imageVector = item.icon,
        contentDescription = item.title,
        tint = item.tint,
        modifier = Modifier.size(IconSize.Md),
    )
}
