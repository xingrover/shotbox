package com.shotbox.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.shotbox.app.R
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.SceneWithShots
import com.shotbox.app.data.local.relation.shotCount
import com.shotbox.app.data.local.relation.totalDurationSec
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders the share friendly single PNG.
 *
 * 1240 px wide, 2 columns, light "daylight studio" sheet: paper canvas, white
 * cards, ink type and one vermilion accent. The cover uses the project's real
 * cover (custom photo or generated daylight poster). The sheet height is
 * measured first (StaticLayout for every text block) and then painted onto a
 * single bitmap. Reference bitmaps are decoded one at a time and recycled
 * immediately to keep peak memory low.
 */
internal class LongImageExporter(
    private val context: Context,
    private val options: ExportOptions,
    private val exportedAt: Long,
    private val imageLoader: ExportBitmapSource,
) {
    private val labels = ExportLabels(context)

    fun write(detail: ProjectDetail, destination: File) {
        val scenes = detail.exportScenes(options.order)
        if (scenes.isEmpty()) {
            throw IOException("No shots to export")
        }
        val plan = buildPlan(detail, scenes)
        val scale = min(1f, MAX_HEIGHT_PX / plan.totalHeight)
        val bitmapWidth = (WIDTH * scale).roundToInt().coerceAtLeast(1)
        val bitmapHeight = (plan.totalHeight * scale).roundToInt().coerceAtLeast(1)

        val bitmap = try {
            Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        } catch (oom: OutOfMemoryError) {
            throw IOException("Long image is too large to render", oom)
        }

        try {
            val canvas = Canvas(bitmap)
            canvas.scale(scale, scale)
            canvas.drawColor(Colors.BG)

            drawCover(canvas, detail, plan)
            var y = plan.coverHeight
            plan.scenes.forEach { scenePlan ->
                drawScene(canvas, scenePlan, y)
                y += scenePlan.height
            }
            drawFooter(canvas, plan.totalHeight)

            FileOutputStream(destination).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    throw IOException("PNG compression failed")
                }
            }
        } finally {
            bitmap.recycle()
        }
    }

    // ------------------------------------------------------------------ Plan

    private data class CardPlan(
        val shot: Shot,
        val description: StaticLayout?,
        val dialogue: StaticLayout?,
        val notes: StaticLayout?,
        val imageHeight: Float,
        val height: Float,
    )

    private data class RowPlan(val cards: List<CardPlan>, val height: Float)

    private data class ScenePlan(
        val scene: SceneWithShots,
        val rows: List<RowPlan>,
        val height: Float,
    )

    private data class SheetPlan(
        val coverName: StaticLayout?,
        val coverHeight: Float,
        val scenes: List<ScenePlan>,
        val totalHeight: Float,
    )

    private fun buildPlan(detail: ProjectDetail, scenes: List<SceneWithShots>): SheetPlan {
        val coverName = buildLayout(
            text = detail.project.name.ifBlank { context.getString(R.string.export_unknown_project) },
            paint = coverNamePaint,
            width = COVER_TEXT_WIDTH,
            maxLines = 2,
            lineExtra = 8f,
        )
        val nameHeight = coverName?.height?.toFloat() ?: 0f
        val coverHeight = max(COVER_MIN_HEIGHT, 116f + nameHeight + 34f + 46f + 64f)

        val scenePlans = scenes.map { sceneWithShots ->
            val rows = sceneWithShots.shots.chunked(ExportPaging.COLUMNS).map { chunk ->
                val cards = chunk.map { buildCard(it) }
                RowPlan(cards, cards.fold(0f) { acc, card -> max(acc, card.height) })
            }
            val rowsHeight = rows.fold(0f) { acc, row -> acc + row.height } +
                ROW_GAP * (rows.size - 1).coerceAtLeast(0)
            val height = SCENE_GAP + SCENE_HEADER_HEIGHT + SCENE_CONTENT_GAP + rowsHeight + SCENE_GAP
            ScenePlan(sceneWithShots, rows, height)
        }

        val total = coverHeight + scenePlans.fold(0f) { acc, scene -> acc + scene.height } + FOOTER_HEIGHT
        return SheetPlan(coverName, coverHeight, scenePlans, total)
    }

    private fun buildCard(shot: Shot): CardPlan {
        val textWidth = CARD_WIDTH - CARD_PAD * 2f
        val imageHeight = if (options.includeImages) textWidth * 9f / 16f else 0f
        val description = buildLayout(
            text = ExportFormats.singleLine(shot.description),
            paint = descriptionPaint,
            width = textWidth,
            maxLines = 4,
            lineExtra = 6f,
        )
        val dialogue = if (options.includeDialogue && shot.dialogue.isNotBlank()) {
            buildLayout(
                text = labels.dialogueLine(shot),
                paint = dialoguePaint,
                width = textWidth,
                maxLines = 2,
                lineExtra = 4f,
            )
        } else {
            null
        }
        val notes = if (options.includeNotes && shot.notes.isNotBlank()) {
            buildLayout(
                text = labels.notesLine(shot),
                paint = notesPaint,
                width = textWidth,
                maxLines = 2,
                lineExtra = 4f,
            )
        } else {
            null
        }

        var height = CARD_PAD * 2f + META_ROW_HEIGHT
        if (imageHeight > 0f) height += imageHeight + 18f
        description?.let { height += 12f + it.height }
        dialogue?.let { height += 12f + it.height }
        notes?.let { height += 10f + it.height }
        return CardPlan(shot, description, dialogue, notes, imageHeight, height)
    }

    // ----------------------------------------------------------------- Cover

    private fun drawCover(canvas: Canvas, detail: ProjectDetail, plan: SheetPlan) {
        val coverColor = detail.project.coverColor
        val coverBottom = plan.coverHeight

        // 1. Backdrop: the project's real cover — custom photo when set,
        //    otherwise a generated daylight poster in the project colour.
        val coverBitmap = imageLoader.load(
            detail.project.coverImageUri,
            WIDTH.roundToInt().coerceAtLeast(64),
        )
        if (coverBitmap != null) {
            try {
                val fit = max(WIDTH / coverBitmap.width, coverBottom / coverBitmap.height)
                val dw = coverBitmap.width * fit
                val dh = coverBitmap.height * fit
                canvas.drawBitmap(
                    coverBitmap,
                    null,
                    RectF(
                        (WIDTH - dw) / 2f,
                        (coverBottom - dh) / 2f,
                        (WIDTH + dw) / 2f,
                        (coverBottom + dh) / 2f,
                    ),
                    null,
                )
            } finally {
                coverBitmap.recycle()
            }
            canvas.drawRect(
                0f,
                coverBottom * 0.42f,
                WIDTH,
                coverBottom,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f,
                        coverBottom * 0.42f,
                        0f,
                        coverBottom,
                        0x00000000,
                        0x59000000,
                        Shader.TileMode.CLAMP,
                    )
                },
            )
        } else {
            drawGeneratedCover(canvas, coverColor, coverBottom)
        }

        // 2. Brand pill + date chip.
        val brandPaint = textPaint(19f, Colors.WHITE, bold = true).apply { letterSpacing = 0.24f }
        val brandText = "SHOTBOX"
        val pillWidth = brandPaint.measureText(brandText) + 74f
        val brandPill = RectF(PADDING, 44f, PADDING + pillWidth, 44f + 46f)
        canvas.drawRoundRect(brandPill, 23f, 23f, fill(Colors.INK))
        canvas.drawCircle(brandPill.left + 26f, brandPill.centerY(), 6f, fill(Colors.AMBER))
        canvas.drawText(
            brandText,
            brandPill.left + 42f,
            centeredBaseline(brandPaint, brandPill.centerY()),
            brandPaint,
        )

        val datePaint = textPaint(20f, Colors.INK)
        val dateText = context.getString(
            R.string.export_cover_date,
            ExportFormats.dateStamp(exportedAt),
        )
        val dateWidth = datePaint.measureText(dateText)
        val datePill = RectF(WIDTH - PADDING - dateWidth - 44f, 44f, WIDTH - PADDING, 44f + 46f)
        canvas.drawRoundRect(datePill, 23f, 23f, fill(0xE6FFFFFF.toInt()))
        canvas.drawRoundRect(datePill, 23f, 23f, stroke(0x1A000000, 1.4f))
        canvas.drawText(
            dateText,
            datePill.left + 22f,
            centeredBaseline(datePaint, datePill.centerY()),
            datePaint,
        )

        // 3. Glass title card, anchored to the bottom of the cover area.
        val nameHeight = plan.coverName?.height?.toFloat() ?: 0f
        val cardHeight = 26f + nameHeight + 16f + 30f + 14f + 46f + 22f
        val card = RectF(
            PADDING,
            coverBottom - 40f - cardHeight,
            WIDTH - PADDING,
            coverBottom - 40f,
        )
        canvas.drawRoundRect(card, 24f, 24f, fill(0xF2FFFFFF.toInt()))
        canvas.drawRoundRect(card, 24f, 24f, stroke(0x14000000, 1.4f))

        val cardLeft = card.left + 28f
        plan.coverName?.let { drawLayout(canvas, it, cardLeft, card.top + 26f) }
        val metaBaseline = card.top + 26f + nameHeight + 16f + 24f
        canvas.drawText(
            context.getString(
                R.string.export_cover_meta,
                labels.aspect(detail.project.aspectRatio),
                detail.scenes.count { it.shots.isNotEmpty() },
                detail.shotCount,
            ),
            cardLeft,
            metaBaseline,
            textPaint(25f, Colors.MUTED),
        )
        canvas.drawText(
            context.getString(
                R.string.export_total_duration_value,
                ExportFormats.clock(detail.totalDurationSec),
            ),
            cardLeft,
            metaBaseline + 46f,
            textPaint(32f, Colors.AMBER, bold = true),
        )
    }

    /** Generated daylight poster matching the in-app project cover. */
    private fun drawGeneratedCover(canvas: Canvas, coverColor: Int, coverHeight: Float) {
        val base = coverColor or 0xFF000000.toInt()
        val top = mixColor(base, Colors.WHITE, 0.66f)
        val mid = mixColor(base, Colors.WHITE, 0.42f)
        val bottom = mixColor(base, Colors.WHITE, 0.18f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                WIDTH,
                coverHeight,
                intArrayOf(top, mid, bottom),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, WIDTH, coverHeight, bgPaint)

        // Paper-white sun.
        canvas.drawCircle(WIDTH * 0.76f, coverHeight * 0.26f, coverHeight * 0.15f, fill(0xD9FFFFFF.toInt()))

        // Far ridge.
        val far = Path().apply {
            moveTo(0f, coverHeight)
            lineTo(0f, coverHeight * 0.7f)
            quadTo(WIDTH * 0.2f, coverHeight * 0.52f, WIDTH * 0.4f, coverHeight * 0.72f)
            quadTo(WIDTH * 0.58f, coverHeight * 0.86f, WIDTH * 0.74f, coverHeight * 0.68f)
            quadTo(WIDTH * 0.88f, coverHeight * 0.56f, WIDTH, coverHeight * 0.72f)
            lineTo(WIDTH, coverHeight)
            close()
        }
        canvas.drawPath(far, fill(mixColor(base, Colors.WHITE, 0.12f)))

        // Near hill.
        val near = Path().apply {
            moveTo(0f, coverHeight)
            lineTo(0f, coverHeight * 0.86f)
            quadTo(WIDTH * 0.28f, coverHeight * 0.74f, WIDTH * 0.56f, coverHeight * 0.88f)
            quadTo(WIDTH * 0.8f, coverHeight * 0.98f, WIDTH, coverHeight * 0.82f)
            lineTo(WIDTH, coverHeight)
            close()
        }
        canvas.drawPath(near, fill(mixColor(base, Colors.INK, 0.26f)))

        // Lonely figure on the crest.
        val fx = WIDTH * 0.42f
        val fy = coverHeight * 0.84f
        val fh = coverHeight * 0.17f
        val figure = 0xD9161513.toInt()
        canvas.drawCircle(fx, fy - fh * 0.78f, fh * 0.15f, fill(figure))
        canvas.drawRoundRect(
            RectF(fx - fh * 0.16f, fy - fh * 0.68f, fx + fh * 0.16f, fy),
            fh * 0.14f,
            fh * 0.14f,
            fill(figure),
        )
    }

    private fun mixColor(from: Int, to: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        val a = ((from ushr 24 and 0xFF) * (1 - f) + (to ushr 24 and 0xFF) * f).roundToInt()
        val r = ((from ushr 16 and 0xFF) * (1 - f) + (to ushr 16 and 0xFF) * f).roundToInt()
        val g = ((from ushr 8 and 0xFF) * (1 - f) + (to ushr 8 and 0xFF) * f).roundToInt()
        val b = ((from and 0xFF) * (1 - f) + (to and 0xFF) * f).roundToInt()
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    // ----------------------------------------------------------------- Scene

    private fun drawScene(canvas: Canvas, scenePlan: ScenePlan, startY: Float) {
        val sceneWithShots = scenePlan.scene
        val scene = sceneWithShots.scene
        var y = startY + SCENE_GAP

        val header = RectF(PADDING, y, WIDTH - PADDING, y + SCENE_HEADER_HEIGHT)
        canvas.drawRoundRect(header, 18f, 18f, fill(Colors.SURFACE_2))
        canvas.drawRoundRect(header, 18f, 18f, stroke(Colors.CARD_BORDER, 1f))

        // Signature 4dp clapper stripe, kept inside the rounded corners.
        canvas.save()
        canvas.clipPath(
            Path().apply { addRoundRect(header, 18f, 18f, Path.Direction.CW) },
        )
        canvas.drawRect(header.left, header.top, header.left + 8f, header.bottom, fill(Colors.AMBER))
        canvas.restore()

        val badge = RectF(
            header.left + 26f,
            header.top + 18f,
            header.left + 26f + 56f,
            header.top + 18f + 56f,
        )
        canvas.drawRoundRect(badge, 10f, 10f, fill(Colors.AMBER_CONTAINER))
        val scenePrefixPaint = textPaint(12f, Colors.AMBER_SOFT)
        val prefix = context.getString(R.string.export_scene_prefix)
        canvas.drawText(
            prefix,
            badge.centerX() - scenePrefixPaint.measureText(prefix) / 2f,
            badge.top + 19f,
            scenePrefixPaint,
        )
        val numberPaint = textPaint(26f, Colors.AMBER, bold = true)
        val number = labels.sceneNumber(scene)
        canvas.drawText(
            number,
            badge.centerX() - numberPaint.measureText(number) / 2f,
            badge.bottom - 10f,
            numberPaint,
        )

        val titleX = badge.right + 20f
        canvas.drawText(
            labels.sceneTitle(scene),
            titleX,
            header.top + 39f,
            textPaint(34f, Colors.INK, bold = true),
        )
        canvas.drawText(
            "${labels.dayNight(scene.timeOfDay)} · ${labels.sceneLocation(scene)}",
            titleX,
            header.top + 74f,
            textPaint(23f, Colors.MUTED),
        )
        canvas.drawText(
            labels.sceneStats(sceneWithShots),
            WIDTH - PADDING - 24f,
            header.top + 52f,
            rightPaint(textPaint(23f, Colors.MUTED)),
        )

        y += SCENE_HEADER_HEIGHT + SCENE_CONTENT_GAP
        scenePlan.rows.forEachIndexed { index, row ->
            drawRow(canvas, row, y)
            if (index < scenePlan.rows.lastIndex) y += row.height + ROW_GAP else y += row.height
        }
    }

    private fun drawRow(canvas: Canvas, row: RowPlan, top: Float) {
        row.cards.forEachIndexed { index, card ->
            val left = PADDING + index * (CARD_WIDTH + COLUMN_GAP)
            drawCard(canvas, card, left, top, row.height)
        }
    }

    private fun drawCard(canvas: Canvas, card: CardPlan, left: Float, top: Float, height: Float) {
        val cardRect = RectF(left, top, left + CARD_WIDTH, top + height)
        canvas.drawRoundRect(cardRect, 20f, 20f, fill(Colors.CARD))
        canvas.drawRoundRect(cardRect, 20f, 20f, stroke(Colors.CARD_BORDER, 1f))

        canvas.save()
        canvas.clipRect(
            left + CARD_PAD / 2f,
            top + CARD_PAD / 2f,
            left + CARD_WIDTH - CARD_PAD / 2f,
            top + height - CARD_PAD / 2f,
        )

        val innerWidth = CARD_WIDTH - CARD_PAD * 2f
        var textTop = top + CARD_PAD
        if (card.imageHeight > 0f) {
            drawCardImage(canvas, card.shot, left + CARD_PAD, top + CARD_PAD, innerWidth, card.imageHeight)
            textTop += card.imageHeight + 18f
        }

        var metaX = left + CARD_PAD
        if (card.imageHeight <= 0f) {
            val number = card.shot.shotNumber.ifBlank { "?" }
            val numberPaint = textPaint(22f, Colors.WHITE, bold = true)
            val badgeWidth = numberPaint.measureText(number) + 26f
            canvas.drawRoundRect(
                RectF(metaX, textTop, metaX + badgeWidth, textTop + 36f),
                8f,
                8f,
                fill(Colors.AMBER),
            )
            canvas.drawText(
                number,
                metaX + badgeWidth / 2f - numberPaint.measureText(number) / 2f,
                centeredBaseline(numberPaint, textTop + 18f),
                numberPaint,
            )
            metaX += badgeWidth + 14f
        }

        val metaBaseline = centeredBaseline(metaPaint, textTop + 18f)
        val duration = ExportFormats.shotSeconds(card.shot.durationSec)
        val durationPaint = textPaint(28f, Colors.AMBER, bold = true)
        canvas.drawText(duration, left + CARD_WIDTH - CARD_PAD, metaBaseline, rightPaint(durationPaint))
        val metaMax = left + CARD_WIDTH - CARD_PAD - durationPaint.measureText(duration) - 16f - metaX
        if (metaMax > 30f) {
            canvas.drawText(
                ellipsize(labels.shotMeta(card.shot), metaPaint, metaMax),
                metaX,
                metaBaseline,
                metaPaint,
            )
        }

        var cursor = textTop + META_ROW_HEIGHT
        card.description?.let {
            drawLayout(canvas, it, left + CARD_PAD, cursor + 12f)
            cursor += 12f + it.height
        }
        card.dialogue?.let {
            drawLayout(canvas, it, left + CARD_PAD, cursor + 12f)
            cursor += 12f + it.height
        }
        card.notes?.let {
            drawLayout(canvas, it, left + CARD_PAD, cursor + 10f)
        }

        canvas.restore()
    }

    private fun drawCardImage(
        canvas: Canvas,
        shot: Shot,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
    ) {
        val radius = 14f
        val path = Path().apply {
            addRoundRect(left, top, left + width, top + height, radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(path)

        val bitmap = imageLoader.load(shot.imageUri, (width * 1.3f).roundToInt())
        val hasImage = bitmap != null
        if (bitmap != null) {
            try {
                val scale = max(width / bitmap.width, height / bitmap.height)
                val drawnWidth = bitmap.width * scale
                val drawnHeight = bitmap.height * scale
                canvas.drawBitmap(
                    bitmap,
                    null,
                    RectF(
                        left + (width - drawnWidth) / 2f,
                        top + (height - drawnHeight) / 2f,
                        left + (width + drawnWidth) / 2f,
                        top + (height + drawnHeight) / 2f,
                    ),
                    null,
                )
            } finally {
                bitmap.recycle()
            }
        } else {
            canvas.drawRect(left, top, left + width, top + height, fill(Colors.DARK_FRAME))
            val dashed = stroke(Colors.FRAME_BORDER, 2f).apply {
                pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
            }
            canvas.drawRoundRect(
                RectF(left + 1f, top + 1f, left + width - 1f, top + height - 1f),
                radius,
                radius,
                dashed,
            )
            val number = shot.shotNumber.ifBlank { "?" }
            val numberPaint = textPaint(52f, Colors.AMBER, bold = true)
            canvas.drawText(
                number,
                left + width / 2f - numberPaint.measureText(number) / 2f,
                top + height / 2f - 4f,
                numberPaint,
            )
            val hint = context.getString(R.string.export_no_image)
            val hintPaint = textPaint(22f, Colors.MUTED)
            canvas.drawText(
                hint,
                left + width / 2f - hintPaint.measureText(hint) / 2f,
                top + height / 2f + 34f,
                hintPaint,
            )
        }
        canvas.restore()

        if (!hasImage) return
        val number = shot.shotNumber.ifBlank { "?" }
        val chipPaint = textPaint(22f, Colors.WHITE, bold = true)
        val chipWidth = chipPaint.measureText(number) + 24f
        val chip = RectF(left + 14f, top + height - 50f, left + 14f + chipWidth, top + height - 14f)
        canvas.drawRoundRect(chip, 8f, 8f, fill(0xB3000000.toInt()))
        canvas.drawText(
            number,
            chip.centerX() - chipPaint.measureText(number) / 2f,
            centeredBaseline(chipPaint, chip.centerY()),
            chipPaint,
        )
    }

    // ---------------------------------------------------------------- Footer

    private fun drawFooter(canvas: Canvas, totalHeight: Float) {
        val lineY = totalHeight - FOOTER_HEIGHT
        canvas.drawLine(PADDING, lineY, WIDTH - PADDING, lineY, stroke(Colors.CARD_BORDER, 1f))
        canvas.drawText(
            context.getString(R.string.export_doc_generated_by),
            PADDING,
            lineY + 54f,
            textPaint(22f, Colors.MUTED),
        )
        val brandPaint = textPaint(20f, Colors.AMBER).apply { letterSpacing = 0.2f }
        val brand = "SHOTBOX · STORYBOARD"
        canvas.drawText(
            brand,
            WIDTH - PADDING - brandPaint.measureText(brand),
            lineY + 54f,
            brandPaint,
        )
        canvas.drawText(
            context.getString(R.string.export_long_image_footer, WIDTH.roundToInt()),
            PADDING,
            lineY + 94f,
            textPaint(18f, Colors.TERTIARY),
        )
    }

    // ------------------------------------------------------------- Utilities

    private fun buildLayout(
        text: String,
        paint: TextPaint,
        width: Float,
        maxLines: Int,
        lineExtra: Float,
    ): StaticLayout? {
        if (text.isBlank()) return null
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.roundToInt().coerceAtLeast(16))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(lineExtra, 1f)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, top: Float) {
        canvas.save()
        canvas.translate(x, top)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun textPaint(size: Float, color: Int, bold: Boolean = false): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            isSubpixelText = true
        }

    private fun fill(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    private fun stroke(color: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
    }

    private fun rightPaint(paint: TextPaint): TextPaint = paint.apply {
        textAlign = Paint.Align.RIGHT
    }

    private fun centeredBaseline(paint: Paint, centerY: Float): Float {
        val metrics = paint.fontMetrics
        return centerY - (metrics.ascent + metrics.descent) / 2f
    }

    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
        if (maxWidth <= 0f) return ""
        if (paint.measureText(text) <= maxWidth) return text
        return TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
    }

    private val descriptionPaint = textPaint(28f, Colors.INK)
    private val dialoguePaint = textPaint(26f, Colors.SECONDARY)
    private val notesPaint = textPaint(24f, Colors.MUTED)
    private val metaPaint = textPaint(26f, Colors.MUTED)
    private val coverNamePaint = textPaint(66f, Colors.INK, bold = true)

    private object Colors {
        const val BG = 0xFFF3F2EF.toInt()
        const val COVER_BG = 0xFFF3F2EF.toInt()
        const val CARD = 0xFFFFFFFF.toInt()
        const val CARD_BORDER = 0xFFE4E1DB.toInt()
        const val SURFACE_2 = 0xFFFFFFFF.toInt()
        const val INK = 0xFF161513.toInt()
        const val MUTED = 0xFF76736D.toInt()
        const val TERTIARY = 0xFF9B978F.toInt()
        const val AMBER = 0xFFF05523.toInt()
        const val AMBER_SOFT = 0xFFC43B12.toInt()
        const val AMBER_CONTAINER = 0xFFFCE6DE.toInt()
        const val SECONDARY = 0xFF3D5FD9.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
        const val DARK_FRAME = 0xFFF1EFEA.toInt()
        const val FRAME_BORDER = 0xFFD8D4CC.toInt()
    }

    private companion object {
        const val WIDTH = 1240f
        const val PADDING = 56f
        const val COLUMN_GAP = 28f
        const val CARD_WIDTH = (WIDTH - 2 * PADDING - COLUMN_GAP) / 2f
        const val CARD_PAD = 22f
        const val COVER_TEXT_WIDTH = 760f
        const val COVER_BLOCK_WIDTH = 300f
        const val COVER_BLOCK_HEIGHT = 200f
        const val COVER_MIN_HEIGHT = 440f
        const val SCENE_HEADER_HEIGHT = 92f
        const val SCENE_GAP = 34f
        const val SCENE_CONTENT_GAP = 20f
        const val ROW_GAP = 28f
        const val META_ROW_HEIGHT = 36f
        const val FOOTER_HEIGHT = 150f
        const val MAX_HEIGHT_PX = 10_000f
    }
}
