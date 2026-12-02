package com.example.myapplication.presentation.ui.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.domain.model.Load
import com.example.domain.model.LoadStatus
import com.example.myapplication.presentation.ui.load.loadStatusLegendItem
import com.example.myapplication.presentation.util.*

/**
 * Строка заявки: полоса-акцент по статусу, идентификация, количество,
 * chip состояния и плашка действий.
 *
 * Действия вызываются видимой кнопкой «⋮» или тапом по строке; long-press
 * с виброоткликом сохранён как дополнительный ярлык. Во время операции строка
 * переводится в disabled-состояние штатно (через enabled), что корректно
 * озвучивается сервисами accessibility.
 *
 * @param load Модель заявки.
 * @param canMove Доступно ли перемещение (в очереди терминала больше одной заявки).
 * @param actionsEnabled Разрешены ли действия с заявкой.
 * @param showStatusLabel Показывать ли текстовую подпись chip; на телефоне false.
 * @param onEdit Колбэк открытия диалога изменения заявки.
 * @param onMove Колбэк открытия диалога перемещения.
 * @param onDelete Колбэк открытия диалога подтверждения удаления.
 */
@Composable
internal fun LoadRow(
    load: Load,
    canMove: Boolean,
    actionsEnabled: Boolean,
    showStatusLabel: Boolean,
    onEdit: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
) {
    var showMenu by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val item = loadStatusLegendItem(status = load.status)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .combinedClickable(
                enabled = actionsEnabled,
                onClick = { showMenu = true },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showMenu = true
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .width(ComponentSize.AccentStripeWidth)
                .fillMaxHeight()
                .background(item.tint),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = Spacing.Sm, vertical = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Позиция в очереди — компактный бейдж.
            Surface(
                shape = AppShape.Small,
                color = MaterialTheme.colorScheme.primary.copy(alpha = AppAlpha.TonalContainer),
                contentColor = MaterialTheme.colorScheme.primary,
            ) {
                Text(
                    text = load.queueNum?.toString() ?: "—",
                    modifier = Modifier.padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.width(Spacing.Sm))
            // Зона A — идентификация заявки.
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = load.product?.name ?: "Без наименования",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(Spacing.Xs))
                Text(
                    text = "Заявка №${load.id} · ${load.quality} ${load.terminal?.measure ?: ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(Spacing.Sm))
            // Зона B — состояние заявки.
            QueueStatusChip(status = load.status, showLabel = showStatusLabel)
            Spacer(modifier = Modifier.width(Spacing.Sm))
            // Зона C — действия на обособленной плашке.
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    enabled = actionsEnabled,
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Действия с заявкой №${load.id}",
                        modifier = Modifier.size(IconSize.Md),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Изменить") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        enabled = actionsEnabled,
                        onClick = {
                            showMenu = false
                            onEdit()
                        },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Переместить в очереди") },
                        leadingIcon = { Icon(Icons.Default.SwapVert, contentDescription = null) },
                        enabled = actionsEnabled && canMove,
                        onClick = {
                            showMenu = false
                            onMove()
                        },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Удалить", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        enabled = actionsEnabled,
                        onClick = {
                            showMenu = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

/**
 * Chip статуса заявки: иконка на тонированной подложке, опционально с подписью.
 *
 * Иконка, цвет и текст берутся из [loadStatusLegendItem] — того же источника,
 * что использует полоса-акцент и карточка-легенда. Когда подпись скрыта,
 * её текст переезжает в contentDescription иконки.
 *
 * @param status Статус заявки.
 * @param showLabel Показывать ли текстовую подпись рядом с иконкой.
 * @param modifier Модификатор контейнера chip.
 */
@Composable
private fun QueueStatusChip(
    status: LoadStatus,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
) {
    val item = loadStatusLegendItem(status = status)
    Surface(
        modifier = modifier,
        shape = AppShape.Medium,
        color = item.tint.copy(alpha = AppAlpha.TonalContainer),
        contentColor = item.tint,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xsm),
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = if (showLabel) null else item.title,
                modifier = Modifier.size(IconSize.Inline),
            )
            if (showLabel) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Визуальное обозначение статуса заявки для карточки заявки (LoadCardDialog).
 *
 * Иконка, цвет и подпись берутся из [loadStatusLegendItem] — единого источника
 * для иконок списка и карточки-легенды. contentDescription — человекочитаемая
 * подпись статуса, чтобы TalkBack озвучивал «В очереди», а не «IN_QUEUE».
 *
 * Публичная функция: используется за пределами файлов очереди.
 *
 * @param status Статус заявки ([LoadStatus]).
 */
@Composable
fun StatusIcon(status: LoadStatus) {
    val item = loadStatusLegendItem(status = status)
    Icon(
        imageVector = item.icon,
        contentDescription = item.title,
        tint = item.tint,
        modifier = Modifier.size(IconSize.Md),
    )
}