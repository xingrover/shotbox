package com.shotbox.app.ui.components.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.max

private val PaperGridColor = Color.Black.copy(alpha = 0.06f)
private val PaperCenterColor = Color.Black.copy(alpha = 0.09f)
private val PaperBorderColor = Color.Black.copy(alpha = 0.12f)

private const val PAPER_ARGB = 0xFFF4F1EA.toInt()
private const val GRID_ARGB = 0x0F1A1408
private const val CENTER_ARGB = 0x171A1408
private const val BORDER_ARGB = 0x1F1A1408

/**
 * Warm storyboard paper with a faint cell grid. Shared by the on-screen canvas
 * so the blank state has the same texture as the saved JPEG.
 */
internal fun DrawScope.drawDrawingPaper() {
    drawRect(DrawingPalette.Paper)
    val width = size.width
    val height = size.height
    if (width <= 1f || height <= 1f) return

    val step = width / PAPER_COLUMNS
    val lineWidth = max(0.5f, width / 1800f)
    var x = step
    while (x < width - 0.5f) {
        drawLine(PaperGridColor, Offset(x, 0f), Offset(x, height), lineWidth)
        x += step
    }
    var y = step
    while (y < height - 0.5f) {
        drawLine(PaperGridColor, Offset(0f, y), Offset(width, y), lineWidth)
        y += step
    }
    drawLine(
        PaperCenterColor,
        Offset(width / 2f, 0f),
        Offset(width / 2f, height),
        lineWidth,
    )
    drawLine(
        PaperCenterColor,
        Offset(0f, height / 2f),
        Offset(width, height / 2f),
        lineWidth,
    )
    drawRect(PaperBorderColor, style = Stroke(lineWidth))
}

/** Android-canvas twin of [drawDrawingPaper] used while composing the JPEG. */
internal fun drawDrawingPaper(
    canvas: android.graphics.Canvas,
    width: Int,
    height: Int,
) {
    if (width <= 0 || height <= 0) return
    canvas.drawColor(PAPER_ARGB)

    val step = width.toFloat() / PAPER_COLUMNS
    val lineWidth = max(0.6f, width / 1800f)
    val gridPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = GRID_ARGB
        strokeWidth = lineWidth
    }
    var x = step
    while (x < width - 0.5f) {
        canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
        x += step
    }
    var y = step
    while (y < height - 0.5f) {
        canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
        y += step
    }
    gridPaint.color = CENTER_ARGB
    canvas.drawLine(width / 2f, 0f, width / 2f, height.toFloat(), gridPaint)
    canvas.drawLine(0f, height / 2f, width.toFloat(), height / 2f, gridPaint)

    val borderPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = BORDER_ARGB
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = lineWidth
    }
    val inset = lineWidth / 2f
    canvas.drawRect(
        inset,
        inset,
        width - inset,
        height - inset,
        borderPaint,
    )
}

private const val PAPER_COLUMNS = 8f
