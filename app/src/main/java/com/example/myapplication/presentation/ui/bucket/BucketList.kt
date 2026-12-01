package com.example.myapplication.presentation.ui.bucket

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.domain.model.Bucket
import com.example.myapplication.presentation.util.AppElevation
import com.example.myapplication.presentation.util.IconSize
import com.example.myapplication.presentation.util.Spacing
import kotlinx.coroutines.launch

/** Прозрачность заблокированных иконок управления (стандарт Material для disabled-состояния). */
private const val DISABLED_ICON_ALPHA = 0.38f

/**
 * Список бетоновозных телег с возможностью раскрытия деталей и автоматической прокруткой.
 *
 * @param buckets Список моделей телег (уже отфильтрованный).
 * @param actionsInProgress Коды телег с выполняющейся командой разгрузки:
 *   их иконки управления блокируются до завершения команды.
 * @param onLoadClick Колбэк клика по номеру заявки (открытие карточки заявки).
 * @param onOpenBucketClick Колбэк команды начала разгрузки телеги.
 * @param onCloseBucketClick Колбэк команды завершения разгрузки телеги.
 */
@Composable
internal fun BucketList(
    buckets: List<Bucket>,
    actionsInProgress: Set<Int>,
    onLoadClick: (Long) -> Unit,
    onOpenBucketClick: (Int) -> Unit,
    onCloseBucketClick: (Int) -> Unit,
) {
    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LazyColumn(
        state = lazyListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = Spacing.Sm),
    ) {
        itemsIndexed(buckets, key = { _, bucket -> bucket.id }) { index, bucket ->
            BucketItem(
                bucket = bucket,
                isActionInProgress = bucket.id in actionsInProgress,
                onLoadClick = onLoadClick,
                onOpenBucketClick = onOpenBucketClick,
                onCloseBucketClick = onCloseBucketClick,
                onExpandRequest = {
                    coroutineScope.launch {
                        lazyListState.animateScrollToItem(index)
                    }
                },
            )
        }
    }
}

/**
 * Элемент списка бетоновозной телеги.
 *
 * В закрытом состоянии отображает имя, блок управления разгрузкой (только для
 * телег, удовлетворяющих [Bucket.canControlUnloading]), флаг загруженности
 * и приоритетный статус. В раскрытом — детальную информацию.
 *
 * @param bucket Модель бетоновозной телеги.
 * @param isActionInProgress true, пока для телеги выполняется команда разгрузки:
 *   иконки управления блокируются от повторных нажатий.
 * @param onLoadClick Колбэк клика по номеру заявки (открытие карточки заявки).
 * @param onOpenBucketClick Колбэк команды начала разгрузки телеги.
 * @param onCloseBucketClick Колбэк команды завершения разгрузки телеги.
 * @param onExpandRequest Колбэк, вызываемый при раскрытии элемента для инициирования прокрутки.
 */
@Composable
private fun BucketItem(
    bucket: Bucket,
    isActionInProgress: Boolean,
    onLoadClick: (Long) -> Unit,
    onOpenBucketClick: (Int) -> Unit,
    onCloseBucketClick: (Int) -> Unit,
    onExpandRequest: () -> Unit,
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "arrow_rotation",
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
        elevation = CardDefaults.cardElevation(defaultElevation = AppElevation.Card),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val willExpand = !isExpanded
                        isExpanded = willExpand
                        if (willExpand) {
                            onExpandRequest()
                        }
                    }
                    .padding(Spacing.Md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bucket.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IsFullIcon(isFull = bucket.isFull)
                Spacer(modifier = Modifier.width(Spacing.Md))
                // Для иконки статуса используем приоритетный статус из множества —
                // он определяет, какая иконка/цвет будут показаны в списке.
                BucketStatusIcon(status = bucket.primaryStatus)

                // Блок «Разгрузка» показывается только телеге, которая остановлена,
                // стоит в своей точке разгрузки и загружена. Отступ-разделитель
                // рисуется вместе с блоком, чтобы у остальных телег не было пустой дыры.
                if (bucket.canControlUnloading) {
                    UnloadingControls(
                        enabled = !isActionInProgress,
                        onOpenClick = { onOpenBucketClick(bucket.id) },
                        onCloseClick = { onCloseBucketClick(bucket.id) },
                    )
                    Spacer(modifier = Modifier.width(Spacing.Lg))
                }

                Spacer(modifier = Modifier.width(Spacing.Sm))
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                    modifier = Modifier
                        .size(IconSize.Md)
                        .rotate(rotation),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (isExpanded) {
                HorizontalDivider()
                ExpandedBucketContent(
                    bucket = bucket,
                    onLoadClick = onLoadClick,
                )
            }
        }
    }
}

/**
 * Иконка, отображающая флаг загруженности телеги.
 *
 * Визуальные параметры берутся из [bucketFullnessLegendItem] — единого
 * источника для иконок списка и карточки-легенды.
 *
 * @param isFull true, если телега загружена, false — если пуста.
 */
@Composable
private fun IsFullIcon(isFull: Boolean) {
    val item = bucketFullnessLegendItem(isFull = isFull)

    Icon(
        imageVector = item.icon,
        contentDescription = item.title,
        tint = item.tint,
        modifier = Modifier.size(IconSize.Md),
    )
}

/**
 * Блок управления разгрузкой телеги: подпись «Разгрузка» над строкой из двух иконок.
 *
 * Обе иконки живут в одной строке ([Row]) под общей подписью:
 * LockOpen — начать разгрузку, Lock — завершить.
 * Пока команда выполняется ([enabled] = false), обе иконки гаснут и не кликаются —
 * защита от повторной отправки двойным тапом; подпись остаётся видимой.
 *
 * @param enabled true, если команды разрешены (нет выполняющейся команды для телеги).
 * @param onOpenClick Колбэк клика по иконке начала разгрузки.
 * @param onCloseClick Колбэк клика по иконке завершения разгрузки.
 * @param modifier Модификатор контейнера блока.
 */
@Composable
private fun UnloadingControls(
    enabled: Boolean,
    onOpenClick: () -> Unit,
    onCloseClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val disabledTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DISABLED_ICON_ALPHA)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        UnloadingActionIcon(
            imageVector = Icons.Default.LockOpen,
            contentDescription = "Начать разгрузку",
            tint = if (enabled) MaterialTheme.colorScheme.primary else disabledTint,
            enabled = enabled,
            onClick = onOpenClick,
        )
        UnloadingActionIcon(
            imageVector = Icons.Default.Lock,
            contentDescription = "Завершить разгрузку",
            tint = if (enabled) MaterialTheme.colorScheme.error else disabledTint,
            enabled = enabled,
            onClick = onCloseClick,
        )
    }
}

/**
 * Одна иконка-действие управления разгрузкой.
 *
 * В заблокированном состоянии кликабельность снимается полностью (а не просто
 * гаснет цвет), поэтому повторный тап не доходит до ViewModel.
 *
 * @param imageVector Вектор иконки действия.
 * @param contentDescription Описание действия для TalkBack и onClickLabel.
 * @param tint Цвет иконки (semantic-цвет действия либо приглушённый disabled).
 * @param enabled Доступность нажатия.
 * @param onClick Колбэк нажатия.
 */
@Composable
private fun UnloadingActionIcon(
    imageVector: ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier
            .size(IconSize.Md)
            .then(
                if (enabled) {
                    Modifier.clickable(onClickLabel = contentDescription, onClick = onClick)
                } else {
                    Modifier
                }
            ),
    )
}