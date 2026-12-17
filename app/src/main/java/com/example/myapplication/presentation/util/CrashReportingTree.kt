package com.example.myapplication.presentation.util

import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.ktx.crashlytics
import com.google.firebase.ktx.Firebase
import timber.log.Timber

/**
 * Дерево логирования для release: отправляет в Crashlytics только WARN и ERROR.
 *
 * Доступность Crashlytics определяется лениво один раз через [FirebaseApp.getInstance]
 * (без Context): он возвращает дефолтное приложение либо бросает
 * [IllegalStateException], если оно не инициализировано (нет google-services.json).
 * Это делает дерево безопасным при отсутствии конфигурации Firebase.
 */
class CrashReportingTree : Timber.Tree() {
    /**
     * Признак инициализированности Firebase.
     *
     * Вычисляется при первом обращении и кэшируется: статус не меняется
     * в течение жизни процесса.
     */
    private val crashlyticsAvailable: Boolean by lazy {
        try {
            FirebaseApp.getInstance()
            true
        } catch (e: IllegalStateException) {
            false
        }
    }

    /**
     * Обрабатывает событие логирования.
     *
     * @param priority Приоритет сообщения.
     * @param tag Тег лога.
     * @param message Текст сообщения.
     * @param t Связанное исключение (может быть null).
     */
    override fun log(
        priority: Int,
        tag: String?,
        message: String,
        t: Throwable?,
    ) {
        if (priority < Log.WARN) return
        if (!crashlyticsAvailable) return
        Firebase.crashlytics.log(message)
        if (t != null) {
            Firebase.crashlytics.recordException(t)
        }
    }
}
