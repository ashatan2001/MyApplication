package com.example.data.util

import com.example.data.local.AuthLocalDataSource
import com.example.data.network.CustomCookieJar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Единая точка очистки локальной сессии.
 *
 * Инкапсулирует знание о том, какие хранилища составляют сессию:
 * куки ([CustomCookieJar]), профиль и флаг авторизации ([AuthLocalDataSource]).
 * Владеет наблюдаемым состоянием авторизации, чтобы все потребители
 * ([com.example.data.repository.AuthRepositoryImpl] и остальные репозитории)
 * видели одно и то же значение.
 *
 * Не отправляет события в шину: выбор семантики события (ручной выход
 * против истечения сессии) — ответственность use-case слоя.
 *
 * @param cookieJar Хранилище кук аутентификации.
 * @param localDataSource Локальное хранилище профиля и флага авторизации.
 */
@Singleton
class SessionCleaner @Inject constructor(
    private val cookieJar: CustomCookieJar,
    private val localDataSource: AuthLocalDataSource
) {

    private val _isSessionActive = MutableStateFlow(false)

    /**
     * Признак активной сессии.
     *
     * Обновляется синхронно при [markActive] и [clear], поэтому подписчики
     * узнают об изменении немедленно, не дожидаясь записи в DataStore.
     */
    val isSessionActive: StateFlow<Boolean> = _isSessionActive.asStateFlow()

    /**
     * Отмечает сессию как активную после успешного входа.
     *
     * Вызывается из [com.example.data.repository.AuthRepositoryImpl.login].
     */
    fun markActive() {
        _isSessionActive.value = true
    }

    /**
     * Полностью очищает локальную сессию.
     *
     * Порядок важен: сначала синхронно сбрасывается наблюдаемый флаг,
     * чтобы UI отреагировал сразу, затем асинхронно чистятся персистентные
     * хранилища. Идемпотентен — повторный вызов безопасен.
     *
     * Suspend, потому что [AuthLocalDataSource.clearSession] выполняет
     * запись в DataStore.
     */
    suspend fun clear() {
        _isSessionActive.value = false
        cookieJar.clearCookiesOnly()
        localDataSource.clearSession()
    }
}