package com.example.myapplication.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.event.AuthEventBus
import com.example.domain.model.AuthState
import com.example.domain.usecase.LogoutUseCase
import com.example.domain.usecase.ObserveAuthStateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel для управления глобальным состоянием сессии пользователя.
 *
 * Предоставляет реактивный поток состояния авторизации и события выхода.
 * Используется в [com.example.myapplication.presentation.ui.MainActivity]
 * для навигации и показа Snackbar.
 *
 * @param observeAuthStateUseCase UseCase для наблюдения за изменениями состояния авторизации.
 * @param authEventBus Шина событий для получения уведомлений о выходе из системы.
 * @param logoutUseCase UseCase для выполнения выхода.
 */
@HiltViewModel
class SessionViewModel @Inject constructor(
    observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val authEventBus: AuthEventBus,
    private val logoutUseCase: LogoutUseCase
) : ViewModel() {

    init {
        Timber.d("SessionViewModel инициализирован")
    }

    /**
     * Состояние авторизации пользователя.
     *
     * [SharingStarted.Lazily]: подписка на источник создаётся при появлении
     * первого коллектора и больше не останавливается.
     */
    val authState: StateFlow<AuthState> = observeAuthStateUseCase()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = AuthState.Loading
        )

    /** События принудительного завершения сессии — требуют Snackbar. */
    val logoutEvents: SharedFlow<Unit> = authEventBus.logoutEvents

    /** События ручного выхода — Snackbar не требуется. */
    val manualLogoutEvents: SharedFlow<Unit> = authEventBus.manualLogoutEvents

    /**
     * Подтверждает обработку события истечения сессии.
     *
     * Вызывается сразу при получении события, до показа Snackbar: если вызывающая
     * корутина будет отменена (поворот экрана), событие всё равно считается
     * обработанным и не покажется повторно.
     */
    fun acknowledgeSessionExpired() = authEventBus.acknowledgeSessionExpired()

    /** Подтверждает обработку события ручного выхода. */
    fun acknowledgeManualLogout() = authEventBus.acknowledgeManualLogout()

    /**
     * Инициирует выход из системы по инициативе пользователя.
     *
     * UseCase отправляет запрос на отзыв токена, безусловно очищает локальные
     * данные и публикует событие ручного выхода. Сетевая ошибка не мешает
     * локальной очистке.
     */
    fun logout() {
        viewModelScope.launch {
            try {
                logoutUseCase()
                Timber.d("Выход из системы выполнен успешно")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Выход завершился с ошибкой, локальная очистка выполнена репозиторием")
            }
        }
    }
}