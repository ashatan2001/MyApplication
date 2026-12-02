package com.example.myapplication.presentation.ui.queue

import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.Load
import com.example.domain.model.Terminal
import com.example.myapplication.presentation.ui.StatusLegendButton
import com.example.myapplication.presentation.ui.StatusLegendDialog
import com.example.myapplication.presentation.ui.load.loadStatusLegendSections
import com.example.myapplication.presentation.util.Spacing
import com.example.myapplication.presentation.viewmodel.QueueEvent
import com.example.myapplication.presentation.viewmodel.QueueUiState
import com.example.myapplication.presentation.viewmodel.QueueViewModel

/**
 * Экран очереди заявок на отгрузку, сгруппированных по терминалам.
 *
 * Поведение по Material 3: вместо блокирующего скрима — линейный индикатор
 * у верхней кромки списка; контент остаётся видимым и прокручиваемым;
 * отключаются только конфликтующие действия; обновление — pull-to-refresh;
 * результаты операций — Snackbar с окраской по типу сообщения; удаление —
 * через модальный диалог подтверждения.
 *
 * Файл содержит только оркестрацию: сбор состояния, показ Snackbar и диалогов.
 * Список — в [TerminalGroupedList], строка заявки — в [LoadRow],
 * диалоги — в QueueDialogs.kt, пустое/ошибочное состояния — в QueueStateViews.kt.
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
        snackbarHost = { QueueSnackbarHost(hostState = snackbarHostState) },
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
