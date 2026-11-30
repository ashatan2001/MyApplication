package com.example.myapplication.presentation.ui.archive

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.example.myapplication.presentation.util.AppFontSize
import com.example.myapplication.presentation.util.IconSize
import com.example.myapplication.presentation.util.Spacing

/**
 * Компактная панель постраничной навигации: две кнопки-стрелки и счётчик страниц.
 *
 * Вместо текстовых кнопок — icon-only шевроны без фона и рамок; фактическая зона
 * нажатия остаётся не меньше 48 dp благодаря enforcement Material 3. Индикатор
 * загрузки не дублируется: страницу показывает оверлей таблицы, здесь кнопки
 * просто блокируются на время запроса.
 *
 * @param currentPage Номер текущей страницы.
 * @param totalPages Общее количество страниц.
 * @param isLoadingPage Флаг загрузки страницы (блокирует кнопки).
 * @param centered Режим центрированного расположения элементов.
 * @param onPreviousPage Переход на предыдущую страницу.
 * @param onNextPage Переход на следующую страницу.
 */
@Composable
internal fun PaginationRow(
    currentPage: Int,
    totalPages: Int,
    isLoadingPage: Boolean,
    centered: Boolean,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                vertical = Spacing.Xs,
                horizontal = if (centered) Spacing.Md else Spacing.Sm,
            ),
        horizontalArrangement = if (centered) {
            Arrangement.spacedBy(Spacing.Sm, Alignment.CenterHorizontally)
        } else {
            Arrangement.SpaceBetween
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageArrowButton(
            imageVector = Icons.Filled.ChevronLeft,
            contentDescription = "Предыдущая страница",
            enabled = !isLoadingPage && currentPage > 1,
            onClick = onPreviousPage,
        )
        Text(
            text = "$currentPage / $totalPages",
            fontSize = AppFontSize.Caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        PageArrowButton(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = "Следующая страница",
            enabled = !isLoadingPage && currentPage < totalPages,
            onClick = onNextPage,
        )
    }
}

/**
 * Компактная кнопка-стрелка пагинации без фона и рамки.
 *
 * Занимает минимум визуального места; зона нажатия обеспечивается стандартным
 * enforcement Material 3 для icon-кнопок (не меньше 48 dp).
 *
 * @param imageVector Вектор стрелки (шеврона).
 * @param contentDescription Описание действия для TalkBack.
 * @param enabled Доступность нажатия.
 * @param onClick Колбэк нажатия.
 */
@Composable
private fun PageArrowButton(
    imageVector: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            modifier = Modifier.size(IconSize.Md),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}