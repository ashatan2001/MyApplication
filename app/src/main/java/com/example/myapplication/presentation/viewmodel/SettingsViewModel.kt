package com.example.myapplication.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.exception.NetworkConnectionException
import com.example.domain.exception.ServerApiException
import com.example.domain.usecase.ObserveServerUrlUseCase
import com.example.domain.usecase.ResetServerUrlUseCase
import com.example.domain.usecase.SaveServerUrlUseCase
import com.example.domain.usecase.TestConnectionUseCase
import com.example.domain.util.CustomResult
import com.example.myapplication.presentation.util.UrlValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * ViewModel для управления состоянием экрана настроек сервера.
 *
 * Архитектура состояния:
 * - [currentUrl] — актуальный URL из DataStore (только для отображения в поле ввода)
 * - [operationState] — состояние операций (сохранение, сброс, проверка подключения)
 * - [connectionStatus] — статус подключения к серверу (для UI-индикатора)
 * - [events] — одноразовые события навигации
 *
 * Ввод валидируется через [UrlValidator] ДО сохранения и ДО сетевой проверки:
 * некорректный адрес не попадает ни в DataStore, ни в сеть. HTTP допускается
 * (сервер не поддерживает HTTPS), но UI показывает предупреждение о cleartext.
 *
 * @param observeServerUrlUseCase UseCase для наблюдения за URL.
 * @param saveServerUrlUseCase UseCase для сохранения URL.
 * @param resetServerUrlUseCase UseCase для сброса URL.
 * @param testConnectionUseCase UseCase для проверки подключения.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val observeServerUrlUseCase: ObserveServerUrlUseCase,
    private val saveServerUrlUseCase: SaveServerUrlUseCase,
    private val resetServerUrlUseCase: ResetServerUrlUseCase,
    private val testConnectionUseCase: TestConnectionUseCase
) : ViewModel() {

    /**
     * Текущий URL сервера из DataStore.
     * Используется ТОЛЬКО для отображения в поле ввода, не для управления состоянием.
     * Инициализируется пустой строкой, затем получает реальное значение из DataStore.
     */
    val currentUrl: StateFlow<String> = observeServerUrlUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    /**
     * Состояние операций (сохранение, сброс, проверка подключения).
     * Управляется вручную, НЕ перезаписывается collect из DataStore.
     */
    private val _operationState = MutableStateFlow<OperationState>(OperationState.Idle)
    val operationState: StateFlow<OperationState> = _operationState.asStateFlow()

    /**
     * Статус подключения к серверу для UI-индикатора.
     * Обновляется только при вызове [testConnection].
     */
    private val _connectionStatus = MutableStateFlow<ServerConnectionStatus>(ServerConnectionStatus.NotChecked)
    val connectionStatus: StateFlow<ServerConnectionStatus> = _connectionStatus.asStateFlow()

    /**
     * Канал для одноразовых событий навигации.
     * Использует [Channel.BUFFERED] для гарантии доставки даже если подписчик не активен.
     */
    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /**
     * Сохраняет новый URL сервера после валидации.
     *
     * Некорректный адрес отклоняется сразу ([OperationState.Error]), без записи
     * в DataStore. При успехе отправляет [SettingsEvent.NavigateToAuth].
     * Нормализацию при записи выполняет репозиторий — единый источник истины.
     *
     * @param url Новый адрес сервера (схема необязательна).
     */
    fun saveUrl(url: String) {
        when (val validation = UrlValidator.validate(url)) {
            is UrlValidator.ValidationResult.Invalid -> {
                _operationState.value = OperationState.Error(validation.message)
                return
            }
            is UrlValidator.ValidationResult.Valid -> Unit
        }
        viewModelScope.launch {
            _operationState.value = OperationState.Saving
            try {
                saveServerUrlUseCase(url)
                _events.send(SettingsEvent.NavigateToAuth)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Ошибка сохранения URL")
                _operationState.value = OperationState.Error(e.message ?: "Ошибка сохранения")
            } finally {
                if (_operationState.value is OperationState.Saving ||
                    _operationState.value is OperationState.Testing) {
                    _operationState.value = OperationState.Idle
                }
            }
        }
    }

    /**
     * Сбрасывает URL сервера к значению по умолчанию.
     *
     * При успехе [currentUrl] автоматически обновится через DataStore.
     * При ошибке устанавливает [OperationState.Error].
     */
    fun resetToDefault() {
        viewModelScope.launch {
            _operationState.value = OperationState.Saving
            try {
                resetServerUrlUseCase()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Ошибка сброса URL")
                _operationState.value = OperationState.Error(e.message ?: "Ошибка сброса")
            } finally {
                if (_operationState.value is OperationState.Saving ||
                    _operationState.value is OperationState.Testing) {
                    _operationState.value = OperationState.Idle
                }
            }
        }
    }

    /**
     * Тестирует подключение к указанному URL через [TestConnectionUseCase].
     *
     * Некорректный адрес отклоняется до сетевого вызова: статус сразу
     * [ServerConnectionStatus.Disconnected] с причиной валидации.
     * Иначе устанавливает [OperationState.Testing] на время проверки,
     * блокируя другие кнопки, и обновляет [connectionStatus] результатом.
     *
     * @param url URL для проверки (схема необязательна).
     */
    fun testConnection(url: String) {
        when (val validation = UrlValidator.validate(url)) {
            is UrlValidator.ValidationResult.Invalid -> {
                _connectionStatus.value = ServerConnectionStatus.Disconnected(validation.message)
                return
            }
            is UrlValidator.ValidationResult.Valid -> Unit
        }
        viewModelScope.launch {
            Timber.d("Начало проверки подключения к: $url")
            _operationState.value = OperationState.Testing
            _connectionStatus.value = ServerConnectionStatus.Checking

            try {
                val result = testConnectionUseCase(url)

                when (result) {
                    is CustomResult.Success -> {
                        Timber.d("Подключение успешно установлено")
                        _connectionStatus.value = ServerConnectionStatus.Connected
                    }
                    is CustomResult.Error -> {
                        val e = result.exception
                        Timber.e(e, "Ошибка при проверке подключения")

                        val errorMessage = when (e) {
                            is NetworkConnectionException -> "Нет подключения к интернету или хост не найден"
                            is ServerApiException -> e.message ?: "Сервер вернул ошибку"
                            else -> e.message ?: "Неизвестная ошибка"
                        }

                        _connectionStatus.value = ServerConnectionStatus.Disconnected(errorMessage)
                    }
                }
            } finally {
                _operationState.value = OperationState.Idle
            }
        }
    }
}

/**
 * Состояние операций (сохранение, сброс, проверка подключения).
 *
 * Отдельно от [SettingsViewModel.currentUrl], чтобы изменения в DataStore не перезаписывали
 * промежуточные состояния (Saving/Testing/Error).
 */
sealed class OperationState {
    /** Нет активной операции. Кнопки разблокированы. */
    data object Idle : OperationState()

    /** Выполняется сохранение или сброс URL. */
    data object Saving : OperationState()

    /** Выполняется проверка подключения к серверу. */
    data object Testing : OperationState()

    /** Операция завершилась с ошибкой (включая отказ валидации ввода). */
    data class Error(val message: String) : OperationState()
}

/**
 * Статус подключения к серверу для UI-индикатора.
 *
 * Отображается под полем ввода URL после нажатия кнопки "Проверить".
 */
sealed class ServerConnectionStatus {
    /** Подключение не проверялось. Индикатор скрыт. */
    data object NotChecked : ServerConnectionStatus()

    /** Проверка выполняется. Отображается прогресс-индикатор. */
    data object Checking : ServerConnectionStatus()

    /** Сервер доступен. Отображается зелёная галочка. */
    data object Connected : ServerConnectionStatus()

    /** Сервер недоступен либо адрес не прошёл валидацию. Отображается красная ошибка. */
    data class Disconnected(val error: String) : ServerConnectionStatus()
}

/**
 * Одноразовые события для навигации из экрана настроек.
 */
sealed class SettingsEvent {
    /** URL успешно сохранен, можно переходить к авторизации. */
    data object NavigateToAuth : SettingsEvent()
}