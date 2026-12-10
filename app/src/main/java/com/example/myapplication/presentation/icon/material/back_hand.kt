package com.example.myapplication.presentation.icon.material

import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

@Suppress("CheckReturnValue")
public val back_hand: ImageVector
  get() {
    if (_back_hand != null) {
      return _back_hand!!
    }
    _back_hand =
      ImageVector.Builder(
          name = "back_hand",
          defaultWidth = 24.dp,
          defaultHeight = 24.dp,
          viewportWidth = 24f,
          viewportHeight = 24f,
        )
        .apply {
          path(
            fill = SolidColor(Color.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.Companion.NonZero,
          ) {
            moveTo(12.8f, 23f)
            quadTo(10.75f, 23f, 8.95f, 22.06f)
            reflectiveQuadTo(6f, 19.45f)
            lineTo(1.2f, 12.4f)
            lineTo(1.68f, 11.93f)
            quadToRelative(0.5f, -0.53f, 1.24f, -0.6f)
            reflectiveQuadToRelative(1.34f, 0.35f)
            lineTo(7f, 13.58f)
            verticalLineTo(4f)
            quadTo(7f, 3.57f, 7.29f, 3.29f)
            reflectiveQuadTo(8f, 3f)
            reflectiveQuadTo(8.71f, 3.29f)
            reflectiveQuadTo(9f, 4f)
            verticalLineTo(17.43f)
            lineTo(5.3f, 14.85f)
            lineTo(7.68f, 18.3f)
            quadToRelative(0.88f, 1.27f, 2.22f, 1.99f)
            reflectiveQuadTo(12.8f, 21f)
            quadToRelative(2.57f, 0f, 4.39f, -1.81f)
            reflectiveQuadTo(19f, 14.8f)
            verticalLineTo(5f)
            quadTo(19f, 4.57f, 19.29f, 4.29f)
            reflectiveQuadTo(20f, 4f)
            quadToRelative(0.43f, 0f, 0.71f, 0.29f)
            reflectiveQuadTo(21f, 5f)
            verticalLineToRelative(9.8f)
            quadToRelative(0f, 3.43f, -2.39f, 5.81f)
            reflectiveQuadTo(12.8f, 23f)
            close()
            moveTo(11f, 12f)
            verticalLineTo(2f)
            quadTo(11f, 1.57f, 11.29f, 1.29f)
            reflectiveQuadTo(12f, 1f)
            reflectiveQuadToRelative(0.71f, 0.29f)
            reflectiveQuadTo(13f, 2f)
            verticalLineTo(12f)
            horizontalLineTo(11f)
            close()
            moveToRelative(4f, 0f)
            verticalLineTo(3f)
            quadTo(15f, 2.57f, 15.29f, 2.29f)
            reflectiveQuadTo(16f, 2f)
            quadToRelative(0.43f, 0f, 0.71f, 0.29f)
            reflectiveQuadTo(17f, 3f)
            verticalLineToRelative(9f)
            horizontalLineTo(15f)
            close()
            moveToRelative(-2.85f, 4.5f)
            close()
          }
        }
        .build()
    return _back_hand!!
  }

private var _back_hand: ImageVector? = null
