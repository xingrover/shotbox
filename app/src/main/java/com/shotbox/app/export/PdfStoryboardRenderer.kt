package com.shotbox.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.shotbox.app.R
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.SceneWithShots
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Paints one A4 landscape storyboard sheet page.
 *
 * The same painter is used for the PDF document and for the in-app page
 * preview, so what the user sees in the export sheet is exactly what gets
 * written into the PDF file.
 *
 * A4 landscape: 842 x 595 pt, 28 pt margins, 2 columns x 3 rows of cards.
 */
internal class PdfStoryboardRenderer(
    private val context: Context,
    private val options: ExportOptions,
    private val exportedAt: Long,
    private val imageLoader: ExportImageLoader,
) {
    private val labels = ExportLabels(context)
    private val exportedDate = ExportFormats.dateStamp(exportedAt)

    // ------------------------------------------------------------------ Page

    fun drawPage(
        canvas: Canvas,
        detail: ProjectDetail,
        pages: List<List<ExportPaging.Row>>,
        pageIndex: Int,
    ) {
        val rows = pages[pageIndex]
        val scenes = detail.exportScenes(options.order)

        canvas.drawColor(PdfPalette.PAPER)
        drawHeader(canvas, detail, pageIndex + 1, pages.size)

        val headerRows = rows.count { it is ExportPaging.Row.SceneHeader }
        val cardRows = rows.size - headerRows
        val rowGaps = (rows.size - 1).coerceAtLeast(0) * ROW_GAP
        val rawCardHeight = if (cardRows == 0) {
            0f
        } else {
            (CONTENT_HEIGHT - headerRows * HEADER_HEIGHT - rowGaps) / cardRows
        }
        val cardHeight = if (cardRows == 0) 0f else rawCardHeight.coerceIn(MIN_CARD_HEIGHT, MAX_CARD_HEIGHT)

        var top = CONTENT_TOP
        rows.forEach { row ->
            when (row) {
                is ExportPaging.Row.SceneHeader -> {
                    val scene = scenes.getOrNull(row.sceneIndex) ?: return@forEach
                    drawSceneHeader(canvas, scene, top)
                    top += HEADER_HEIGHT
                }

                is ExportPaging.Row.ShotRow -> {
                    val scene = scenes.getOrNull(row.sceneIndex) ?: return@forEach
                    drawShotRow(canvas, scene, row.firstShotIndex, top, cardHeight)
                    top += cardHeight
                }
            }
            top += ROW_GAP
        }

        drawFooter(canvas, pageIndex + 1, pages.size)
        if (pageIndex == pages.lastIndex) {
            drawEndMark(canvas, top)
        }
    }

    fun renderBitmap(
        detail: ProjectDetail,
        pages: List<List<ExportPaging.Row>>,
        pageIndex: Int,
        scale: Float,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(
            (PAGE_WIDTH * scale).roundToInt().coerceAtLeast(1),
            (PAGE_HEIGHT * scale).roundToInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        drawPage(canvas, detail, pages, pageIndex)
        return bitmap
    }

    // ---------------------------------------------------------------- Header

    private fun drawHeader(
        canvas: Canvas,
        detail: ProjectDetail,
        pageNumber: Int,
        pageCount: Int,
    ) {
        val brandPaint = textPaint(7f, PdfPalette.MUTED).apply { letterSpacing = 0.16f }
        canvas.drawRect(MARGIN, 22.5f, MARGIN + 3.5f, 26f, fill(PdfPalette.AMBER))
        canvas.drawText(
            context.getString(R.string.export_doc_brand),
            MARGIN + 9f,
            27.5f,
            brandPaint,
        )

        val projectName = detail.project.name.ifBlank {
            context.getString(R.string.export_unknown_project)
        }
        val namePaint = textPaint(22f, PdfPalette.INK, bold = true)
        var nameSize = 22f
        val maxNameWidth = CONTENT_WIDTH - 170f
        while (namePaint.measureText(projectName) > maxNameWidth && nameSize > 12f) {
            nameSize -= 0.5f
            namePaint.textSize = nameSize
        }
        canvas.drawText(
            ellipsize(projectName, namePaint, maxNameWidth),
            MARGIN,
            52f,
            namePaint,
        )
        canvas.drawText(
            labels.totalStats(detail),
            MARGIN,
            65f,
            textPaint(8.5f, PdfPalette.MUTED),
        )

        canvas.drawText(
            exportedDate,
            PAGE_WIDTH - MARGIN,
            28f,
            rightPaint(textPaint(7.5f, PdfPalette.MUTED)),
        )
        canvas.drawText(
            context.getString(R.string.export_doc_page_of, pageNumber, pageCount),
            PAGE_WIDTH - MARGIN,
            47f,
            rightPaint(textPaint(8.5f, PdfPalette.INK_SOFT, bold = true)),
        )

        canvas.drawLine(
            MARGIN,
            HEADER_LINE_Y,
            PAGE_WIDTH - MARGIN,
            HEADER_LINE_Y,
            stroke(PdfPalette.LINE, 0.7f),
        )
    }

    // ---------------------------------------------------------------- Footer

    private fun drawFooter(canvas: Canvas, pageNumber: Int, pageCount: Int) {
        canvas.drawLine(
            MARGIN,
            FOOTER_LINE_Y,
            PAGE_WIDTH - MARGIN,
            FOOTER_LINE_Y,
            stroke(PdfPalette.LINE, 0.7f),
        )
        canvas.drawText(
            context.getString(R.string.export_doc_generated_by),
            MARGIN,
            FOOTER_TEXT_Y,
            textPaint(7f, PdfPalette.MUTED),
        )
        val brandPaint = textPaint(6.5f, PdfPalette.MUTED).apply { letterSpacing = 0.18f }
        val brand = "SHOTBOX · STORYBOARD"
        canvas.drawText(
            brand,
            PAGE_WIDTH / 2f - brandPaint.measureText(brand) / 2f,
            FOOTER_TEXT_Y,
            brandPaint,
        )
        canvas.drawText(
            context.getString(R.string.export_doc_page_of, pageNumber, pageCount),
            PAGE_WIDTH - MARGIN,
            FOOTER_TEXT_Y,
            rightPaint(textPaint(7f, PdfPalette.MUTED)),
        )
    }

    private fun drawEndMark(canvas: Canvas, top: Float) {
        val y = top + 32f
        if (y > CONTENT_BOTTOM - 12f) return
        val text = context.getString(R.string.export_doc_end)
        val paint = textPaint(7.5f, PdfPalette.MUTED)
        val width = paint.measureText(text)
        val center = PAGE_WIDTH / 2f
        canvas.drawText(text, center - width / 2f, y, paint)
        val linePaint = stroke(PdfPalette.LINE, 0.6f)
        canvas.drawLine(center - width / 2f - 44f, y - 2.5f, center - width / 2f - 12f, y - 2.5f, linePaint)
        canvas.drawLine(center + width / 2f + 12f, y - 2.5f, center + width / 2f + 44f, y - 2.5f, linePaint)
    }

    // ----------------------------------------------------------- Scene header

    private fun drawSceneHeader(canvas: Canvas, sceneWithShots: SceneWithShots, top: Float) {
        val scene = sceneWithShots.scene
        val rect = RectF(MARGIN, top, MARGIN + CONTENT_WIDTH, top + HEADER_HEIGHT)
        canvas.drawRoundRect(rect, 3f, 3f, fill(PdfPalette.SCENE_BG))
        canvas.drawRect(MARGIN, top, MARGIN + 3f, top + HEADER_HEIGHT, fill(PdfPalette.AMBER))

        val badgeH = 15f
        val badgeTop = top + (HEADER_HEIGHT - badgeH) / 2f
        val numberPaint = textPaint(8.5f, PdfPalette.FRAME_TEXT, bold = true)
        val number = labels.sceneNumber(scene)
        val badgeW = max(17f, numberPaint.measureText(number) + 8f)
        canvas.drawRoundRect(
            RectF(MARGIN + 11f, badgeTop, MARGIN + 11f + badgeW, badgeTop + badgeH),
            2.5f,
            2.5f,
            fill(PdfPalette.INK),
        )
        canvas.drawText(
            number,
            MARGIN + 11f + badgeW / 2f - numberPaint.measureText(number) / 2f,
            centeredBaseline(numberPaint, badgeTop + badgeH / 2f),
            numberPaint,
        )

        val statsPaint = textPaint(7.2f, PdfPalette.MUTED)
        val stats = labels.sceneStats(sceneWithShots)
        val statsX = MARGIN + CONTENT_WIDTH - 10f
        canvas.drawText(stats, statsX, centeredBaseline(statsPaint, top + HEADER_HEIGHT / 2f), rightPaint(statsPaint))

        val titleX = MARGIN + 11f + badgeW + 9f
        val titlePaint = textPaint(9.8f, PdfPalette.INK, bold = true)
        val metaPaint = textPaint(7f, PdfPalette.MUTED)
        val titleMax = statsX - statsPaint.measureText(stats) - 14f - titleX - 8f
        val title = ellipsize(labels.sceneTitle(scene), titlePaint, titleMax.coerceAtLeast(24f))
        val titleWidth = titlePaint.measureText(title)
        canvas.drawText(title, titleX, centeredBaseline(titlePaint, top + HEADER_HEIGHT / 2f), titlePaint)
        val metaX = titleX + titleWidth + 9f
        val metaMax = statsX - statsPaint.measureText(stats) - 12f - metaX
        if (metaMax > 24f) {
            val meta = "${labels.dayNight(scene.timeOfDay)} · ${labels.sceneLocation(scene)}"
            canvas.drawText(
                ellipsize(meta, metaPaint, metaMax),
                metaX,
                centeredBaseline(metaPaint, top + HEADER_HEIGHT / 2f),
                metaPaint,
            )
        }
    }

    // ------------------------------------------------------------- Shot cards

    private fun drawShotRow(
        canvas: Canvas,
        scene: SceneWithShots,
        firstShotIndex: Int,
        top: Float,
        height: Float,
    ) {
        val remaining = scene.shots.size - firstShotIndex
        // A lone shot gets a full width feature card instead of a half empty
        // row; the grid stays 2 columns everywhere else.
        val columnCount = if (remaining == 1) 1 else ExportPaging.COLUMNS
        val cardWidth = if (columnCount == 1) CONTENT_WIDTH else (CONTENT_WIDTH - CARD_GAP) / 2f
        for (column in 0 until columnCount) {
            val shotIndex = firstShotIndex + column
            val shot = scene.shots.getOrNull(shotIndex) ?: break
            val left = MARGIN + column * (cardWidth + CARD_GAP)
            drawCard(canvas, shot, left, top, cardWidth, height)
        }
    }

    private fun drawCard(
        canvas: Canvas,
        shot: Shot,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
    ) {
        val cardRect = RectF(left, top, left + width, top + height)
        canvas.drawRoundRect(cardRect, 4f, 4f, fill(PdfPalette.CARD))
        canvas.drawRoundRect(cardRect, 4f, 4f, stroke(PdfPalette.LINE, 0.65f))

        val pad = 8f
        var imageWidth = 0f
        if (options.includeImages) {
            imageWidth = minOf(width * 0.38f, (height - 2f * pad) * 16f / 9f)
            val imageHeight = imageWidth * 9f / 16f
            drawReferenceImage(
                canvas = canvas,
                shot = shot,
                left = left + pad,
                top = top + (height - imageHeight) / 2f,
                width = imageWidth,
                height = imageHeight,
            )
        }

        val textX = left + pad + (if (imageWidth > 0f) imageWidth + 10f else 0f)
        val textWidth = left + width - pad - textX
        if (textWidth < 36f) return

        val numberPaint = textPaint(8.6f, PdfPalette.BADGE_TEXT, bold = true)
        val metaPaint = textPaint(7.2f, PdfPalette.MUTED)
        val durationPaint = textPaint(8.6f, PdfPalette.AMBER_INK, bold = true)
        val descriptionPaint = textPaint(7.6f, PdfPalette.INK)
        val dialoguePaint = textPaint(7f, PdfPalette.AMBER_INK)
        val notesPaint = textPaint(6.8f, PdfPalette.MUTED)

        val description = buildLayout(
            text = ExportFormats.singleLine(shot.description),
            paint = descriptionPaint,
            width = textWidth,
            maxLines = 2,
            lineExtra = 1.6f,
        )
        val dialogue = if (options.includeDialogue && shot.dialogue.isNotBlank()) {
            buildLayout(
                text = labels.dialogueLine(shot),
                paint = dialoguePaint,
                width = textWidth,
                maxLines = if (height > 175f) 2 else 1,
                lineExtra = 1.2f,
            )
        } else {
            null
        }
        val notes = if (options.includeNotes && shot.notes.isNotBlank()) {
            buildLayout(
                text = labels.notesLine(shot),
                paint = notesPaint,
                width = textWidth,
                maxLines = if (height > 175f) 2 else 1,
                lineExtra = 1.2f,
            )
        } else {
            null
        }

        val badgeHeight = 15f
        val blockHeight = badgeHeight +
            (description?.let { 4f + it.height } ?: 0f) +
            (dialogue?.let { 3.5f + it.height } ?: 0f) +
            (notes?.let { 3f + it.height } ?: 0f)

        canvas.save()
        canvas.clipRect(left + pad, top + pad, left + width - pad, top + height - pad)

        val blockTop = (top + (height - blockHeight) / 2f).coerceAtLeast(top + pad)
        val number = shot.shotNumber.ifBlank { "?" }
        val badgeWidth = numberPaint.measureText(number) + 9f
        canvas.drawRoundRect(
            RectF(textX, blockTop, textX + badgeWidth, blockTop + badgeHeight),
            3f,
            3f,
            fill(PdfPalette.AMBER),
        )
        canvas.drawText(
            number,
            textX + badgeWidth / 2f - numberPaint.measureText(number) / 2f,
            centeredBaseline(numberPaint, blockTop + badgeHeight / 2f),
            numberPaint,
        )

        val baseline = centeredBaseline(metaPaint, blockTop + badgeHeight / 2f)
        val duration = ExportFormats.shotSeconds(shot.durationSec)
        val durationWidth = durationPaint.measureText(duration)
        canvas.drawText(duration, textX + textWidth, baseline, rightPaint(durationPaint))

        val metaX = textX + badgeWidth + 7f
        val metaMax = textX + textWidth - durationWidth - 8f - metaX
        if (metaMax > 16f) {
            canvas.drawText(
                ellipsize(labels.shotMeta(shot), metaPaint, metaMax),
                metaX,
                baseline,
                metaPaint,
            )
        }

        var cursor = blockTop + badgeHeight
        description?.let {
            drawLayout(canvas, it, textX, cursor + 4f)
            cursor += 4f + it.height
        }
        dialogue?.let {
            drawLayout(canvas, it, textX, cursor + 3.5f)
            cursor += 3.5f + it.height
        }
        notes?.let {
            drawLayout(canvas, it, textX, cursor + 3f)
        }
        canvas.restore()
    }

    private fun drawReferenceImage(
        canvas: Canvas,
        shot: Shot,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
    ) {
        val radius = 4f
        val path = Path().apply {
            addRoundRect(left, top, left + width, top + height, radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(path)

        val bitmap = imageLoader.load(shot.imageUri, (width * 2f).roundToInt())
        if (bitmap != null) {
            try {
                val scale = max(width / bitmap.width, height / bitmap.height)
                val drawnWidth = bitmap.width * scale
                val drawnHeight = bitmap.height * scale
                val destination = RectF(
                    left + (width - drawnWidth) / 2f,
                    top + (height - drawnHeight) / 2f,
                    left + (width + drawnWidth) / 2f,
                    top + (height + drawnHeight) / 2f,
                )
                canvas.drawBitmap(bitmap, null, destination, null)
            } finally {
                bitmap.recycle()
            }
        } else {
            canvas.drawRect(left, top, left + width, top + height, fill(PdfPalette.DARK_FRAME))
            val number = shot.shotNumber.ifBlank { "?" }
            val numberPaint = textPaint(18f, PdfPalette.FRAME_TEXT, bold = true)
            canvas.drawText(
                number,
                left + width / 2f - numberPaint.measureText(number) / 2f,
                centeredBaseline(numberPaint, top + height * 0.44f),
                numberPaint,
            )
            val hintPaint = textPaint(6f, PdfPalette.FRAME_MUTED)
            val hint = context.getString(R.string.export_no_image)
            canvas.drawText(
                hint,
                left + width / 2f - hintPaint.measureText(hint) / 2f,
                top + height * 0.44f + 12f,
                hintPaint,
            )
        }
        canvas.restore()

        canvas.drawRoundRect(
            RectF(left, top, left + width, top + height),
            radius,
            radius,
            stroke(PdfPalette.LINE, 0.5f),
        )
    }

    // ------------------------------------------------------------- Utilities

    private fun textPaint(
        size: Float,
        color: Int,
        bold: Boolean = false,
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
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

    private fun buildLayout(
        text: String,
        paint: TextPaint,
        width: Float,
        maxLines: Int,
        lineExtra: Float,
    ): StaticLayout? {
        if (text.isBlank() || width < 12f) return null
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.roundToInt())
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

    private object PdfPalette {
        const val PAPER = 0xFFF6F1E6.toInt()
        const val CARD = 0xFFFFFCF5.toInt()
        const val INK = 0xFF1E1C18.toInt()
        const val INK_SOFT = 0xFF4A463D.toInt()
        const val MUTED = 0xFF7B7466.toInt()
        const val LINE = 0xFFDCD2BE.toInt()
        const val SCENE_BG = 0xFFEFE3CC.toInt()
        const val AMBER = 0xFFE0A64A.toInt()
        const val AMBER_INK = 0xFF96651C.toInt()
        const val BADGE_TEXT = 0xFF2A1E07.toInt()
        const val DARK_FRAME = 0xFF27231C.toInt()
        const val FRAME_TEXT = 0xFFE9DCC0.toInt()
        const val FRAME_MUTED = 0xFFAFA38C.toInt()
    }

    companion object {
        const val PAGE_WIDTH = 842
        const val PAGE_HEIGHT = 595
        const val MARGIN = 28f

        private const val HEADER_LINE_Y = 72f
        private const val CONTENT_TOP = 82f
        private const val FOOTER_LINE_Y = 561f
        private const val FOOTER_TEXT_Y = 574f
        private const val CONTENT_BOTTOM = 549f
        private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN
        private const val CONTENT_HEIGHT = CONTENT_BOTTOM - CONTENT_TOP
        private const val HEADER_HEIGHT = 26f
        private const val ROW_GAP = 8f
        private const val CARD_GAP = 12f
        private const val MIN_CARD_HEIGHT = 96f
        private const val MAX_CARD_HEIGHT = 260f
    }
}
