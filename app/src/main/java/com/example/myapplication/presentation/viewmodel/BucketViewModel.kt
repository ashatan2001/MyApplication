package com.example.myapplication.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.event.AuthEventBus
import com.example.domain.exception.AppException
import com.example.domain.exception.NetworkConnectionException
import com.example.domain.exception.SessionExpiredDomainException
import com.example.domain.model.Bucket
import com.example.domain.model.Load
import com.example.domain.usecase.CloseBucketUseCase
import com.example.domain.usecase.GetBucketListUseCase
import com.example.domain.usecase.GetLoadByIdUseCase
import com.example.domain.usecase.OpenBucketUseCase
import com.example.domain.util.CustomResult
import com.example.domain.util.SmartPoller
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * Состояние UI для экрана с очередью заявок на отгрузку.
 *
 * Используется [StateFlow] для реактивного обновления UI:
 * - [Loading] — отображается спиннер во время загрузки
 * - [Success] — отображается очередь заявок на отгрузку
 * - [Error] — отображается сообщение об ошибке с возможностью retry
 *
 * @property isNetworkError Флаг для показа специфичного UI при ошибках сети
 */
sealed class BucketUiState {
    data object Loading : BucketUiState()
    data class Success(val bucketList: List<Bucket>) : BucketUiState()
    data class Error(val message: String, val isNetworkError: Boolean = false) : BucketUiState()
}

/**
 * Состояние карточки заявки, открываемой по клику на номер заявки на экране телег.
 * - [Hidden] — диалог не отображается
 * - [Loading] — отображается спиннер во время загрузки
 * - [Success] — отображается диалог заявки на отгрузку
 * - [Error] — отображается сообщение об ошибке с возможностью retry
 *
 * Хранится во ViewModel, поэтому открытая карточка и её данные
 * переживают смену конфигурации (поворот экрана).
 */
sealed class LoadCardUiState {
    data object Hidden : LoadCardUiState()
    data class Loading(val loadId: Long) : LoadCardUiState()
    data class Success(val load: Load) : LoadCardUiState()
    data class Error(val loadId: Long, val message: String) : LoadCardUiState()
}

/**
 * Одноразовые события экрана бетоновозных телег.
 *
 * Доставляются через [kotlinx.coroutines.channels.Channel], чтобы результат
 * команды (Snackbar) показывался ровно один раз и не воспроизводился
 * при рекомпозиции или переподписке (в отличие от StateFlow).
 * Паттерн повторяет [DstPointListEvent].
 */
sealed interface BucketEvent {

    /**
     * Показывает Snackbar с результатом команды управления разгрузкой.
     *
     * @property message Текст сообщения для пользователя.
     * @property isError true — команда не отправлена (ошибка сети/сервера),
     *   false — команда успешно отправлена.
     */
    data class ShowMessage(val message: String, val isError: Boolean = false) : BucketEvent
}

/**
 * ViewModel экрана со списком бетоновозных телег.
 *
 * Механику периодического опроса (интервалы, backoff, фатальные ошибки, дедупликация)
 * инкапсулирует [SmartPoller]; на ViewModel остаётся только маппинг результатов
 * в [BucketUiState] и реакция на события аутентификации.
 *
 * Дополнительно управляет:
 * - карточкой заявки ([LoadCardUiState]), открываемой по клику на номер заявки;
 * - командами начала/завершения разгрузки ([openBucket], [closeBucket]):
 *   результат доставляется одноразовым событием [BucketEvent.ShowMessage] (Snackbar),
 *   повторные нажатия по той же телеге блокируются до завершения команды
 *   ([actionsInProgress]).
 *
 * @param getBucketListUseCase Use-case получения списка телег.
 * @param getLoadByIdUseCase Use-case получения заявки по коду для карточки.
 * @param openBucketUseCase Use-case команды начала разгрузки.
 * @param closeBucketUseCase Use-case команды завершения разгрузки.
 * @param authEventBus Шина событий для отслеживания выхода из системы.
 */
@HiltViewModel
class BucketViewModel @Inject constructor(
    private val getBucketListUseCase: GetBucketListUseCase,
    private val getLoadByIdUseCase: GetLoadByIdUseCase,
    private val openBucketUseCase: OpenBucketUseCase,
    private val closeBucketUseCase: CloseBucketUseCase,
    private val authEventBus: AuthEventBus
) : ViewModel() {

    private val _uiState = MutableStateFlow<BucketUiState>(BucketUiState.Loading)
    val uiState: StateFlow<BucketUiState> = _uiState.asStateFlow()

    private val _loadCardState = MutableStateFlow<LoadCardUiState>(LoadCardUiState.Hidden)
    val loadCardState: StateFlow<LoadCardUiState> = _loadCardState.asStateFlow()

    private val _actionsInProgress = MutableStateFlow<Set<Int>>(emptySet())

    /**
     * Коды телег, для которых сейчас выполняется команда разгрузки.
     *
     * UI блокирует иконки управления у этих телег, чтобы двойной тап
     * не отправил команду повторно.
     */
    val actionsInProgress: StateFlow<Set<Int>> = _actionsInProgress.asStateFlow()

    private val _events = Channel<BucketEvent>(Channel.BUFFERED)

    /** Поток одноразовых событий для UI (Snackbar с результатом команды). */
    val events: Flow<BucketEvent> = _events.receiveAsFlow()

    /** Джоб загрузки карточки: отменяется при закрытии и повторном открытии. */
    private var loadCardJob: Job? = null

    /** Поллер телег: 5с в норме, до 30с при затяжных ошибках сети. */
    private val bucketPoller = SmartPoller(
        fetch = { getBucketListUseCase() }
    )

    init {
        viewModelScope.launch {
            authEventBus.logoutEvents.collect {
                bucketPoller.stop()
                closeLoadCard()
                _actionsInProgress.value = emptySet()
                _uiState.value = BucketUiState.Loading
            }
        }
    }

    /**
     * Запускает мониторинг телег. Идемпотентен.
     * Вызывается экраном при переходе в STARTED (LifecycleStartEffect).
     */
    fun startMonitoring() {
        bucketPoller.start(viewModelScope, ::handleResult)
    }

    /**
     * Останавливает мониторинг: уход с экрана, сворачивание приложения.
     */
    fun stopMonitoring() {
        bucketPoller.stop()
    }

    /**
     * Первичная загрузка со спиннером: первый вход и кнопка «Повторить».
     */
    fun loadBucketList() {
        viewModelScope.launch {
            _uiState.value = BucketUiState.Loading
            handleResult(getBucketListUseCase())
        }
    }

    /**
     * Открывает карточку заявки по коду и запускает загрузку её данных.
     *
     * Вызывается по клику на номер заявки в раскрытой карточке телеги.
     * Повторный вызов (в том числе как retry из диалога) отменяет предыдущую
     * загрузку. Код `0L` означает «нет активной заявки» и игнорируется.
     *
     * @param loadId Код заявки на отгрузку.
     */
    fun openLoadCard(loadId: Long) {
        if (loadId == 0L) return
        loadCardJob?.cancel()
        loadCardJob = viewModelScope.launch {
            _loadCardState.value = LoadCardUiState.Loading(loadId)
            when (val result = getLoadByIdUseCase(loadId)) {
                is CustomResult.Success -> {
                    _loadCardState.value = LoadCardUiState.Success(result.data)
                }
                is CustomResult.Error -> {
                    if (result.exception is SessionExpiredDomainException) {
                        // TokenInterceptor уже увёл на логин — просто скрываем карточку
                        _loadCardState.value = LoadCardUiState.Hidden
                        return@launch
                    }
                    Timber.w(result.exception, "Ошибка загрузки заявки №$loadId")
                    _loadCardState.value = LoadCardUiState.Error(
                        loadId = loadId,
                        message = result.exception.toUserMessage()
                    )
                }
            }
        }
    }

    /**
     * Закрывает карточку заявки и отменяет незавершённую загрузку.
     */
    fun closeLoadCard() {
        loadCardJob?.cancel()
        loadCardJob = null
        _loadCardState.value = LoadCardUiState.Hidden
    }

    /**
     * Отправляет команду начала разгрузки бетоновозной телеги.
     *
     * Повторный вызов для той же телеги, пока команда выполняется, игнорируется.
     * Результат (успех или ошибка) доставляется событием [BucketEvent.ShowMessage],
     * после успеха список тихо обновляется.
     *
     * @param bucketId Код бетоновозной телеги.
     */
    fun openBucket(bucketId: Int) {
        sendBucketCommand(
            bucketId = bucketId,
            actionLabel = "начала разгрузки",
            command = openBucketUseCase::invoke
        )
    }

    /**
     * Отправляет команду завершения разгрузки бетоновозной телеги.
     *
     * Повторный вызов для той же телеги, пока команда выполняется, игнорируется.
     * Результат (успех или ошибка) доставляется событием [BucketEvent.ShowMessage],
     * после успеха список тихо обновляется.
     *
     * @param bucketId Код бетоновозной телеги.
     */
    fun closeBucket(bucketId: Int) {
        sendBucketCommand(
            bucketId = bucketId,
            actionLabel = "завершения разгрузки",
            command = closeBucketUseCase::invoke
        )
    }

    /**
     * Общий сценарий команды управления разгрузкой (начать/завершить).
     *
     * Защита от повторных нажатий: пока команда для телеги выполняется,
     * её код присутствует в [actionsInProgress], а новые вызовы игнорируются.
     * По завершении (включая отмену) код удаляется из набора.
     *
     * @param bucketId Код бетоновозной телеги.
     * @param actionLabel Человекочитаемое название команды для текста Snackbar.
     * @param command Suspend-вызов use-case команды.
     */
    private fun sendBucketCommand(
        bucketId: Int,
        actionLabel: String,
        command: suspend (Int) -> CustomResult<Unit>
    ) {
        if (bucketId in _actionsInProgress.value) return
        _actionsInProgress.value += bucketId
        viewModelScope.launch {
            try {
                when (val result = command(bucketId)) {
                    is CustomResult.Success -> {
                        Timber.d("Команда $actionLabel телеги $bucketId успешно отправлена")
                        _events.trySend(
                            BucketEvent.ShowMessage(
                                message = "«${resolveBucketName(bucketId)}»: команда $actionLabel отправлена"
                            )
                        )
                        // Тихое обновление списка: без сброса в Loading
                        handleResult(getBucketListUseCase())
                    }
                    is CustomResult.Error -> {
                        if (result.exception is SessionExpiredDomainException) {
                            // TokenInterceptor уже увёл на логин — сообщение не показываем
                            return@launch
                        }
                        Timber.w(result.exception, "Ошибка отправки команды $actionLabel телеги $bucketId")
                        _events.trySend(
                            BucketEvent.ShowMessage(
                                message = "«${resolveBucketName(bucketId)}»: ${result.exception.toUserMessage()}",
                                isError = true
                            )
                        )
                    }
                }
            } finally {
                _actionsInProgress.value -= bucketId
            }
        }
    }

    /**
     * Маппит очередной результат опроса в состояние UI.
     *
     * Обновление «тихое»: без сброса в Loading, поэтому спиннер не мигает,
     * раскрытые карточки и позиция скролла сохраняются. StateFlow сам подавляет
     * структурно равные списки — UI обновляется только при реальных изменениях.
     * Ошибка сети не затирает уже показанные данные экраном ошибки.
     *
     * @param result Результат очередной попытки получения списка телег.
     */
    private fun handleResult(result: CustomResult<List<Bucket>>) {
        when (result) {
            is CustomResult.Success -> {
                _uiState.value = BucketUiState.Success(result.data)
            }
            is CustomResult.Error -> {
                if (result.exception is SessionExpiredDomainException) {
                    // TokenInterceptor уже увёл на логин; поллер и сам завершится, stop — страховка
                    bucketPoller.stop()
                    return
                }
                Timber.w(result.exception, "Ошибка обновления списка телег")
                if (_uiState.value !is BucketUiState.Success) {
                    _uiState.value = BucketUiState.Error(
                        message = result.exception.toUserMessage(),
                        isNetworkError = result.exception is NetworkConnectionException
                    )
                }
            }
        }
    }

    /**
     * Возвращает наименование телеги для текста Snackbar.
     *
     * Если список ещё не загружен или телега не найдена, использует фолбэк с кодом.
     *
     * @param bucketId Код бетоновозной телеги.
     * @return Наименование телеги либо «Телега №N».
     */
    private fun resolveBucketName(bucketId: Int): String =
        (_uiState.value as? BucketUiState.Success)
            ?.bucketList?.firstOrNull { it.id == bucketId }?.name
            ?: "Телега №$bucketId"

    /**
     * Маппит исключение в человекочитаемое сообщение для пользователя.
     * Единая точка форматирования ошибок экрана (список, карточка, команды).
     *
     * @return Текст ошибки для UI.
     */
    private fun AppException.toUserMessage(): String = when (this) {
        is NetworkConnectionException -> "Нет соединения с интернетом"
        else -> message ?: "Неизвестная ошибка"
    }
}