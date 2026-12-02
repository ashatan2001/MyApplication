package com.example.myapplication.presentation.ui.bucket

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.domain.model.Bucket
import com.example.domain.model.BucketStatus
import com.example.myapplication.presentation.util.IconSize
import com.example.myapplication.presentation.util.Spacing

/**
 * Варианты фильтрации по заполненности телеги.
 *
 * @property title Подпись варианта для FilterChip в диалоге фильтров.
 */
enum class FullnessFilter(val title: String) {
    /** Фильтр выключен: показываются и загруженные, и пустые телеги. */
    ALL("Любая"),

    /** Только загруженные телеги. */
    FULL("Загружена"),

    /** Только пустые телеги. */
    EMPTY("Пуста")
}

/**
 * Состояние фильтров экрана телег.
 *
 * Фильтры применяются локально к уже загруженному списку ([apply]),
 * поэтому не влияют на сетевой опрос и сохраняют позицию скролла
 * и раскрытые карточки.
 *
 * Семантика фильтра по статусам — «показать выбранное», а не «скрыть лишнее»:
 * пустой набор [selectedStatuses] означает «фильтр выключен, показываются все телеги»,
 * непустой — в список попадают только телеги, у которых есть хотя бы один
 * из выбранных статусов.
 *
 * @property selectedStatuses Набор статусов, по которым сужается список;
 * пустой набор — фильтрация по статусам не выполняется.
 * @property fullnessFilter Фильтр по заполненности.
 * @property hideUnderRepair Флаг принудительного скрытия телег на ремонте
 * (работает независимо от [selectedStatuses]).
 */
data class BucketFilterState(
    val selectedStatuses: Set<BucketStatus> = emptySet(),
    val fullnessFilter: FullnessFilter = FullnessFilter.ALL,
    val hideUnderRepair: Boolean = false
) {

    /**
     * true, если все параметры фильтра равны дефолтным.
     * Используется для подсветки кнопки «Фильтр» при активных фильтрах.
     */
    val isDefault: Boolean
        get() = selectedStatuses.isEmpty() &&
                fullnessFilter == FullnessFilter.ALL &&
                !hideUnderRepair

    /**
     * Применяет фильтры к списку телег.
     *
     * Логика по статусам: если [selectedStatuses] пуст, ограничение не применяется
     * и проходят все телеги; иначе телега попадает в выборку, только если хотя бы один
     * из её активных статусов присутствует в [selectedStatuses] (OR-логика по выбранным
     * статусам). Это соответствует семантике битовой маски — пользователь видит все
     * телеги, обладающие интересующим его свойством.
     *
     * Фильтр «Скрывать ремонт» имеет приоритет и работает независимо от [selectedStatuses].
     *
     * @param buckets Полный список телег.
     * @return Отфильтрованный список.
     */
    fun apply(buckets: List<Bucket>): List<Bucket> = buckets.filter { bucket ->
        val statusMatch = selectedStatuses.isEmpty() ||
                bucket.statuses.any { it in selectedStatuses }
        val fullnessMatch = when (fullnessFilter) {
            FullnessFilter.ALL -> true
            FullnessFilter.FULL -> bucket.isFull
            FullnessFilter.EMPTY -> !bucket.isFull
        }
        val repairMatch = !(hideUnderRepair && bucket.hasStatus(BucketStatus.UNDER_REPAIR))
        statusMatch && fullnessMatch && repairMatch
    }

    companion object {
        /** Все статусы, доступные для выбора в фильтре (UNKNOWN не выбирается). */
        val ALL_STATUSES: Set<BucketStatus> =
            BucketStatus.entries.filter { it != BucketStatus.UNKNOWN }.toSet()

        /**
         * Дефолтное состояние: статусы не выбраны (показываются все телеги),
         * заполненность любая, ремонт не скрывается.
         */
        val Default: BucketFilterState = BucketFilterState()
    }
}

/**
 * Saver для сохранения состояния фильтров при смене конфигурации и смерти процесса.
 * Сериализует enum-значения как строки, чтобы не зависеть от порядка ordinal.
 * Пустой набор статусов сохраняется как есть: он означает «фильтр выключен».
 *
 * Миграция со старой модели: ранее дефолтом был полный набор статусов
 * («выбраны все»), теперь это пустой набор. Если из Bundle приходит набор,
 * равный [BucketFilterState.ALL_STATUSES], он схлопывается в пустой —
 * результат фильтрации тот же, а кнопка «Фильтр» не подсвечивается как активная.
 *
 * Восстановление построено на безопасных приведениях (`as?` со звёздной проекцией):
 * данные приходят из Bundle и могут быть повреждены или иметь формат прежней версии
 * приложения. В этом случае параметр откатывается к дефолту вместо ClassCastException.
 *
 * @see BucketFilterState.Default
 */
internal val BucketFilterStateSaver: Saver<BucketFilterState, Any> = Saver(
    save = { state ->
        listOf(
            state.selectedStatuses.map { it.name },
            state.fullnessFilter.name,
            state.hideUnderRepair
        )
    },
    restore = { saved ->
        // Список верхнего уровня: не List — значит данные не распознаны, всё уйдёт в дефолт.
        val list = saved as? List<*>

        // Статусы: сверяем имена напрямую с Any? — приведение к String не нужно.
        // Полный набор — наследие старой модели «все выбраны» — нормализуем в пустой.
        val statuses = (list?.getOrNull(0) as? List<*>)
            ?.mapNotNull { name -> BucketStatus.entries.find { it.name == name } }
            ?.toSet()
            ?.let { if (it == BucketFilterState.ALL_STATUSES) emptySet() else it }
            ?: emptySet()

        val fullness = FullnessFilter.entries.find { it.name == list?.getOrNull(1) }
            ?: FullnessFilter.ALL

        val hideRepair = list?.getOrNull(2) as? Boolean ?: false

        BucketFilterState(
            selectedStatuses = statuses,
            fullnessFilter = fullness,
            hideUnderRepair = hideRepair
        )
    }
)

/**
 * Кнопка открытия карточки фильтров.
 * При наличии активных фильтров (отличных от дефолтных) иконка и текст
 * окрашиваются в primary-цвет, чтобы пользователь видел, что список отфильтрован.
 *
 * @param onClick Колбэк открытия диалога фильтров.
 * @param isActive true, если хотя бы один параметр фильтра отличается от дефолтного.
 * @param modifier Модификатор кнопки.
 */
@Composable
internal fun BucketFilterButton(
    onClick: () -> Unit,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val tint = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    TextButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = Icons.Default.FilterAlt,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(IconSize.Inline)
        )
        Spacer(modifier = Modifier.width(Spacing.Xsm))
        Text(text = "Фильтр", color = tint)
    }
}

/**
 * Карточка-диалог настройки фильтров списка телег.
 * Содержит три секции:
 * 1. Заполненность — single-select через FilterChip.
 * 2. Скрытие телег на ремонте — переключатель Switch.
 * 3. Статусы — мультивыбор FilterChip с иконками и цветами из легенды:
 *    выбранные статусы сужают список до телег, у которых есть хотя бы один из них;
 *    если не выбран ни один — показываются все телеги.
 * Сброс возвращает состояние к дефолтному (статусы не выбраны, заполненность любая,
 * ремонт не скрывается). Изменения применяются мгновенно, кнопка «Применить» просто
 * закрывает диалог.
 *
 * @param state Текущее состояние фильтров.
 * @param onStateChange Колбэк обновления состояния.
 * @param onReset Колбэк сброса фильтров в дефолтное состояние.
 * @param onDismiss Колбэк закрытия диалога.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BucketFilterDialog(
    state: BucketFilterState,
    onStateChange: (BucketFilterState) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Фильтры списка телег") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.Md)
            ) {
                // 1. Заполненность
                Text(
                    text = "Заполненность",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Xs)
                ) {
                    FullnessFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = state.fullnessFilter == filter,
                            onClick = { onStateChange(state.copy(fullnessFilter = filter)) },
                            label = { Text(filter.title) }
                        )
                    }
                }

                HorizontalDivider()

                // 2. Скрытие ремонта
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Скрывать телеги на ремонте",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = state.hideUnderRepair,
                        onCheckedChange = { onStateChange(state.copy(hideUnderRepair = it)) }
                    )
                }

                HorizontalDivider()

                // 3. Статусы (UNKNOWN не предлагается к выбору): выбор сужает список
                // до телег с выбранными статусами, пустой выбор показывает все телеги.
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                    Text(
                        text = "Статусы",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (state.selectedStatuses.isEmpty()) {
                            "Ничего не выбрано — показываются все телеги"
                        } else {
                            "Показываются телеги с выбранными статусами"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                        verticalArrangement = Arrangement.spacedBy(Spacing.Xs)
                    ) {
                        BucketFilterState.ALL_STATUSES.forEach { status ->
                            val item = bucketStatusLegendItem(status)
                            FilterChip(
                                selected = status in state.selectedStatuses,
                                onClick = {
                                    val newStatuses = if (status in state.selectedStatuses) {
                                        state.selectedStatuses - status
                                    } else {
                                        state.selectedStatuses + status
                                    }
                                    onStateChange(state.copy(selectedStatuses = newStatuses))
                                },
                                label = { Text(item.title) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = item.tint,
                                        modifier = Modifier.size(IconSize.Sm)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Применить") }
        },
        dismissButton = {
            TextButton(onClick = onReset) { Text("Сбросить") }
        }
    )
}