package com.example.myapplication.presentation.ui.bucket

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Help
import androidx.compose.material.icons.filled.BackHand
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.outlined.Schedule
import com.example.domain.model.BucketStatus
import com.example.myapplication.presentation.icon.AppIcons
import com.example.myapplication.presentation.icon.Bucket.Bucket
import com.example.myapplication.presentation.icon.SignalDisconnected
import com.example.myapplication.presentation.icon.UnloadBucket.UnloadBucket
import com.example.myapplication.presentation.ui.StatusLegendItem
import com.example.myapplication.presentation.ui.StatusLegendSection
import com.example.myapplication.presentation.util.StatusColors

/**
 * Возвращает визуальное обозначение статуса бетоновозной телеги.
 *
 * null трактуется как [BucketStatus.UNKNOWN].
 *
 * @param status Статус телеги или null, если статус не получен.
 * @return Элемент легенды с иконкой, цветом, подписью и описанием.
 */
fun bucketStatusLegendItem(status: BucketStatus?): StatusLegendItem = when (status) {
    BucketStatus.WAITING_FOR_LOADING -> StatusLegendItem(
        icon = Icons.Outlined.Schedule,
        tint = StatusColors.Orange,
        title = "Ожидает загрузки",
        description = "Телега остановлена под смесителем в ожидании загрузки."
    )
    BucketStatus.MOVING -> StatusLegendItem(
        icon = Icons.Filled.FastForward,
        tint = StatusColors.Blue,
        title = "В движении",
        description = "Телега движется по маршруту."
    )
    BucketStatus.STOPPED_AT_POINT -> StatusLegendItem(
        icon = Icons.Filled.Pause,
        tint = StatusColors.Gray,
        title = "Остановлена",
        description = "Телега остановлена и зафиксирована в произвольной точке."
    )
    BucketStatus.UNLOADING -> StatusLegendItem(
        icon = AppIcons.Outlined.UnloadBucket,
        tint = StatusColors.Green,
        title = "Разгрузка",
        description = "Идёт разгрузка телеги в точке назначения."
    )
    BucketStatus.DISCONNECTED -> StatusLegendItem(
        icon = AppIcons.Outlined.SignalDisconnected,
        tint = StatusColors.Red,
        title = "Нет связи",
        description = "Телега отключена: связь с ней потеряна."
    )
    BucketStatus.UNDER_REPAIR -> StatusLegendItem(
        icon = Icons.Filled.Construction,
        tint = StatusColors.Brown,
        title = "Ремонт",
        description = "Телега находится на ремонте."
    )
    BucketStatus.MANUAL_CONTROL -> StatusLegendItem(
        icon = Icons.Filled.BackHand,
        tint = StatusColors.Purple,
        title = "Ручное управление",
        description = "Телега находится на ручном управлении."
    )
    BucketStatus.UNKNOWN, null -> StatusLegendItem(
        icon = Icons.AutoMirrored.Outlined.Help,
        tint = StatusColors.LightGray,
        title = "Неизвестный статус",
        description = "Статус не распознан или данные от сервера некорректны."
    )
}

/**
 * Возвращает визуальное обозначение флага загруженности телеги.
 *
 * @param isFull true — телега загружена, false — пуста.
 * @return Элемент легенды с иконкой, цветом, подписью и описанием.
 */
fun bucketFullnessLegendItem(isFull: Boolean): StatusLegendItem = if (isFull) {
    StatusLegendItem(
        icon = AppIcons.Filled.Bucket,
        tint = StatusColors.Green,
        title = "Загружена",
        description = "Телега загружена."
    )
} else {
    StatusLegendItem(
        icon = AppIcons.Outlined.Bucket,
        tint = StatusColors.Gray,
        title = "Пуста",
        description = "Телега пуста."
    )
}

/**
 * Собирает секции легенды для экрана бетоновозных телег.
 *
 * Порядок статусов соответствует порядку объявления в [BucketStatus].
 *
 * @return Секции «Загруженность телеги» и «Статус телеги».
 */
fun bucketStatusLegendSections(): List<StatusLegendSection> = listOf(
    StatusLegendSection(
        title = "Загруженность телеги",
        items = listOf(
            bucketFullnessLegendItem(isFull = true),
            bucketFullnessLegendItem(isFull = false)
        )
    ),
    StatusLegendSection(
        title = "Статус телеги",
        items = BucketStatus.entries.map { bucketStatusLegendItem(it) }
    )
)