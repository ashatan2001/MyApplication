package com.example.data.repository

import com.example.data.local.AuthLocalDataSource
import com.example.data.network.CustomCookieJar
import com.example.data.remote.AuthRemoteDataSource
import com.example.domain.model.AuthState
import com.example.domain.model.AuthSuccess
import com.example.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Реализация [AuthRepository].
 *
 * Отвечает исключительно за управление данными аутентификации:
 * сетевые запросы, локальное хранилище, куки. Не отправляет события
 * в шину — это ответственность use-case слоя.
 *
 * @param remoteDataSource Источник данных для сетевых операций аутентификации.
 * @param localDataSource Локальное хранилище состояния сессии.
 * @param cookieJar Управление куками аутентификации.
 */
@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val remoteDataSource: AuthRemoteDataSource,
    private val localDataSource: AuthLocalDataSource,
    private val cookieJar: CustomCookieJar
) : AuthRepository {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)

    init {
        // Восстанавливаем состояние из локального хранилища при старте.
        // Если куки/токены отсутствуют — пользователь не авторизован.
        val hasSession = cookieJar.getAccessToken() != null
        _authState.value = if (hasSession) AuthState.Authenticated else AuthState.Unauthenticated
    }

    /**
     * Выполняет вход и сохраняет сессию.
     *
     * Сохраняет данные ответа в локальное хранилище через
     * [AuthLocalDataSource.saveUserSession]. Метод является suspend,
     * поэтому вызывается напрямую из suspend-функции login.
     *
     * @param username Логин пользователя.
     * @param password Пароль пользователя.
     * @return [AuthSuccess] с информацией об успешной авторизации.
     */
    override suspend fun login(username: String, password: String): AuthSuccess {
        val response = remoteDataSource.login(username, password)
        localDataSource.saveUserSession(response)
        _authState.value = AuthState.Authenticated
        return AuthSuccess(
            fullName = response.fullName,
            message = response.message
        )
    }

    /**
     * Обновляет токены доступа.
     *
     * Вызывается TokenInterceptor при 401/419. При ошибке очищает
     * локальную сессию и переводит состояние в [AuthState.Unauthenticated].
     * Событие для UI не отправляется — это делает вызывающий код.
     */
    override suspend fun refreshToken() {
        try {
            remoteDataSource.refreshToken()
        } catch (e: Exception) {
            Timber.w(e, "Не удалось обновить токен, очищаем сессию")
            clearLocalSession()
        }
    }

    /**
     * Завершает сессию: сетевой запрос + безусловная локальная очистка.
     *
     * Метод НЕ отправляет события в шину. Оркестрация (выбор типа события,
     * навигация) — ответственность [com.example.domain.usecase.LogoutUseCase].
     *
     * CancellationException пробрасывается после очистки, чтобы не ломать
     * структурированную конкурентность.
     */
    override suspend fun logout() {
        try {
            remoteDataSource.logout()
        } catch (e: kotlinx.coroutines.CancellationException) {
            clearLocalSession()
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Сетевой запрос на logout не удался, выполняем локальную очистку")
        }
        clearLocalSession()
    }

    /**
     * Поток состояний авторизации.
     *
     * @return [Flow] состояний [AuthState]. Не завершается.
     */
    override fun getAuthState(): Flow<AuthState> = _authState.asStateFlow()

    /**
     * Очищает локальные данные сессии и обновляет состояние.
     *
     * Является suspend-функцией, потому что [AuthLocalDataSource.clearSession]
     * выполняет асинхронную операцию с DataStore. Все вызывающие методы
     * ([login], [logout], [refreshToken]) сами являются suspend, поэтому
     * вызов корректен без дополнительных обёрток.
     *
     * Не отправляет события в шину — это ответственность use-case слоя.
     */
    internal suspend fun clearLocalSession() {
        cookieJar.clearCookiesOnly()
        localDataSource.clearSession()
        _authState.value = AuthState.Unauthenticated
    }
}