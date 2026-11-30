package com.example.myapplication.presentation.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.example.myapplication.presentation.util.IconSize
import com.example.myapplication.presentation.util.Spacing

/**
 * Элемент легенды статусов: визуальное обозначение и его расшифровка.
 *
 * Единый источник правды: одни и те же данные используются и для иконок
 * в списках (BucketStatusIcon, StatusIcon), и для карточки-легенды,
 * поэтому расшифровка гарантированно соответствует отображаемым иконкам.
 *
 * Конкретные маппинги статусов вынесены в отдельные файлы:
 * телеги — BucketLegend.kt, заявки — LoadLegend.kt.
 *
 * @property icon Векторная иконка статуса.
 * @property tint Цвет иконки из семантической палитры StatusColors.
 * @property title Краткая человекочитаемая подпись (для списка и TalkBack).
 * @property description Развёрнутое описание значения статуса для легенды.
 */
data class StatusLegendItem(
    val icon: ImageVector,
    val tint: Color,
    val title: String,
    val description: String
)

/**
 * Тематическая секция легенды (например, «Загруженность» и «Статус телеги»).
 *
 * @property title Заголовок секции.
 * @property items Элементы легенды в порядке отображения.
 */
data class StatusLegendSection(
    val title: String,
    val items: List<StatusLegendItem>
)

/**
 * Кнопка открытия карточки с расшифровкой иконок статусов.
 *
 * Единый вид триггера на экранах телег и очереди: текстовая кнопка
 * с инлайн-иконкой информации (паттерн текстовых кнопок проекта).
 *
 * @param onClick Колбэк нажатия (открытие легенды).
 * @param modifier Модификатор кнопки.
 */
@Composable
fun StatusLegendButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TextButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = "Обозначения статусов",
            modifier = Modifier.size(IconSize.Inline)
        )
    }
}

/**
 * Карточка-легенда с расшифровкой иконок статусов в модальном диалоге.
 *
 * Оформлена по паттерну [com.example.myapplication.presentation.ui.load.LoadCardDialog]: Material 3 [AlertDialog]
 * с кнопкой «Закрыть». Содержимое прокручивается, поэтому легенда
 * полностью доступна и на маленьких экранах. Секции разделены
 * горизонтальными разделителями, стиль заголовков секций совпадает
 * с заголовками раскрытых карточек списков.
 *
 * @param title Заголовок карточки (зависит от экрана).
 * @param sections Секции легенды с элементами-расшифровками.
 * @param onDismiss Колбэк закрытия карточки.
 */
@Composable
fun StatusLegendDialog(
    title: String,
    sections: List<StatusLegendSection>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.Smd)
            ) {
                sections.forEachIndexed { index, section ->
                    if (index > 0) {
                        HorizontalDivider()
                    }
                    StatusLegendSectionContent(section = section)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}

/**
 * Секция легенды: заголовок и столбец строк-расшифровок.
 *
 * @param section Секция легенды для отображения.
 */
@Composable
private fun StatusLegendSectionContent(section: StatusLegendSection) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Text(
            text = section.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        section.items.forEach { item ->
            StatusLegendRow(item = item)
        }
    }
}

/**
 * Строка легенды: иконка статуса слева, подпись и описание справа.
 *
 * Иконка декоративная (contentDescription = null): её смысл полностью
 * дублируется текстовой подписью рядом, чтобы TalkBack не зачитывал одно
 * и то же дважды. Размер иконки совпадает с размером иконок в списках.
 *
 * @param item Элемент легенды для отображения.
 */
@Composable
private fun StatusLegendRow(item: StatusLegendItem) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = item.tint,
            modifier = Modifier.size(IconSize.Md)
        )
        Spacer(modifier = Modifier.width(Spacing.Smd))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}