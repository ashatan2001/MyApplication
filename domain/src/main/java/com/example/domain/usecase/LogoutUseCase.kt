package com.example.domain.usecase

import com.example.domain.event.AuthEventBus
import com.example.domain.repository.AuthRepository
import javax.inject.Inject

/**
 * Use-case выхода из системы.
 *
 * Единственная точка, которая решает, какое событие отправить после
 * очистки сессии. Репозиторий выполняет только операции с данными;
 * оркестрация (событие, навигация) живёт здесь.
 *
 * @param repository Репозиторий аутентификации для очистки данных.
 * @param authEventBus Шина событий для уведомления UI о выходе.
 */
class LogoutUseCase @Inject constructor(
    private val repository: AuthRepository,
    private val authEventBus: AuthEventBus
) {
    /**
     * Выполняет выход по инициативе пользователя.
     *
     * 1. Очищает сессию через репозиторий (сетевой запрос + локальная очистка).
     * 2. Отправляет событие [AuthEventBus.notifyManualLogout].
     *
     * Событие отправляется ПОСЛЕ очистки, чтобы UI не получил сигнал
     * до того, как данные реально удалены.
     */
    suspend operator fun invoke() {
        repository.logout()
        authEventBus.notifyManualLogout()
    }
}