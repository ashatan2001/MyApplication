package com.example.myapplication.presentation.icon.material

import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

@Suppress("CheckReturnValue")
public val scale: ImageVector
  get() {
    if (_scale != null) {
      return _scale!!
    }
    _scale =
      ImageVector.Builder(
          name = "scale",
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
            moveTo(2f, 22f)
            quadTo(2f, 19.23f, 2.74f, 17.26f)
            reflectiveQuadTo(4.63f, 14f)
            reflectiveQuadTo(7.2f, 11.99f)
            reflectiveQuadTo(10f, 11f)
            verticalLineTo(8f)
            quadTo(6.58f, 7.57f, 4.29f, 5.89f)
            reflectiveQuadTo(2f, 2f)
            horizontalLineTo(22f)
            quadToRelative(0f, 2.2f, -2.29f, 3.89f)
            reflectiveQuadTo(14f, 8f)
            verticalLineToRelative(3f)
            quadToRelative(1.38f, 0.27f, 2.8f, 0.99f)
            reflectiveQuadTo(19.38f, 14f)
            reflectiveQuadToRelative(1.89f, 3.26f)
            reflectiveQuadTo(22f, 22f)
            horizontalLineTo(16f)
            verticalLineTo(20f)
            horizontalLineToRelative(3.88f)
            quadTo(19.43f, 16.2f, 17.04f, 14.5f)
            reflectiveQuadTo(12f, 12.8f)
            reflectiveQuadTo(6.96f, 14.5f)
            reflectiveQuadTo(4.13f, 20f)
            horizontalLineTo(8f)
            verticalLineToRelative(2f)
            horizontalLineTo(2f)
            close()
            moveTo(16.05f, 5.51f)
            quadTo(17.83f, 4.9f, 18.88f, 4f)
            horizontalLineTo(5.13f)
            quadTo(6.18f, 4.9f, 7.95f, 5.51f)
            reflectiveQuadTo(12f, 6.13f)
            quadToRelative(2.28f, 0f, 4.05f, -0.61f)
            close()
            moveTo(12f, 22f)
            quadToRelative(-0.82f, 0f, -1.41f, -0.59f)
            reflectiveQuadTo(10f, 20f)
            quadToRelative(0f, -0.43f, 0.16f, -0.77f)
            reflectiveQuadTo(10.6f, 18.6f)
            quadTo(11.2f, 18f, 12.63f, 17.34f)
            quadTo(14.05f, 16.68f, 16f, 16f)
            quadToRelative(-0.7f, 1.95f, -1.35f, 3.38f)
            reflectiveQuadTo(13.4f, 21.4f)
            quadToRelative(-0.28f, 0.28f, -0.63f, 0.44f)
            reflectiveQuadTo(12f, 22f)
            close()
            moveTo(12f, 6.13f)
            close()
          }
        }
        .build()
    return _scale!!
  }

private var _scale: ImageVector? = null
