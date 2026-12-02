package com.example.myapplication.presentation.ui.queue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.example.domain.model.Load
import com.example.myapplication.presentation.util.AppShape
import com.example.myapplication.presentation.util.Spacing

/**
 * Диалог изменения количества продукции в заявке.
 *
 * Поле хранит сырой текст: его можно очистить и ввести дробное значение
 * с любым разделителем; подтверждение блокируется при невалидном значении
 * и доступно с клавиатуры (ImeAction.Done).
 *
 * @param load Изменяемая заявка.
 * @param onConfirm Колбэк с новым количеством.
 * @param onDismiss Колбэк закрытия диалога без изменений.
 */
@Composable
internal fun EditLoadDialog(
    load: Load,
    onConfirm: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    var quantityText by rememberSaveable { mutableStateOf(load.quality.toString()) }
    val quantity = quantityText.replace(',', '.').toFloatOrNull()
    val isValid = quantity != null && quantity > 0f
    val isError = quantityText.isNotBlank() && !isValid
    val measure = load.terminal?.measure

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        title = { Text("Заявка №${load.id}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Smd)) {
                Text(
                    text = load.product?.name ?: "Без наименования",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Терминал: ${load.terminal?.name ?: "—"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { input ->
                        if (input.count { it == '.' || it == ',' } <= 1 &&
                            input.all { it.isDigit() || it == '.' || it == ',' }
                        ) {
                            quantityText = input
                        }
                    },
                    label = { Text(if (measure != null) "Количество, $measure" else "Количество") },
                    isError = isError,
                    supportingText = { if (isError) Text("Введите число больше нуля") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (isValid) quantity?.let(onConfirm) },
                    ),
                    singleLine = true,
                    shape = AppShape.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { quantity?.let(onConfirm) },
                enabled = isValid,
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

/**
 * Диалог перемещения заявки в очереди её терминала.
 *
 * Валидирует позицию на клиенте: целое число от 1 до размера очереди.
 * Кнопка подтверждения недоступна при невалидном значении.
 *
 * @param load Перемещаемая заявка.
 * @param maxPosition Размер очереди терминала — верхняя граница позиции.
 * @param onConfirm Колбэк с выбранной новой позицией.
 * @param onDismiss Колбэк закрытия диалога без изменений.
 */
@Composable
internal fun MoveLoadDialog(
    load: Load,
    maxPosition: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var numberText by rememberSaveable { mutableStateOf(load.queueNum?.toString() ?: "1") }
    val number = numberText.toIntOrNull()
    val isValid = number != null && number in 1..maxPosition
    val isError = numberText.isNotBlank() && !isValid

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        title = { Text("Переместить заявку №${load.id}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Smd)) {
                Text(
                    text = "Текущая позиция: ${load.queueNum ?: "—"}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = numberText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() }) numberText = input
                    },
                    label = { Text("Новая позиция (1–$maxPosition)") },
                    isError = isError,
                    supportingText = { if (isError) Text("Введите число от 1 до $maxPosition") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (isValid) number?.let(onConfirm) },
                    ),
                    singleLine = true,
                    shape = AppShape.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { number?.let(onConfirm) },
                enabled = isValid,
            ) { Text("Переместить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

/**
 * Диалог подтверждения удаления заявки.
 *
 * @param loadId Идентификатор заявки для отображения в тексте.
 * @param onConfirm Колбэк подтверждения удаления.
 * @param onDismiss Колбэк отказа от удаления.
 */
@Composable
internal fun ConfirmDeleteLoadDialog(
    loadId: Long,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Delete, contentDescription = null) },
        title = { Text("Удалить заявку №$loadId?") },
        text = { Text("Заявка будет удалена из очереди. Это действие нельзя отменить.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Удалить", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}