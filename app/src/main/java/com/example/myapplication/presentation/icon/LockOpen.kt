package com.example.myapplication.presentation.icon

import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Иконка «Открытый замок» (LockOpen) — стиль Material Symbols.
 *
 * Замок с открытой дужкой, направленной вправо. Сетка 24×24dp, сплошная заливка.
 * Цвет — Color.Black, реальный tint задаётся через Icon (Material 3).
 */
val LockOpen: ImageVector by lazy {
    ImageVector
        .Builder(
            name = "LockOpen",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData =
                    addPathNodes(
                        "M6 20H18V10H6V20ZM13.41 16.41Q14 15.83 14 15Q14 14.18 13.41 13.59" +
                            "Q12.83 13 12 13Q11.18 13 10.59 13.59Q10 14.18 10 15" +
                            "Q10 15.83 10.59 16.41Q11.18 17 12 17Q12.83 17 13.41 16.41Z" +
                            "M6 22Q5.18 22 4.59 21.41Q4 20.83 4 20V10" +
                            "Q4 9.17 4.59 8.59Q5.18 8 6 8H13V6" +
                            "Q13 3.92 14.46 2.46Q15.92 1 18 1Q20.08 1 21.54 2.46Q23 3.92 23 6H21" +
                            "Q21 4.75 20.13 3.88Q19.25 3 18 3Q16.75 3 15.88 3.88Q15 4.75 15 6V8H18" +
                            "Q18.82 8 19.41 8.59Q20 9.17 20 10V20" +
                            "Q20 20.83 19.41 21.41Q18.82 22 18 22H6Z",
                    ),
                fill = SolidColor(Color.Black),
                fillAlpha = 1f,
                stroke = null,
                strokeAlpha = 1f,
                strokeLineWidth = 1f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Bevel,
                strokeLineMiter = 1f,
                pathFillType = PathFillType.NonZero,
            )
        }.build()
}
