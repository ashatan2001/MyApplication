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
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Единая точка управления локальной сессией.
 *
 * Владеет и наблюдаемым флагом, и персистентной очисткой: раньше истечение
 * сессии чистило только куки, оставляя `is_authenticated = true` на диске,
 * что давало «призрачную сессию» после перезапуска.
 *
 * ## Защита от гонки «очистка ↔ новый вход»
 * Отложенная очистка истёкшей сессии выполняется через [clearIfEpoch]: она
 * пропускается, если эпоха кук сменилась (начался новый вход) или вход уже
 * выполняется ([runLogin]). Это исключает уничтожение свежей сессии запоздавшей
 * корутиной очистки.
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

    /**
     * Признак выполняющегося входа.
     *
     * Выставляется в [runLogin] до сетевого вызова и снимается в `finally`.
     * Отложенная очистка ([clearIfEpoch]) уважает этот флаг и не стирает
     * сессию, пока логин ещё не завершён.
     */
    private val loginInProgress = AtomicBoolean(false)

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
     * Выполняет блок входа под защитой от параллельной очистки истёкшей сессии.
     *
     * Пока блок выполняется, [clearIfEpoch] пропускает очистку, чтобы запоздавшая
     * корутина истечения не стёрла куки и профиль создаваемой сессии. Флаг снимается
     * в `finally` при любом исходе, включая отмену и исключение.
     *
     * @param block Тело операции входа (сетевой вызов + активация сессии).
     * @return Результат [block].
     */
    suspend fun <T> runLogin(block: suspend () -> T): T {
        loginInProgress.set(true)
        try {
            return block()
        } finally {
            loginInProgress.set(false)
        }
    }

    /**
     * Полностью очищает сессию и дожидается записи на диск.
     *
     * Идемпотентен; повторный вызов безопасен. Ошибка записи DataStore
     * логируется, но не прерывает цепочку logout/onAuthError.
     *
     * Безусловная очистка: используется для явного выхода и обработки фатальных
     * ошибок авторизации. Для отложенной очистки истёкшей сессии применяйте
     * [clearIfEpoch], чтобы не разрушить параллельно созданную новую сессию.
     */
    suspend fun clear() = mutex.withLock { clearLocked() }

    /**
     * Очищает сессию, только если она не сменилась с момента постановки очистки.
     *
     * Пропускает очистку, если:
     * - выполняется вход ([runLogin]) — новая сессия ещё создаётся;
     * - эпоха кук отличается от [expectedEpoch] — уже начался новый вход или
     *   прошла другая очистка, и текущее действие устарело.
     *
     * @param expectedEpoch Эпоха кук, зафиксированная до постановки очистки.
     * @return true, если очистка выполнена; false, если пропущена как устаревшая.
     */
    suspend fun clearIfEpoch(expectedEpoch: Long): Boolean = mutex.withLock {
        if (loginInProgress.get()) {
            Timber.d("clearIfEpoch пропущен: выполняется вход")
            return@withLock false
        }
        if (cookieJar.currentEpoch != expectedEpoch) {
            Timber.d("clearIfEpoch пропущен: сессия сменилась (ожидалась эпоха $expectedEpoch)")
            return@withLock false
        }
        clearLocked()
        true
    }

    /**
     * Тело полной очистки; вызывается только под удержанным [mutex].
     *
     * Сбрасывает наблюдаемый флаг, стирает куки с ожиданием диска и удаляет
     * сессионные ключи профиля. Ошибка очистки профиля логируется, но не
     * прерывает цепочку.
     */
    private suspend fun clearLocked() {
        _isSessionActive.value = false
        cookieJar.clearCookiesAwaited()
        runCatching { localDataSource.clearSession() }
            .onFailure { Timber.e(it, "Не удалось очистить auth_data") }
    }

    /**
     * Обработка принудительного истечения сессии из синхронного кода OkHttp.
     *
     * Дедупликация: параллельные 401 обрабатываются последовательно под блокировкой
     * в [com.example.data.network.TokenInterceptor]; после первой очистки флаг = false
     * и живых кук нет, поэтому событие отправляется ровно один раз.
     * Флаг и память кук сбрасываются немедленно, персистентная очистка
     * и событие — в скоупе приложения, интерсептор не блокируется.
     *
     * @param expectedEpoch Эпоха кук на момент отправки запроса. Если задана и не
     *   совпадает с текущей, истечение относится к устаревшей сессии (пользователь
     *   уже перелогинился) и обработка полностью пропускается — новая сессия не
     *   затрагивается ни синхронной, ни отложенной очисткой.
     */
    fun expireAsync(expectedEpoch: Long? = null) {
        if (expectedEpoch != null && cookieJar.currentEpoch != expectedEpoch) {
            Timber.d("expireAsync пропущен: сессия сменилась (ожидалась эпоха $expectedEpoch)")
            return
        }
        val hadFlag = _isSessionActive.compareAndSet(expect = true, update = false)
        val hadCookies = cookieJar.hasAliveCookies()
        if (!hadFlag && !hadCookies) return
        cookieJar.clearCookiesOnly()
        val epochAfterClear = cookieJar.currentEpoch
        scope.launch {
            val cleaned = try {
                clearIfEpoch(epochAfterClear)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Не удалось полностью очистить истёкшую сессию")
                // Память и флаг уже сброшены синхронно — событие всё равно требуется.
                true
            }
            if (cleaned) {
                authEventBus.notifySessionExpired()
            }
        }
    }
}