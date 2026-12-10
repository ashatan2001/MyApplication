package com.example.myapplication.presentation.ui.load

import com.example.domain.model.LoadStatus
import com.example.myapplication.presentation.icon.AppIcons
import com.example.myapplication.presentation.ui.StatusLegendItem
import com.example.myapplication.presentation.ui.StatusLegendSection
import com.example.myapplication.presentation.util.StatusColors

/**
 * Возвращает визуальное обозначение статуса заявки на отгрузку.
 *
 * Иконки, цвета и подписи полностью соответствуют историческому
 * маппингу `StatusIcon` на экране очереди.
 *
 * @param status Статус заявки ([LoadStatus]).
 * @return Элемент легенды с иконкой, цветом, подписью и описанием.
 */
fun loadStatusLegendItem(status: LoadStatus): StatusLegendItem = when (status) {
    LoadStatus.IN_QUEUE -> StatusLegendItem(
        icon = AppIcons.Default.Schedule,
        tint = StatusColors.Orange,
        title = "В очереди",
        description = "Заявка ожидает отгрузки в очереди терминала."
    )
    LoadStatus.COMPLETED -> StatusLegendItem(
        icon = AppIcons.Default.CheckCircle,
        tint = StatusColors.Green,
        title = "Выполнена",
        description = "Заявка выполнена."
    )
    LoadStatus.DEFECT -> StatusLegendItem(
        icon = AppIcons.Default.Error,
        tint = StatusColors.Red,
        title = "Брак",
        description = "Заявка признана браком."
    )
    LoadStatus.CANCELLED -> StatusLegendItem(
        icon = AppIcons.Default.Cancel,
        tint = StatusColors.Gray,
        title = "Отменена",
        description = "Заявка аннулирована и не будет выполнена."
    )
    LoadStatus.WEIGHED -> StatusLegendItem(
        icon = AppIcons.Default.Scale,
        tint = StatusColors.Green,
        title = "Взвешена",
        description = "Заявка выполнена и проведено взвешивание."
    )
    LoadStatus.ARCHIVED -> StatusLegendItem(
        icon = AppIcons.Default.Archive,
        tint = StatusColors.Purple,
        title = "В архиве",
        description = "Заявка отправлена в архив вручную."
    )
    LoadStatus.LOADING -> StatusLegendItem(
        icon = AppIcons.Default.LocalShipping,
        tint = StatusColors.Blue,
        title = "Под загрузкой",
        description = "Машина находится под загрузкой."
    )
    LoadStatus.UNKNOWN -> StatusLegendItem(
        icon = AppIcons.Default.Help,
        tint = StatusColors.LightGray,
        title = "Неизвестный статус",
        description = "Статус не распознан: некорректные данные от сервера."
    )
}

/**
 * Собирает секции легенды для экрана очереди заявок.
 *
 * Порядок статусов соответствует порядку объявления в [LoadStatus].
 *
 * @return Единственная секция «Статус заявки».
 */
fun loadStatusLegendSections(): List<StatusLegendSection> = listOf(
    StatusLegendSection(
        title = "Статус заявки",
        items = LoadStatus.entries.map { loadStatusLegendItem(it) }
    )
)