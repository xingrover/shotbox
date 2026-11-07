package com.shotbox.app.ui.components.drawing

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Material's "undo" glyph. The project only depends on material-icons-core,
 * which does not ship undo/redo/eraser, so these three are declared locally.
 */
val DrawingUndoIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "DrawingUndo",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.White)) {
            moveTo(12.5f, 8f)
            curveTo(9.85f, 8f, 7.45f, 8.99f, 5.6f, 10.6f)
            lineTo(2f, 7f)
            verticalLineTo(16f)
            horizontalLineTo(11f)
            lineTo(7.38f, 12.38f)
            curveTo(8.77f, 11.22f, 10.54f, 10.5f, 12.5f, 10.5f)
            curveTo(16.04f, 10.5f, 19.05f, 12.81f, 20.1f, 16f)
            lineTo(22.47f, 15.22f)
            curveTo(21.08f, 11.03f, 17.15f, 8f, 12.5f, 8f)
            close()
        }
    }.build()
}

val DrawingRedoIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "DrawingRedo",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.White)) {
            moveTo(18.4f, 10.6f)
            curveTo(16.55f, 8.99f, 14.15f, 8f, 11.5f, 8f)
            curveTo(6.85f, 8f, 2.92f, 11.03f, 1.54f, 15.22f)
            lineTo(3.9f, 16f)
            curveTo(4.95f, 12.81f, 7.95f, 10.5f, 11.5f, 10.5f)
            curveTo(13.45f, 10.5f, 15.23f, 11.22f, 16.62f, 12.38f)
            lineTo(13f, 16f)
            horizontalLineTo(22f)
            verticalLineTo(7f)
            lineTo(18.4f, 10.6f)
            close()
        }
    }.build()
}

/** Small rubber glyph: a tilted eraser above a stroke line. */
@Composable
fun EraserGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        rotate(degrees = -38f, pivot = Offset(width * 0.5f, height * 0.44f)) {
            drawRoundRect(
                color = tint,
                topLeft = Offset(width * 0.17f, height * 0.30f),
                size = Size(width * 0.66f, height * 0.30f),
                cornerRadius = CornerRadius(width * 0.07f, width * 0.07f),
                style = Stroke(width = width * 0.075f),
            )
            drawLine(
                color = tint,
                start = Offset(width * 0.48f, height * 0.30f),
                end = Offset(width * 0.48f, height * 0.60f),
                strokeWidth = width * 0.06f,
            )
        }
        drawLine(
            color = tint,
            start = Offset(width * 0.14f, height * 0.90f),
            end = Offset(width * 0.86f, height * 0.90f),
            strokeWidth = width * 0.075f,
            cap = StrokeCap.Round,
        )
    }
}
