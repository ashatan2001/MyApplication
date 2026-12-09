package com.example.domain.event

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
 *   не требуется; используется только для навигации на экран входа.
 *
 * Оба потока имеют replay = 1, чтобы событие не терялось, если подписчик
 * подключается после эмитирования (например, Activity пересоздаётся).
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
     * Вызывается из AuthRepository.logout() после успешной очистки.
     */
    suspend fun notifyManualLogout()
}

/**
 * Реализация [AuthEventBus] на основе [SharedFlow].
 *
 * Синглтон Hilt гарантирует единую точку подписки для всех компонентов.
 * Replay = 1 предотвращает потерю события при поздней подписке;
 * extraBufferCapacity = 0 достаточен, так как emit неблокирующий
 * при наличии replay-слота.
 */
@Singleton
class AuthEventBusImpl @Inject constructor() : AuthEventBus {

    private val _logoutEvents = MutableSharedFlow<Unit>(
        replay = 1,
        extraBufferCapacity = 0
    )
    override val logoutEvents: SharedFlow<Unit> = _logoutEvents.asSharedFlow()

    private val _manualLogoutEvents = MutableSharedFlow<Unit>(
        replay = 1,
        extraBufferCapacity = 0
    )
    override val manualLogoutEvents: SharedFlow<Unit> = _manualLogoutEvents.asSharedFlow()

    override suspend fun notifySessionExpired() {
        _logoutEvents.emit(Unit)
    }

    override suspend fun notifyManualLogout() {
        _manualLogoutEvents.emit(Unit)
    }
}