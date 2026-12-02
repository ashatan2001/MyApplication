package com.example.myapplication.presentation.ui.queue

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.example.myapplication.presentation.util.IconSize
import com.example.myapplication.presentation.util.Spacing

/**
 * Пустое состояние очереди: иконка, заголовок и пояснение с подсказкой о жесте обновления.
 *
 * @param modifier Модификатор контейнера.
 */
@Composable
internal fun QueueEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(Spacing.Lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Icon(
            imageVector = Icons.Default.PendingActions,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(IconSize.Xl),
        )
        Text(
            text = "Очередь заявок пуста",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = "Новые заявки на отгрузку появятся здесь. Потяните вниз, чтобы обновить.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Состояние ошибки загрузки с кнопкой повтора.
 *
 * @param message Человекочитаемый текст ошибки.
 * @param onRetry Колбэк повторной загрузки.
 * @param modifier Модификатор контейнера.
 */
@Composable
internal fun QueueErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(Spacing.Lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(IconSize.Xl),
        )
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onRetry) { Text("Повторить") }
    }
}

/**
 * Линейный индикатор выполняющейся операции у верхней кромки контейнера.
 *
 * Вынесен в функцию с приёмником [BoxScope] намеренно: внутри вложенных лямбд
 * Column + PullToRefreshBox компилятор разрешает вызов AnimatedVisibility
 * в расширение ColumnScope. В теле этой функции в области видимости только
 * BoxScope, поэтому выбирается базовая перегрузка, а Modifier.align(TopCenter)
 * позиционирует индикатор поверх списка без скрима.
 *
 * @param visible true — операция выполняется, индикатор показывается.
 */
@Composable
internal fun BoxScope.QueueProcessingIndicator(visible: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter),
    ) {
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Выполняется операция с заявкой" },
        )
    }
}