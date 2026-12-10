package com.example.myapplication.presentation.icon.material

import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

@Suppress("CheckReturnValue")
public val local_shipping: ImageVector
  get() {
    if (_local_shipping != null) {
      return _local_shipping!!
    }
    _local_shipping =
      ImageVector.Builder(
          name = "local_shipping",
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
            moveTo(3.88f, 19.13f)
            quadTo(3f, 18.25f, 3f, 17f)
            horizontalLineTo(1f)
            verticalLineTo(6f)
            quadTo(1f, 5.18f, 1.59f, 4.59f)
            reflectiveQuadTo(3f, 4f)
            horizontalLineTo(17f)
            verticalLineTo(8f)
            horizontalLineToRelative(3f)
            lineToRelative(3f, 4f)
            verticalLineToRelative(5f)
            horizontalLineTo(21f)
            quadToRelative(0f, 1.25f, -0.88f, 2.13f)
            reflectiveQuadTo(18f, 20f)
            reflectiveQuadTo(15.88f, 19.13f)
            reflectiveQuadTo(15f, 17f)
            horizontalLineTo(9f)
            quadToRelative(0f, 1.25f, -0.88f, 2.13f)
            reflectiveQuadTo(6f, 20f)
            reflectiveQuadTo(3.88f, 19.13f)
            close()
            moveTo(6.71f, 17.71f)
            quadTo(7f, 17.43f, 7f, 17f)
            reflectiveQuadTo(6.71f, 16.29f)
            reflectiveQuadTo(6f, 16f)
            quadTo(5.58f, 16f, 5.29f, 16.29f)
            reflectiveQuadTo(5f, 17f)
            reflectiveQuadToRelative(0.29f, 0.71f)
            reflectiveQuadTo(6f, 18f)
            reflectiveQuadTo(6.71f, 17.71f)
            close()
            moveTo(3f, 15f)
            horizontalLineTo(3.8f)
            quadTo(4.23f, 14.55f, 4.78f, 14.27f)
            reflectiveQuadTo(6f, 14f)
            reflectiveQuadToRelative(1.23f, 0.27f)
            reflectiveQuadTo(8.2f, 15f)
            horizontalLineTo(15f)
            verticalLineTo(6f)
            horizontalLineTo(3f)
            verticalLineToRelative(9f)
            close()
            moveToRelative(15.71f, 2.71f)
            quadTo(19f, 17.43f, 19f, 17f)
            reflectiveQuadTo(18.71f, 16.29f)
            reflectiveQuadTo(18f, 16f)
            reflectiveQuadToRelative(-0.71f, 0.29f)
            reflectiveQuadTo(17f, 17f)
            reflectiveQuadToRelative(0.29f, 0.71f)
            reflectiveQuadTo(18f, 18f)
            reflectiveQuadToRelative(0.71f, -0.29f)
            close()
            moveTo(17f, 13f)
            horizontalLineToRelative(4.25f)
            lineTo(19f, 10f)
            horizontalLineTo(17f)
            verticalLineToRelative(3f)
            close()
            moveTo(9f, 10.5f)
            close()
          }
        }
        .build()
    return _local_shipping!!
  }

private var _local_shipping: ImageVector? = null
