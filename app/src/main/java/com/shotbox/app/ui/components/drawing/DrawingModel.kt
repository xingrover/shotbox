package com.shotbox.app.ui.components.drawing

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import com.shotbox.app.ui.theme.ShotBoxPrimary
import com.shotbox.app.ui.theme.ShotBoxPrimaryContainer
import kotlin.math.roundToInt

/** Palette and brush sizes shared by the drawing UI and the exporter. */
object DrawingPalette {
    val Amber: Color = ShotBoxPrimary
    val White: Color = Color(0xFFFFFFFF)
    val Red: Color = Color(0xFFFF5A4E)
    val Black: Color = Color(0xFF161616)

    /** Light peach container / deep orange tokens used by the selected tool state. */
    val AmberContainer: Color = ShotBoxPrimaryContainer
    val AmberSoft: Color = ShotBoxPrimary

    /** Warm paper base for shots without a reference image. */
    val Paper: Color = Color(0xFFF4F1EA)

    val Colors: List<Color> = listOf(Amber, White, Red, Black)

    const val THIN_DP = 3f
    const val MEDIUM_DP = 6f
    const val THICK_DP = 12f

    val BrushSizes: List<Float> = listOf(THIN_DP, MEDIUM_DP, THICK_DP)
}

/**
 * One committed stroke. Points are normalized to 0..1 over the visible canvas
 * and [widthFraction] is a fraction of the canvas width, so the same stroke
 * renders identically at preview size and at export resolution.
 */
data class DrawingStroke(
    val points: List<Offset>,
    val color: Color,
    val widthFraction: Float,
    val eraser: Boolean = false,
)

/**
 * Stroke list plus bounded undo/redo history for one drawing session.
 *
 * History entries are immutable snapshots of the stroke list. Only list headers
 * are copied, which keeps the 50-step budget cheap while still allowing undo
 * after a destructive "clear".
 */
@Stable
class DrawingSessionState {

    var strokes by mutableStateOf<List<DrawingStroke>>(emptyList())
        private set

    private var undoStack by mutableStateOf<List<List<DrawingStroke>>>(emptyList())
    private var redoStack by mutableStateOf<List<List<DrawingStroke>>>(emptyList())

    /** Points of the stroke currently under the finger. */
    val activePoints = mutableStateListOf<Offset>()

    var activeColor by mutableStateOf(DrawingPalette.Amber)
        private set
    var activeWidthFraction by mutableStateOf(0f)
        private set
    var activeEraser by mutableStateOf(false)
        private set

    val hasInk: Boolean get() = strokes.isNotEmpty() || activePoints.isNotEmpty()
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun beginStroke(point: Offset, color: Color, widthFraction: Float, eraser: Boolean) {
        activePoints.clear()
        activePoints.add(point)
        activeColor = color
        activeWidthFraction = widthFraction.coerceAtLeast(0.0001f)
        activeEraser = eraser
    }

    fun addPoint(point: Offset) {
        if (activePoints.isEmpty()) return
        val last = activePoints.last()
        if ((point - last).getDistance() < MIN_POINT_DISTANCE) return
        activePoints.add(point)
    }

    fun finishStroke() {
        if (activePoints.isEmpty()) return
        commit(
            DrawingStroke(
                points = activePoints.toList(),
                color = activeColor,
                widthFraction = activeWidthFraction,
                eraser = activeEraser,
            ),
        )
        activePoints.clear()
    }

    fun cancelStroke() {
        activePoints.clear()
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack = (redoStack + listOf(strokes)).takeLast(MAX_HISTORY)
        strokes = undoStack.last()
        undoStack = undoStack.dropLast(1)
        activePoints.clear()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack = (undoStack + listOf(strokes)).takeLast(MAX_HISTORY)
        strokes = redoStack.last()
        redoStack = redoStack.dropLast(1)
        activePoints.clear()
    }

    fun clear() {
        if (strokes.isEmpty()) return
        undoStack = (undoStack + listOf(strokes)).takeLast(MAX_HISTORY)
        redoStack = emptyList()
        strokes = emptyList()
        activePoints.clear()
    }

    private fun commit(stroke: DrawingStroke) {
        undoStack = (undoStack + listOf(strokes)).takeLast(MAX_HISTORY)
        redoStack = emptyList()
        strokes = strokes + stroke
    }

    companion object {
        /** Undo/redo ceiling from the v1.2 contract. */
        const val MAX_HISTORY = 50

        /** Ignore sub-pixel jitter so strokes stay lightweight. */
        private const val MIN_POINT_DISTANCE = 0.0012f
    }
}

/** Long edge of the persisted drawing, in pixels. */
const val DRAWING_OUTPUT_LONG_EDGE = 1280

/** Export size for [aspectRatio], keeping the long edge at 1280px. */
fun drawingOutputSize(aspectRatio: Float): IntSize {
    val ratio = aspectRatio.coerceIn(0.25f, 4f)
    return if (ratio >= 1f) {
        IntSize(
            width = DRAWING_OUTPUT_LONG_EDGE,
            height = (DRAWING_OUTPUT_LONG_EDGE / ratio).roundToInt().coerceAtLeast(1),
        )
    } else {
        IntSize(
            width = (DRAWING_OUTPUT_LONG_EDGE * ratio).roundToInt().coerceAtLeast(1),
            height = DRAWING_OUTPUT_LONG_EDGE,
        )
    }
}
