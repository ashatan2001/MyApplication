package com.example.myapplication.presentation.ui.queue

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Визуальные параметры Snackbar для сообщений очереди.
 *
 * Признак ошибки хранится в самом сообщении, а не в изменяемом состоянии экрана:
 * окраска гарантированно соответствует конкретному сообщению.
 *
 * @property message Текст сообщения.
 * @property isError true — сообщение об ошибке: errorContainer, большая длительность.
 * @property actionLabel Подпись действия (не используется).
 * @property duration Длительность показа: ошибки дольше, чтобы их успели прочитать.
 * @property withDismissAction Кнопка закрытия показывается для ошибок.
 */
internal data class QueueSnackbarVisuals(
    override val message: String,
    val isError: Boolean,
    override val actionLabel: String? = null,
    override val duration: SnackbarDuration =
        if (isError) SnackbarDuration.Long else SnackbarDuration.Short,
    override val withDismissAction: Boolean = isError,
) : SnackbarVisuals

/**
 * Хост Snackbar очереди с окраской по типу сообщения.
 *
 * Ошибки показываются на errorContainer, обычные сообщения — на inverseSurface.
 * Тип сообщения берётся из [QueueSnackbarVisuals], привязанного к конкретному
 * сообщению, поэтому окраска не «протечёт» на следующее сообщение.
 *
 * @param hostState Состояние очереди Snackbar-сообщений.
 * @param modifier Модификатор контейнера хоста.
 */
@Composable
internal fun QueueSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        val isError = (data.visuals as? QueueSnackbarVisuals)?.isError == true
        Snackbar(
            snackbarData = data,
            containerColor =
                if (isError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.inverseSurface
                },
            contentColor =
                if (isError) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.inverseOnSurface
                },
            dismissActionContentColor =
                if (isError) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.inverseOnSurface
                },
        )
    }
}