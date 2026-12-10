package com.example.myapplication.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.domain.model.DstPoint
import com.example.myapplication.presentation.viewmodel.DstPointListViewModel

/**
 * No-op заглушка отладочной панели для release-сборки.
 *
 * Реальная панель живёт в debug source set и вызывает internal-метод
 * debugInjectBuckets. Вызов из общего кода (main) требует объявления в обоих
 * вариантах сборки, иначе release не компилируется.
 *
 * Сигнатура обязана совпадать с debug-версией один в один.
 *
 * @param viewModel ViewModel экрана (не используется в release).
 * @param zones Загруженные точки выгрузки (не используются в release).
 * @param modifier Модификатор размещения (игнорируется).
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun DstPointDebugPanel(
    viewModel: DstPointListViewModel,
    zones: List<DstPoint>,
    modifier: Modifier = Modifier
) = Unit