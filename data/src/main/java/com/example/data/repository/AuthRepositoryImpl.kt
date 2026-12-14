package com.example.data.repository

import com.example.data.local.AuthLocalDataSource
import com.example.data.remote.AuthRemoteDataSource
import com.example.data.util.SessionCleaner
import com.example.domain.model.AuthState
import com.example.domain.model.AuthSuccess
import com.example.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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
    private val sessionCleaner: SessionCleaner
) : AuthRepository {

    /** Scope для восстановления состояния сессии из DataStore. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)

    init {
        scope.launch {
            try {
                localDataSource.getAuthState().collect { isActive ->
                    if (isActive) sessionCleaner.markActive()
                    _authState.value = if (isActive) {
                        AuthState.Authenticated
                    } else {
                        AuthState.Unauthenticated
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Не удалось прочитать состояние сессии из DataStore")
                _authState.value = AuthState.Error("Ошибка чтения сессии: ${e.message}")
            }
        }

        // Реагируем на очистку из любого репозитория.
        scope.launch {
            sessionCleaner.isSessionActive.collect { isActive ->
                if (!isActive && _authState.value == AuthState.Authenticated) {
                    _authState.value = AuthState.Unauthenticated
                }
            }
        }
    }

    /**
     * Выполняет вход и сохраняет сессию.
     *
     * В ответе логина есть только ФИО и приветствие — идентификатор
     * пользователя приходит позже из профиля.
     *
     * @param username Логин пользователя.
     * @param password Пароль пользователя.
     * @return [AuthSuccess] с информацией об успешной авторизации.
     */
    override suspend fun login(username: String, password: String): AuthSuccess {
        val response = remoteDataSource.login(username, password)
        localDataSource.savePersonName(response.fullName)
        localDataSource.saveAuthState(true)
        sessionCleaner.markActive()
        _authState.value = AuthState.Authenticated
        return AuthSuccess(fullName = response.fullName, message = response.message)
    }

    /**
     * Обновляет токены доступа.
     *
     * CancellationException пробрасывается без очистки: отмена означает
     * завершение вызывающей корутины, а не невалидность сессии.
     */
    override suspend fun refreshToken() {
        try {
            remoteDataSource.refreshToken()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Не удалось обновить токен, очищаем сессию")
            sessionCleaner.clear()
        }
    }

    /**
     * Завершает сессию: сетевой запрос + безусловная локальная очистка.
     *
     * Очистка выполняется ровно один раз, вне try/catch. Событие отправляет
     * [com.example.domain.usecase.LogoutUseCase].
     */
    override suspend fun logout() {
        try {
            remoteDataSource.logout()
        } catch (e: CancellationException) {
            sessionCleaner.clear()
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Сетевой запрос на logout не удался, выполняем локальную очистку")
        }
        sessionCleaner.clear()
    }

    override fun getAuthState(): Flow<AuthState> = _authState.asStateFlow()
}