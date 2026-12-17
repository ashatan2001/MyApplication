package com.example.data.util

import com.example.data.di.ApplicationScope
import com.example.data.local.AuthLocalDataSource
import com.example.data.network.CustomCookieJar
import com.example.domain.event.AuthEventBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Единая точка управления локальной сессией.
 *
 * Владеет и наблюдаемым флагом, и персистентной очисткой: раньше истечение
 * сессии чистило только куки, оставляя `is_authenticated = true` на диске,
 * что давало «призрачную сессию» после перезапуска.
 *
 * @param cookieJar Хранилище кук аутентификации.
 * @param localDataSource Хранилище профиля и флага авторизации.
 * @param scope Скоуп приложения для очистки из синхронного кода OkHttp.
 * @param authEventBus Шина событий аутентификации.
 */
@Singleton
class SessionCleaner @Inject constructor(
    private val cookieJar: CustomCookieJar,
    private val localDataSource: AuthLocalDataSource,
    @ApplicationScope private val scope: CoroutineScope,
    private val authEventBus: AuthEventBus
) {

    /** Сериализует вход и выход, исключая рассинхрон памяти и диска. */
    private val mutex = Mutex()

    private val _isSessionActive = MutableStateFlow(false)

    /** Признак активной сессии, обновляемый синхронно для немедленной реакции UI. */
    val isSessionActive: StateFlow<Boolean> = _isSessionActive.asStateFlow()

    /**
     * Отмечает сессию активной при восстановлении из DataStore.
     *
     * Диск уже содержит валидные данные, поэтому запись не выполняется.
     */
    fun markActive() {
        _isSessionActive.value = true
    }

    /**
     * Активирует сессию после успешного входа.
     *
     * @param userId Идентификатор пользователя из access-токена.
     * @param userName Отображаемое имя пользователя.
     */
    suspend fun activate(userId: Int, userName: String) = mutex.withLock {
        localDataSource.saveSession(userId = userId, userName = userName)
        _isSessionActive.value = true
    }

    /**
     * Полностью очищает сессию и дожидается записи на диск.
     *
     * Идемпотентен; повторный вызов безопасен. Ошибка записи DataStore
     * логируется, но не прерывает цепочку logout/onAuthError.
     */
    suspend fun clear() = mutex.withLock {
        _isSessionActive.value = false
        cookieJar.clearCookiesAwaited()
        runCatching { localDataSource.clearSession() }
            .onFailure { Timber.e(it, "Не удалось очистить auth_data") }
    }

    /**
     * Обработка принудительного истечения сессии из синхронного кода OkHttp.
     *
     * Дедупликация: параллельные 401 обрабатываются последовательно под блокировкой
     *  в [TokenInterceptor]; после первой очистки флаг = false и живых кук нет,
     *  поэтому событие отправляется ровно один раз.
     *  Флаг и память кук сбрасываются немедленно, персистентная очистка
     *  и событие — в скоупе приложения, интерсептор не блокируется.
     */
    fun expireAsync() {
        val hadFlag = _isSessionActive.compareAndSet(expect = true, update = false)
        val hadCookies = cookieJar.hasAliveCookies()
        if (!hadFlag && !hadCookies) return
        cookieJar.clearCookiesOnly()
        scope.launch {
            try {
                clear()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Не удалось полностью очистить истёкшую сессию")
            }
            authEventBus.notifySessionExpired()
        }
    }
}