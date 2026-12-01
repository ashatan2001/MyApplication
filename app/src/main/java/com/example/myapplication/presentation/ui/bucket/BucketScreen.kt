package com.example.myapplication.presentation.ui.bucket

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myapplication.presentation.icon.AppIcons
import com.example.myapplication.presentation.icon.SignalDisconnected
import com.example.myapplication.presentation.ui.StatusLegendButton
import com.example.myapplication.presentation.ui.StatusLegendDialog
import com.example.myapplication.presentation.ui.load.LoadCardDialog
import com.example.myapplication.presentation.util.IconSize
import com.example.myapplication.presentation.util.Spacing
import com.example.myapplication.presentation.viewmodel.BucketEvent
import com.example.myapplication.presentation.viewmodel.BucketUiState
import com.example.myapplication.presentation.viewmodel.BucketViewModel
import com.example.myapplication.presentation.viewmodel.LoadCardUiState

/**
 * Экран мониторинга бетоновозных телег.
 *
 * Отображает список телег с возможностью раскрытия детальной информации по каждой.
 * В шапке экрана размещены кнопки «Фильтры» и «Обозначения статусов»:
 * фильтры применяются локально к уже загруженному списку, поэтому не влияют
 * на сетевой опрос и сохраняют позицию скролла и раскрытые карточки.
 *
 * Результаты команд начала/завершения разгрузки показываются в Snackbar
 * (одноразовые события [BucketEvent]); пока команда выполняется, иконки
 * управления у соответствующей телеги заблокированы.
 *
 * @param viewModel ViewModel для управления состоянием экрана.
 */
@Composable
fun BucketScreen(
    viewModel: BucketViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val loadCardState by viewModel.loadCardState.collectAsStateWithLifecycle()
    val actionsInProgress by viewModel.actionsInProgress.collectAsStateWithLifecycle()

    // Видимость карточек-диалогов и состояние фильтров переживают смену конфигурации.
    var showStatusLegend by rememberSaveable { mutableStateOf(false) }
    var showFilterDialog by rememberSaveable { mutableStateOf(false) }
    var filterState by rememberSaveable(stateSaver = BucketFilterStateSaver) {
        mutableStateOf(BucketFilterState.Default)
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LifecycleStartEffect(Unit) {
        viewModel.startMonitoring()
        onStopOrDispose { viewModel.stopMonitoring() }
    }

    // Одноразовые события: Snackbar с результатом команды разгрузки.
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is BucketEvent.ShowMessage -> snackbarHostState.showSnackbar(
                    message = event.message,
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        // Insets уже обработаны оболочкой MainShell — не дублируем отступы.
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            // Кнопки управления представлением списка.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
                horizontalArrangement = Arrangement.End
            ) {
                BucketFilterButton(
                    onClick = { showFilterDialog = true },
                    isActive = !filterState.isDefault
                )
                StatusLegendButton(onClick = { showStatusLegend = true })
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (val state = uiState) {
                    is BucketUiState.Loading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    is BucketUiState.Success -> {
                        // Фильтрация мемоизирована: пересчёт только при новом списке или фильтрах.
                        val filteredBuckets = remember(state.bucketList, filterState) {
                            filterState.apply(state.bucketList)
                        }
                        if (filteredBuckets.isEmpty()) {
                            Text(
                                text = if (state.bucketList.isEmpty()) {
                                    "Бетоновозные телеги не найдены"
                                } else {
                                    "Телеги не найдены по заданным фильтрам"
                                },
                                modifier = Modifier.align(Alignment.Center).padding(Spacing.Md),
                                textAlign = TextAlign.Center
                            )
                        } else {
                            BucketList(
                                buckets = filteredBuckets,
                                actionsInProgress = actionsInProgress,
                                onLoadClick = viewModel::openLoadCard,
                                onOpenBucketClick = viewModel::openBucket,
                                onCloseBucketClick = viewModel::closeBucket
                            )
                        }
                    }
                    is BucketUiState.Error -> {
                        BucketErrorContent(
                            message = state.message,
                            isNetworkError = state.isNetworkError,
                            onRetry = viewModel::loadBucketList
                        )
                    }
                }
            }
        }
    }

    if (loadCardState !is LoadCardUiState.Hidden) {
        LoadCardDialog(
            state = loadCardState,
            onRetry = viewModel::openLoadCard,
            onDismiss = viewModel::closeLoadCard
        )
    }

    if (showStatusLegend) {
        StatusLegendDialog(
            title = "Обозначения статусов телег",
            sections = bucketStatusLegendSections(),
            onDismiss = { showStatusLegend = false }
        )
    }

    if (showFilterDialog) {
        BucketFilterDialog(
            state = filterState,
            onStateChange = { filterState = it },
            onReset = { filterState = BucketFilterState.Default },
            onDismiss = { showFilterDialog = false }
        )
    }
}

/**
 * Контент ошибки первичной загрузки: иконка, сообщение и кнопка «Повторить».
 *
 * При ошибке сети показывается иконка «нет соединения» — тот же образ,
 * что и в легенде статусов телег, чтобы пользователь узнавал его мгновенно.
 *
 * @param message Человекочитаемое сообщение об ошибке.
 * @param isNetworkError true, если ошибка вызвана отсутствием сети.
 * @param onRetry Колбэк повторной загрузки.
 */
@Composable
private fun BucketErrorContent(
    message: String,
    isNetworkError: Boolean,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(Spacing.Lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Md, Alignment.CenterVertically)
    ) {
        Icon(
            imageVector = if (isNetworkError) AppIcons.Outlined.SignalDisconnected else Icons.Default.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(IconSize.Xl)
        )
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        Button(onClick = onRetry) { Text("Повторить") }
    }
}