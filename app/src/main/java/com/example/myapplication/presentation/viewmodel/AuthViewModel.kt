package com.example.myapplication.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.exception.*
import com.example.domain.usecase.LoginUseCase
import com.example.domain.usecase.LogoutUseCase
import com.example.domain.util.CustomResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * Состояние экрана авторизации.
 */
sealed class AuthUiState {
    /** Форма не отправлялась. */
    data object Idle : AuthUiState()

    /** Выполняется запрос авторизации. */
    data object Loading : AuthUiState()

    /** Авторизация успешна. */
    data class Success(val fullName: String) : AuthUiState()

    /** Авторизация завершилась ошибкой. */
    data class Error(val message: String) : AuthUiState()
}

/**
 * Одноразовые события экрана авторизации для навигации или показа Snackbar.
 */
sealed class AuthEvent {
    /** Вход выполнен — можно переходить в рабочую зону. */
    data object LoginSuccess : AuthEvent()

    /** Выход выполнен. */
    data object LogoutSuccess : AuthEvent()
}

/**
 * ViewModel для управления состоянием и бизнес-логикой экрана авторизации.
 *
 * @param loginUseCase UseCase для выполнения входа в систему.
 * @param logoutUseCase UseCase для выполнения выхода из системы.
 */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val logoutUseCase: LogoutUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _events = Channel<AuthEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /**
     * Инициирует процесс авторизации пользователя.
     *
     * Логин нормализуется: удаляются пробелы по краям — частый артефакт
     * автозаполнения. Пароль передаётся без изменений: пробелы могут быть его частью.
     *
     * [CancellationException] пробрасывается: отмена viewModelScope — штатное
     * завершение корутины, а не ошибка, и не должна превращаться в состояние Error.
     *
     * @param username Имя пользователя; пробелы по краям будут удалены.
     * @param password Пароль пользователя без изменений.
     */
    fun login(username: String, password: String) {
        val normalizedUsername = username.trim()
        viewModelScope.launch {
            Timber.d("Начало процесса авторизации для пользователя: $normalizedUsername")
            _uiState.value = AuthUiState.Loading
            try {
                when (val result = loginUseCase(normalizedUsername, password)) {
                    is CustomResult.Success -> {
                        Timber.d("Авторизация успешна: ${result.data.fullName}")
                        _uiState.value = AuthUiState.Success(result.data.fullName)
                        _events.trySend(AuthEvent.LoginSuccess)
                    }

                    is CustomResult.Error -> {
                        val e = result.exception
                        Timber.e(e, "Ошибка авторизации. Тип: ${e.javaClass.simpleName}")
                        _uiState.value = AuthUiState.Error(e.toUserMessage())
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Timber.e(t, "Необработанный сбой в AuthViewModel")
                _uiState.value = AuthUiState.Error(t.message ?: "Критическая ошибка")
            }
        }
    }

    /**
     * Преобразует доменное исключение в сообщение для пользователя.
     *
     * @return Локализованное описание ошибки.
     */
    private fun Throwable.toUserMessage(): String = when (this) {
        is ValidationException -> message ?: "Ошибка валидации данных"
        is AuthenticationFailedException -> message ?: "Неверный логин или пароль"
        is ServerApiException -> message ?: "Ошибка на стороне сервера"
        is NetworkConnectionException -> "Нет подключения к интернету"
        is ServerUnavailableException -> "Сервер недоступен, попробуйте позже"
        is SessionExpiredDomainException -> message ?: "Сессия истекла"
        else -> message ?: "Неизвестная ошибка"
    }
}