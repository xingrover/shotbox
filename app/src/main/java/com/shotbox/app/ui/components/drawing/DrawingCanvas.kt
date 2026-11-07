package com.shotbox.app.ui.components.drawing

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * Canvas + gesture layer. The base reference (or paper) is painted in a first
 * canvas; strokes live in a separate offscreen layer so the eraser's
 * [BlendMode.Clear] only removes ink, never the reference image.
 */
@Composable
fun DrawingCanvas(
    base: ImageBitmap?,
    brushColor: Color,
    brushWidth: Dp,
    eraser: Boolean,
    enabled: Boolean,
    session: DrawingSessionState,
    modifier: Modifier = Modifier,
) {
    val liveColor by rememberUpdatedState(brushColor)
    val liveWidth by rememberUpdatedState(brushWidth)
    val liveEraser by rememberUpdatedState(eraser)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput

                fun normalized(position: Offset): Offset {
                    if (size.width <= 0 || size.height <= 0) return Offset.Zero
                    return Offset(
                        (position.x / size.width).coerceIn(0f, 1f),
                        (position.y / size.height).coerceIn(0f, 1f),
                    )
                }

                detectDragGestures(
                    onDragStart = { position ->
                        val widthFraction = if (size.width > 0) {
                            liveWidth.toPx() / size.width
                        } else {
                            0f
                        }
                        session.beginStroke(
                            point = normalized(position),
                            color = liveColor,
                            widthFraction = widthFraction,
                            eraser = liveEraser,
                        )
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        session.addPoint(normalized(change.position))
                    },
                    onDragEnd = { session.finishStroke() },
                    onDragCancel = { session.cancelStroke() },
                )
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (base != null) {
                drawRect(Color.Black)
                val destination = fitCenter(
                    srcWidth = base.width,
                    srcHeight = base.height,
                    dstWidth = size.width.toInt(),
                    dstHeight = size.height.toInt(),
                )
                if (destination.width() > 0 && destination.height() > 0) {
                    drawImage(
                        image = base,
                        dstOffset = IntOffset(destination.left, destination.top),
                        dstSize = IntSize(destination.width(), destination.height()),
                        filterQuality = FilterQuality.Medium,
                    )
                }
            } else {
                drawDrawingPaper()
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) {
            session.strokes.forEach { drawStrokeOnCanvas(it) }
            if (session.activePoints.isNotEmpty()) {
                drawStrokeOnCanvas(
                    DrawingStroke(
                        points = session.activePoints.toList(),
                        color = session.activeColor,
                        widthFraction = session.activeWidthFraction,
                        eraser = session.activeEraser,
                    ),
                )
            }
        }
    }
}

private fun DrawScope.drawStrokeOnCanvas(stroke: DrawingStroke) {
    val points = stroke.points
    if (points.isEmpty()) return

    val strokeWidth = (stroke.widthFraction * size.width).coerceAtLeast(1f)
    val blend = if (stroke.eraser) BlendMode.Clear else BlendMode.SrcOver
    val color = if (stroke.eraser) Color.Black else stroke.color
    val path = buildStrokePath(points, size.width, size.height).asComposePath()

    if (points.size == 1) {
        val point = points.first()
        drawCircle(
            color = color,
            radius = strokeWidth / 2f,
            center = Offset(point.x * size.width, point.y * size.height),
            blendMode = blend,
        )
        return
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
        blendMode = blend,
    )
}
