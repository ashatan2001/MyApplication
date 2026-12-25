package com.example.myapplication.presentation.util

import android.util.Log
import com.example.data.exception.NetworkException
import com.example.data.exception.NoDataException
import com.example.domain.exception.NetworkConnectionException
import com.example.domain.exception.SessionExpiredDomainException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.crashlytics
import timber.log.Timber
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Дерево логирования для release: отправляет в Crashlytics только WARN и ERROR.
 *
 * Доступность Crashlytics определяется лениво один раз через [FirebaseApp.getInstance]
 * (без Context): он возвращает дефолтное приложение либо бросает
 * [IllegalStateException], если оно не инициализировано (нет google-services.json).
 * Это делает дерево безопасным при отсутствии конфигурации Firebase.
 *
 * ## Фильтрация штатных ошибок
 * Ожидаемые транзиентные ошибки (недоступность сети, истечение сессии, отсутствие
 * данных за период) пишутся только как breadcrumb и НЕ отправляются через
 * `recordException`. Иначе офлайн-устройство при периодическом опросе генерирует
 * сотни non-fatal в час: расходуется квота Crashlytics, трафик и батарея, а реальные
 * дефекты тонут в шуме.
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
        if (t != null && !isExpectedTransient(t)) {
            Firebase.crashlytics.recordException(t)
        }
    }

    /**
     * Определяет, является ли ошибка ожидаемой и транзиентной.
     *
     * Такие ошибки — нормальная часть работы приложения (офлайн, истечение
     * сессии, пустой период), а не дефекты: они не должны попадать в non-fatal.
     * Проверяется только тип верхнего уровня, без обхода cause-цепочки, чтобы
     * не замаскировать неожиданный сбой, лишь имеющий сетевую причину.
     *
     * @param t Исключение из лога.
     * @return true, если ошибку не нужно отправлять как non-fatal.
     */
    private fun isExpectedTransient(t: Throwable): Boolean = when (t) {
        is NetworkConnectionException,
        is SessionExpiredDomainException,
        is NoDataException,
        is NetworkException,
        is SocketTimeoutException,
        is UnknownHostException -> true
        else -> false
    }
}