package com.example.myapplication.presentation.ui.bucket

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.domain.model.BucketStatus
import com.example.myapplication.presentation.util.IconSize

/**
 * Визуальное обозначение статуса бетоновозной телеги.
 *
 * В модели [com.example.domain.model.Bucket] статусы хранятся как множество,
 * но для компактного отображения в списке используется приоритетный статус
 * ([com.example.domain.model.Bucket.primaryStatus]).
 *
 * @param status Статус телеги ([BucketStatus]).
 * @param modifier Модификатор.
 */
@Composable
fun BucketStatusIcon(
    status: BucketStatus,
    modifier: Modifier = Modifier
) {
    val item = bucketStatusLegendItem(status = status)

    Icon(
        imageVector = item.icon,
        contentDescription = item.title,
        tint = item.tint,
        modifier = modifier.size(IconSize.Md)
    )
}