package com.example.myapplication.presentation.ui.bucket

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import com.example.domain.model.BucketStatus
import com.example.myapplication.presentation.util.*
import kotlinx.coroutines.launch

/**
 * Список бетоновозных телег с возможностью раскрытия деталей и автоматической прокруткой.
 *
 * @param buckets Список моделей телег (уже отфильтрованный).
 * @param actionsInProgress Коды телег с выполняющейся командой разгрузки:
 *                          их иконки управления блокируются до завершения команды.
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
 * Карточка бетоновозной телеги с цветной полосой-акцентом и тремя зонами.
 *
 * Слева направо: идентификация (имя + маршрут), статусы (заполненность + состояние),
 * контекстные действия разгрузки. Шеврон раскрытия всегда крайний справа.
 *
 * Полоса-акцент растягивается на всю высоту карточки (включая раскрытые детали):
 * внешний [Row] измеряется с [IntrinsicSize.Min], поэтому [Modifier.fillMaxHeight]
 * у полосы получает конечную высоту, а не падает в бесконечных ограничениях.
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
    // Единый источник цвета: тот же item, что используется в chip состояния и в легенде.
    val statusItem = bucketStatusLegendItem(bucket.primaryStatus)

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
        elevation = CardDefaults.cardElevation(defaultElevation = AppElevation.Card),
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            // Полоса-акцент: семантика приоритетного статуса (движение/разгрузка/нет связи/ремонт).
            Box(
                modifier =
                    Modifier
                        .width(ComponentSize.AccentStripeWidth)
                        .fillMaxHeight()
                        .background(statusItem.tint),
            )

            Column(modifier = Modifier.weight(1f)) {
                BucketHeader(
                    bucket = bucket,
                    isExpanded = isExpanded,
                    rotation = rotation,
                    isActionInProgress = isActionInProgress,
                    windowSize = rememberWindowSize(),
                    onToggleExpand = {
                        val willExpand = !isExpanded
                        isExpanded = willExpand
                        if (willExpand) {
                            onExpandRequest()
                        }
                    },
                    onOpenBucketClick = onOpenBucketClick,
                    onCloseBucketClick = onCloseBucketClick,
                )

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
}

/**
 * Шапка карточки телеги: зоны A (идентификация), B (статусы), C (действия) и шеврон.
 *
 * [WindowSize.COMPACT] — плотная цепочка: зона A забирает всё свободное место,
 * зоны B и C занимают ширину по контенту, подписи статусов скрыты.
 *
 * [WindowSize.MEDIUM] и [WindowSize.EXPANDED] — строка делится на две равные
 * половины (вес 1f каждая). Зона A занимает левую половину, зона B — первый
 * элемент правой, поэтому её левый край приходится ровно на 50% ширины строки:
 * горизонтальный padding шапки симметричен и середину не смещает.
 * Зазор между A и B задан end-padding'ом левой половины, а не Spacer'ом между
 * зонами — внешний Spacer сдвинул бы границу половин вправо.
 * Зона C и шеврон прижаты к правому краю правой половины.
 *
 * @param bucket Модель бетоновозной телеги.
 * @param isExpanded Раскрыта ли карточка (для подписи шеврона).
 * @param rotation Текущий угол поворота шеврона из анимации.
 * @param isActionInProgress true, пока для телеги выполняется команда разгрузки.
 * @param windowSize Текущий класс ширины окна.
 * @param onToggleExpand Колбэк переключения раскрытия карточки.
 * @param onOpenBucketClick Колбэк команды начала разгрузки телеги.
 * @param onCloseBucketClick Колбэк команды завершения разгрузки телеги.
 */
@Composable
private fun BucketHeader(
    bucket: Bucket,
    isExpanded: Boolean,
    rotation: Float,
    isActionInProgress: Boolean,
    windowSize: WindowSize,
    onToggleExpand: () -> Unit,
    onOpenBucketClick: (Int) -> Unit,
    onCloseBucketClick: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = if (isExpanded) "Свернуть" else "Развернуть",
                onClick = onToggleExpand,
            )
            .padding(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (windowSize == WindowSize.COMPACT) {
            // Телефон: прежнее поведение — A забирает свободное место, B и C по контенту.
            BucketIdentity(
                bucket = bucket,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(Spacing.Sm))
            BucketStatuses(bucket = bucket, showLabels = false)
            Spacer(modifier = Modifier.width(Spacing.Sm))
            BucketActions(
                bucket = bucket,
                isActionInProgress = isActionInProgress,
                showPanelLabel = false,
                onOpenBucketClick = onOpenBucketClick,
                onCloseBucketClick = onCloseBucketClick,
            )
            Spacer(modifier = Modifier.width(Spacing.Sm))
            ExpandChevron(isExpanded = isExpanded, rotation = rotation)
        } else {
            // Левая половина (0–50%): зона A. Зазор до B — внутри половины,
            // чтобы граница 50% оставалась нетронутой.
            BucketIdentity(
                bucket = bucket,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Spacing.Sm),
            )
            // Правая половина (50–100%): её левый край — ровно середина строки.
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Зона B стартует точно на 50%. Box с весом отдаёт ей всё
                // свободное место половины: длинный chip эллипсизируется,
                // но не выдавливает зону C и шеврон за край.
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BucketStatuses(bucket = bucket, showLabels = true)
                }
                BucketActions(
                    bucket = bucket,
                    isActionInProgress = isActionInProgress,
                    showPanelLabel = true,
                    onOpenBucketClick = onOpenBucketClick,
                    onCloseBucketClick = onCloseBucketClick,
                )
                Spacer(modifier = Modifier.width(Spacing.Sm))
                ExpandChevron(isExpanded = isExpanded, rotation = rotation)
            }
        }
    }
}

/**
 * Шеврон раскрытия карточки — единая точка входа в детали, всегда крайний справа.
 * Вынесен в отдельный composable, чтобы не дублировать его в compact- и wide-ветках.
 *
 * @param isExpanded Раскрыта ли карточка (для contentDescription).
 * @param rotation Текущий угол поворота из анимации.
 */
@Composable
private fun ExpandChevron(
    isExpanded: Boolean,
    rotation: Float,
) {
    Icon(
        imageVector = Icons.Filled.KeyboardArrowDown,
        contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
        modifier = Modifier
            .size(IconSize.Md)
            .rotate(rotation),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Зона C — контекстные действия разгрузки.
 *
 * Блок показывается целиком только при [Bucket.canControlUnloading]; отсутствие
 * блока не влияет на положение остальных зон, так как он живёт внутри своей колонки.
 *
 * @param bucket Модель бетоновозной телеги.
 * @param isActionInProgress true, пока выполняется команда разгрузки.
 * @param showPanelLabel Показывать ли подпись «Разгрузка» над иконками.
 * @param onOpenBucketClick Колбэк команды начала разгрузки телеги.
 * @param onCloseBucketClick Колбэк команды завершения разгрузки телеги.
 * @param modifier Модификатор контейнера зоны.
 */
@Composable
private fun BucketActions(
    bucket: Bucket,
    isActionInProgress: Boolean,
    showPanelLabel: Boolean,
    onOpenBucketClick: (Int) -> Unit,
    onCloseBucketClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (bucket.canControlUnloading) {
            UnloadingControls(
                enabled = !isActionInProgress,
                showLabel = showPanelLabel,
                onOpenClick = { onOpenBucketClick(bucket.id) },
                onCloseClick = { onCloseBucketClick(bucket.id) },
            )
            Spacer(modifier = Modifier.width(Spacing.Sm))
        }
    }
}

/**
 * Зона A — идентификация телеги.
 *
 * Имя крупно и жирно, под ним маршрут мелким серым. Когда текущий участок
 * совпадает с участком назначения, оба числа одинаковы — это визуально
 * читается как «телега на месте разгрузки».
 *
 * @param bucket Модель бетоновозной телеги.
 * @param modifier Модификатор контейнера зоны (обычно [Modifier.weight] из шапки).
 */
@Composable
private fun BucketIdentity(
    bucket: Bucket,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = bucket.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(Spacing.Xs))
        Text(
            text = "Участок ${bucket.zoneNumber} → Участок ${bucket.dstZone}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Зона B — статусы телеги.
 *
 * Заполненность показана иконкой телеги (filled зелёная / outlined серая),
 * состояние — chip с иконкой и, при достаточной ширине экрана, коротким текстом.
 *
 * @param bucket Модель бетоновозной телеги.
 * @param showLabels Показывать ли текстовую подпись состояния; на телефоне false.
 * @param modifier Модификатор контейнера зоны.
 */
@Composable
private fun BucketStatuses(
    bucket: Bucket,
    showLabels: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        IsFullIcon(isFull = bucket.isFull)
        BucketStatusChip(status = bucket.primaryStatus, showLabel = showLabels)
    }
}

/**
 * Chip приоритетного состояния телеги: иконка на тонированной подложке,
 * опционально с короткой подписью.
 *
 * Иконка, цвет и текст берутся из [bucketStatusLegendItem] — того же источника,
 * что использует полоса-акцент карточки и карточка-легенда.
 *
 * Когда подпись скрыта ([showLabel] = false), её текст переезжает в
 * contentDescription иконки: расшифровка остаётся доступной для TalkBack
 * и в карточке-легенде, а визуально chip занимает минимум места.
 *
 * @param status Приоритетный статус телеги.
 * @param showLabel Показывать ли текстовую подпись рядом с иконкой.
 * @param modifier Модификатор контейнера chip.
 */
@Composable
private fun BucketStatusChip(
    status: BucketStatus,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
) {
    val item = bucketStatusLegendItem(status = status)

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
                // Без видимой подписи иконка становится смысловой, а не декоративной.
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
 * Иконка, отображающая флаг загруженности телеги.
 *
 * Визуальные параметры берутся из [bucketFullnessLegendItem]: заполненная телега —
 * filled-иконка зелёного цвета, пустая — outlined серая.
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
 * Зона C — контекстный блок управления разгрузкой на собственной тонированной плашке.
 *
 * Подпись «Разгрузка» сверху (если [showLabel] = true), под ней строка из двух иконок:
 * LockOpen — начать разгрузку, Lock — завершить. На телефоне подпись скрывается,
 * плашка с иконками остаётся — обособление действий от статусов сохраняется.
 *
 * Пока команда выполняется ([enabled] = false), обе иконки гаснут и не кликаются —
 * защита от повторной отправки двойным тапом.
 *
 * @param enabled true, если команды разрешены (нет выполняющейся команды для телеги).
 * @param showLabel Показывать ли подпись «Разгрузка» над иконками.
 * @param onOpenClick Колбэк клика по иконке начала разгрузки.
 * @param onCloseClick Колбэк клика по иконке завершения разгрузки.
 * @param modifier Модификатор контейнера блока.
 */
@Composable
private fun UnloadingControls(
    enabled: Boolean,
    showLabel: Boolean,
    onOpenClick: () -> Unit,
    onCloseClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val disabledTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = AppAlpha.DisabledContent)

    Surface(
        modifier = modifier,
        shape = AppShape.Medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = AppAlpha.PanelContainer),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        ) {
            if (showLabel) {
                Text(
                    text = "Разгрузка",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                UnloadingActionIcon(
                    imageVector = Icons.Filled.LockOpen,
                    contentDescription = "Начать разгрузку",
                    tint = if (enabled) StatusColors.Green else disabledTint,
                    enabled = enabled,
                    onClick = onOpenClick,
                )
                UnloadingActionIcon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Завершить разгрузку",
                    tint = if (enabled) StatusColors.Red else disabledTint,
                    enabled = enabled,
                    onClick = onCloseClick,
                )
            }
        }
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
        modifier =
            Modifier
                .size(IconSize.Md)
                .then(
                    if (enabled) {
                        Modifier.clickable(onClickLabel = contentDescription, onClick = onClick)
                    } else {
                        Modifier
                    },
                ),
    )
}
