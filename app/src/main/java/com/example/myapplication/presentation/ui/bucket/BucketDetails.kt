package com.example.myapplication.presentation.ui.bucket

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import com.example.domain.model.Bucket
import com.example.myapplication.presentation.util.DateTimeFormatters
import com.example.myapplication.presentation.util.Spacing

/**
 * Детальная информация о телеге в раскрытом состоянии.
 *
 * Секции: местоположение, активные статусы, информация о заявке, временные отметки.
 *
 * @param bucket Модель бетоновозной телеги.
 * @param onLoadClick Колбэк клика по номеру активной заявки (открытие карточки заявки).
 */
@Composable
internal fun ExpandedBucketContent(
    bucket: Bucket,
    onLoadClick: (Long) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Smd)
    ) {
        Text(
            text = "Местоположение",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        InfoRow(label = "Текущий участок", value = bucket.zoneNumber.toString())
        InfoRow(label = "Участок назначения", value = bucket.dstZone.toString())

        HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.Xs))

        // Секция статусов с ограничением до MAX_DISPLAYED_STATUSES
        Text(
            text = "Статусы",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        if (bucket.statuses.isNotEmpty()) {
            val statusText = bucket.statuses.joinToString(", ") {
                bucketStatusLegendItem(it).title
            }
            InfoRow(label = "Активные статусы", value = statusText)
        } else {
            InfoRow(label = "Активные статусы", value = "Нет данных")
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.Xs))

        Text(
            text = "Информация о заявке",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        if (bucket.loadId != 0L) {
            LoadIdRow(
                loadId = bucket.loadId,
                onClick = { onLoadClick(bucket.loadId) }
            )
        } else {
            InfoRow(label = "Код заявки", value = "Нет активной заявки")
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.Xs))

        Text(
            text = "Временные отметки",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        InfoRow(
            label = "Приготовление смеси",
            value = bucket.loadDate?.format(DateTimeFormatters.dateTimeFormatter) ?: "—"
        )
        InfoRow(
            label = "Прибытие в точку разгрузки",
            value = bucket.arrivalDate?.format(DateTimeFormatters.dateTimeFormatter) ?: "—"
        )
        InfoRow(
            label = "Завершение разгрузки",
            value = bucket.departDate?.format(DateTimeFormatters.dateTimeFormatter) ?: "—"
        )
    }
}

/**
 * Строка с кликабельным номером активной заявки.
 *
 * @param loadId Код активной заявки на отгрузку.
 * @param onClick Колбэк клика по номеру заявки.
 */
@Composable
private fun LoadIdRow(
    loadId: Long,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Код заявки",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(Spacing.Sm))
        Text(
            text = loadId.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            textDecoration = TextDecoration.Underline,
            textAlign = TextAlign.End,
            modifier = Modifier
                .weight(1f)
                .clickable(onClickLabel = "Открыть карточку заявки", onClick = onClick)
                .padding(vertical = Spacing.Xs)
        )
    }
}

/**
 * Строка для отображения пары «метка-значение» в раскрытой карточке.
 *
 * @param label Название поля.
 * @param value Значение поля.
 */
@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(Spacing.Sm))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}