package com.example.data.repository

import com.example.data.di.ApplicationScope
import com.example.data.exception.NetworkException
import com.example.data.local.AuthLocalDataSource
import com.example.data.network.CustomCookieJar
import com.example.data.remote.AuthRemoteDataSource
import com.example.data.util.JwtParser
import com.example.data.util.SessionCleaner
import com.example.domain.exception.AuthenticationFailedException
import com.example.domain.model.AuthState
import com.example.domain.model.AuthSuccess
import com.example.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Реализация [AuthRepository]: сетевые операции, локальная сессия, куки.
 *
 * @param remoteDataSource Сетевые операции аутентификации.
 * @param localDataSource Локальное хранилище сессии.
 * @param sessionCleaner Единая точка активации и очистки сессии.
 * @param cookieJar Хранилище кук с access-токеном.
 * @param jwtParser Извлечение идентификатора пользователя из токена.
 * @param scope Скоуп приложения для восстановления состояния при старте.
 */
@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val remoteDataSource: AuthRemoteDataSource,
    private val localDataSource: AuthLocalDataSource,
    private val sessionCleaner: SessionCleaner,
    private val cookieJar: CustomCookieJar,
    private val jwtParser: JwtParser,
    @ApplicationScope private val scope: CoroutineScope
) : AuthRepository {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)

    init {
        scope.launch { restoreSession() }
        scope.launch {
            sessionCleaner.isSessionActive.collect { isActive ->
                if (!isActive && _authState.value == AuthState.Authenticated) {
                    _authState.value = AuthState.Unauthenticated
                }
            }
        }
    }

    /**
     * Восстанавливает состояние сессии при холодном старте.
     *
     * Флаг достоверен только при наличии живых кук (access ИЛИ refresh —
     * истёкший access восстанавливается через refresh). При таймауте чтения
     * данные НЕ удаляются: медленный диск — не повод для logout.
     *
     * Очистка «флаг без кук» выполняется через [SessionCleaner.clearIfEpoch]
     * с эпохой, зафиксированной до проверки: если параллельно начался вход
     * ([cookieJar.beginSession] уже очистил куки, а ответ логина ещё не пришёл),
     * очистка пропускается и не разрушает выполняющийся вход.
     */
    private suspend fun restoreSession() {
        try {
            localDataSource.getAuthState().collect { persisted ->
                if (!persisted) {
                    _authState.value = AuthState.Unauthenticated
                    return@collect
                }
                if (!cookieJar.awaitLoaded()) {
                    Timber.e("Куки не загружены вовремя — экран входа без очистки данных")
                    _authState.value = AuthState.Unauthenticated
                    return@collect
                }
                val epochBeforeCheck = cookieJar.currentEpoch
                if (!cookieJar.hasAliveCookies()) {
                    Timber.w("Флаг авторизации без живых кук — очищаем сессию")
                    sessionCleaner.clearIfEpoch(epochBeforeCheck)
                    _authState.value = AuthState.Unauthenticated
                    return@collect
                }
                sessionCleaner.markActive()
                _authState.value = AuthState.Authenticated
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Не удалось прочитать состояние сессии")
            _authState.value = AuthState.Error("Ошибка чтения сессии: ${e.message}")
        }
    }

    /**
     * Выполняет вход и сохраняет сессию целиком, включая идентификатор пользователя.
     *
     * Обёрнуто в [SessionCleaner.runLogin]: пока вход выполняется, отложенная
     * очистка истёкшей сессии не стирает создаваемую сессию.
     *
     * @param username Логин пользователя.
     * @param password Пароль пользователя.
     * @return [AuthSuccess] с ФИО и приветствием сервера.
     * @throws AuthenticationFailedException если сервер не выдал разбираемый access-токен.
     */
    override suspend fun login(username: String, password: String): AuthSuccess =
        sessionCleaner.runLogin {
            cookieJar.beginSession()
            val response = remoteDataSource.login(username, password)

            val userId = cookieJar.getAccessToken()?.let(jwtParser::getUserIdFromToken)
            if (userId == null) {
                sessionCleaner.clear()
                throw AuthenticationFailedException("Сервер не выдал корректный токен авторизации")
            }

            sessionCleaner.activate(userId = userId, userName = response.fullName)
            _authState.value = AuthState.Authenticated
            AuthSuccess(fullName = response.fullName, message = response.message)
        }

    /**
     * Обновляет токены доступа.
     *
     * Сетевая недоступность не очищает сессию: офлайн не означает невалидность
     * токена. Ловится data-слойный [NetworkException] — именно его бросает
     * `safeApiCall` внутри [AuthRemoteDataSource.refreshToken].
     */
    override suspend fun refreshToken() {
        try {
            remoteDataSource.refreshToken()
        } catch (e: CancellationException) {
            throw e
        } catch (e: NetworkException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Не удалось обновить токен, очищаем сессию")
            sessionCleaner.clear()
        }
    }

    /**
     * Завершает сессию: сетевой запрос + безусловная локальная очистка.
     */
    override suspend fun logout() {
        try {
            remoteDataSource.logout()
        } catch (e: CancellationException) {
            sessionCleaner.clear()
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Сетевой logout не удался, выполняем локальную очистку")
        }
        sessionCleaner.clear()
    }

    /**
     * Поток состояния авторизации.
     *
     * @return [Flow] с текущим [AuthState].
     */
    override fun getAuthState(): Flow<AuthState> = _authState.asStateFlow()
}