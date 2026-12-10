package com.example.domain.event

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Шина событий аутентификации.
 *
 * Разделяет два семантически разных события:
 * - [logoutEvents] — принудительное завершение сессии (истечение токена,
 *   неудачный refresh). Требует показа сообщения пользователю.
 * - [manualLogoutEvents] — выход по инициативе пользователя. Сообщение
 *   не требуется.
 *
 * ## Подтверждение обработки
 * Оба потока имеют `replay = 1`, чтобы событие не терялось при поздней подписке.
 * Обратная сторона: новая подписка (например, после поворота экрана) немедленно
 * получает **старое** событие и показывает Snackbar повторно. Поэтому потребитель
 * обязан вызвать [acknowledgeSessionExpired] / [acknowledgeManualLogout] сразу
 * после того, как принял событие в обработку.
 */
interface AuthEventBus {
    /** Принудительное завершение сессии (не по инициативе пользователя). */
    val logoutEvents: SharedFlow<Unit>

    /** Выход по инициативе пользователя (кнопка «Выйти»). */
    val manualLogoutEvents: SharedFlow<Unit>

    /**
     * Отправляет событие принудительного завершения сессии.
     * Вызывается из TokenInterceptor / CookieJar при ошибке обновления токена.
     */
    suspend fun notifySessionExpired()

    /**
     * Отправляет событие ручного выхода.
     * Вызывается из LogoutUseCase после успешной очистки.
     */
    suspend fun notifyManualLogout()

    /**
     * Подтверждает обработку события истечения сессии и очищает replay-кэш.
     *
     * Без вызова событие будет доставлено повторно каждой новой подписке.
     */
    fun acknowledgeSessionExpired()

    /**
     * Подтверждает обработку события ручного выхода и очищает replay-кэш.
     */
    fun acknowledgeManualLogout()
}

/**
 * Реализация [AuthEventBus] на основе [SharedFlow].
 *
 * Синглтон Hilt гарантирует единую точку подписки для всех компонентов.
 * `replay = 1` предотвращает потерю события при поздней подписке;
 * `extraBufferCapacity = 0` достаточно, так как emit неблокирующий
 * при наличии replay-слота.
 */
@Singleton
class AuthEventBusImpl @Inject constructor() : AuthEventBus {

    private val _logoutEvents = MutableSharedFlow<Unit>(replay = 1, extraBufferCapacity = 0)
    override val logoutEvents: SharedFlow<Unit> = _logoutEvents.asSharedFlow()

    private val _manualLogoutEvents = MutableSharedFlow<Unit>(replay = 1, extraBufferCapacity = 0)
    override val manualLogoutEvents: SharedFlow<Unit> = _manualLogoutEvents.asSharedFlow()

    override suspend fun notifySessionExpired() {
        _logoutEvents.emit(Unit)
    }

    override suspend fun notifyManualLogout() {
        _manualLogoutEvents.emit(Unit)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun acknowledgeSessionExpired() {
        _logoutEvents.resetReplayCache()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun acknowledgeManualLogout() {
        _manualLogoutEvents.resetReplayCache()
    }
}