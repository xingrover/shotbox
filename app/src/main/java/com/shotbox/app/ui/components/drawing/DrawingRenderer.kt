package com.shotbox.app.ui.components.drawing

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Composites the reference image (or paper) and every stroke into the final
 * JPEG source. Eraser strokes clear an independent transparent ink layer, so
 * they only remove ink and never punch holes in the reference image.
 *
 * Callers own the returned bitmap and must recycle it after compression.
 */
internal fun renderDrawing(
    base: Bitmap?,
    aspectRatio: Float,
    strokes: List<DrawingStroke>,
): Bitmap {
    val size = drawingOutputSize(aspectRatio)
    val output = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
    var ink: Bitmap? = null
    try {
        val canvas = android.graphics.Canvas(output)
        if (base != null && !base.isRecycled && base.width > 0 && base.height > 0) {
            canvas.drawColor(android.graphics.Color.BLACK)
            val destination = fitCenter(base.width, base.height, size.width, size.height)
            canvas.drawBitmap(
                base,
                null,
                destination,
                Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG),
            )
        } else {
            drawDrawingPaper(canvas, size.width, size.height)
        }

        if (strokes.isNotEmpty()) {
            val inkBitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            ink = inkBitmap
            val inkCanvas = android.graphics.Canvas(inkBitmap)
            strokes.forEach { stroke ->
                drawStroke(inkCanvas, stroke, size.width, size.height)
            }
            canvas.drawBitmap(inkBitmap, 0f, 0f, null)
        }
        return output
    } catch (error: Throwable) {
        output.recycle()
        throw error
    } finally {
        ink?.recycle()
    }
}

private fun drawStroke(
    canvas: android.graphics.Canvas,
    stroke: DrawingStroke,
    width: Int,
    height: Int,
) {
    val points = stroke.points
    if (points.isEmpty()) return

    val strokeWidth = (stroke.widthFraction * width).coerceAtLeast(1f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        color = if (stroke.eraser) android.graphics.Color.BLACK else stroke.color.toArgb()
        if (stroke.eraser) {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
    }

    if (points.size == 1) {
        paint.style = Paint.Style.FILL
        val point = points.first()
        canvas.drawCircle(point.x * width, point.y * height, strokeWidth / 2f, paint)
        return
    }

    paint.style = Paint.Style.STROKE
    paint.strokeCap = Paint.Cap.ROUND
    paint.strokeJoin = Paint.Join.ROUND
    paint.strokeWidth = strokeWidth

    val path = buildStrokePath(points, width.toFloat(), height.toFloat())
    canvas.drawPath(path, paint)
}

/**
 * Builds a rounded path through the normalized points. The same mapping is
 * used by [androidx.compose.foundation.Canvas] for live preview.
 */
internal fun buildStrokePath(
    points: List<Offset>,
    width: Float,
    height: Float,
): Path {
    val path = Path()
    if (points.isEmpty()) return path
    val first = points.first()
    path.moveTo(first.x * width, first.y * height)
    for (index in 1..points.lastIndex) {
        val point = points[index]
        path.lineTo(point.x * width, point.y * height)
    }
    return path
}

/** Letterboxes [srcWidth]x[srcHeight] inside the destination, centered. */
internal fun fitCenter(
    srcWidth: Int,
    srcHeight: Int,
    dstWidth: Int,
    dstHeight: Int,
): Rect {
    if (srcWidth <= 0 || srcHeight <= 0 || dstWidth <= 0 || dstHeight <= 0) return Rect()
    val scale = min(dstWidth.toFloat() / srcWidth, dstHeight.toFloat() / srcHeight)
    val width = (srcWidth * scale).roundToInt().coerceAtLeast(1)
    val height = (srcHeight * scale).roundToInt().coerceAtLeast(1)
    val left = (dstWidth - width) / 2
    val top = (dstHeight - height) / 2
    return Rect(left, top, left + width, top + height)
}
