package com.example.myapplication

import android.app.Application
import com.example.myapplication.presentation.util.CrashReportingTree
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber

/**
 * Главный класс приложения, инициализирующий зависимости Hilt и логирование.
 *
 * В режиме отладки используется стандартное дерево логирования Timber.
 * В релизном режиме логи уровня VERBOSE, DEBUG и INFO игнорируются,
 * а ошибки и предупреждения отправляются в Firebase Crashlytics.
 */
@HiltAndroidApp
class MyApplication : Application() {

    /**
     * Вызывается при создании приложения.
     * Настраивает стратегию логирования в зависимости от типа сборки.
     */
    override fun onCreate() {
        super.onCreate()

        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        } else {
            Timber.plant(CrashReportingTree())
        }
    }
}