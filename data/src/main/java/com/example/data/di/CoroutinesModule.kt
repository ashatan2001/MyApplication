package com.example.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * Квалификатор скоупа времени жизни приложения.
 *
 * Заменяет ручные `CoroutineScope(SupervisorJob() + Dispatchers.IO)` в синглтонах:
 * все фоновые подписки живут в одном управляемом скоупе.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/**
 * Квалификатор DataStore с куками аутентификации (файл `auth_cookies`).
 *
 * Без квалификатора любой потребитель `DataStore<Preferences>` молча получал
 * хранилище сессии и мог его очистить.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class CookieDataStore

/**
 * Модуль корутин-инфраструктуры приложения.
 */
@Module
@InstallIn(SingletonComponent::class)
object CoroutinesModule {

    /**
     * Создаёт скоуп, живущий столько же, сколько процесс приложения.
     *
     * `SupervisorJob` изолирует падения дочерних корутин: сбой одной фоновой
     * подписки не отменяет остальные.
     *
     * @return Скоуп для фоновых операций синглтонов data-слоя.
     */
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
}