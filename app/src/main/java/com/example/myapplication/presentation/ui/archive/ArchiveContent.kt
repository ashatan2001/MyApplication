package com.example.myapplication.presentation.ui.archive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.myapplication.presentation.util.AppFontSize
import com.example.myapplication.presentation.util.ArchiveScreenState
import com.example.myapplication.presentation.util.ComponentSize
import com.example.myapplication.presentation.util.Spacing

/**
 * Область вывода результата архива.
 *
 * Три взаимоисключающих состояния первичной загрузки: индикатор, текст ошибки
 * либо таблица с пагинацией. Если данные уже показаны, ошибка не затирает
 * таблицу, а выводится отдельной строкой-Snackbar с кнопкой сброса.
 *
 * @param state Текущее состояние экрана.
 * @param modifier Модификатор контейнера.
 * @param onPreviousPage Переход на предыдущую страницу.
 * @param onNextPage Переход на следующую страницу.
 * @param onClearError Сброс сообщения об ошибке.
 */
@Composable
internal fun ArchiveContent(
    state: ArchiveScreenState,
    modifier: Modifier = Modifier,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onClearError: () -> Unit,
) {
    Column(modifier = modifier) {
        if (state.isLoading && state.rows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(ComponentSize.ProgressLg))
            }
        } else if (state.error != null && state.rows.isEmpty()) {
            Text(
                text = state.error!!,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Spacing.Smd),
                fontSize = AppFontSize.Body,
            )
        } else {
            ArchiveTable(
                type = state.selectedType,
                rows = state.rows,
                isLoadingPage = state.isLoadingPage,
                currentPage = state.currentPage,
                totalPages = state.totalPages,
                onPreviousPage = onPreviousPage,
                onNextPage = onNextPage,
                modifier = Modifier.weight(1f),
            )
        }

        if (state.error != null && state.rows.isNotEmpty()) {
            Snackbar(
                modifier = Modifier.padding(top = Spacing.Xs),
                containerColor = MaterialTheme.colorScheme.errorContainer,
                action = {
                    TextButton(onClick = onClearError) {
                        Text("OK", fontSize = AppFontSize.Caption)
                    }
                },
            ) {
                Text(state.error!!, fontSize = AppFontSize.Caption)
            }
        }
    }
}