package com.shotbox.app.export

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import com.shotbox.app.R
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.domain.model.ShotOrder
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Entry point for every export. The public API is frozen by
 * docs/ARCHITECTURE.md; additional helpers below only build on top of it.
 *
 * All file/bitmap work happens on [Dispatchers.IO] (or Default for preview
 * bitmaps); the Compose layer simply awaits the returned File.
 */
class ExportManager(context: Context) {

    private val appContext: Context = context.applicationContext
    private val shareContext: Context = context
    private val imageLoader = ExportImageLoader(appContext)

    // ------------------------------------------------------------------- PDF

    suspend fun exportPdf(detail: ProjectDetail, options: ExportOptions): File =
        withContext(Dispatchers.IO) {
            val pages = ExportPaging.paginate(detail.exportScenes(options.order).map { it.shots.size })
            if (pages.isEmpty()) throw IOException("No shots to export")

            val timestamp = System.currentTimeMillis()
            val file = newExportFile(
                detail = detail,
                suffixRes = R.string.export_file_suffix_pdf,
                timestamp = timestamp,
                extension = "pdf",
            )
            try {
                val renderer = PdfStoryboardRenderer(
                    context = appContext,
                    options = options,
                    exportedAt = timestamp,
                    imageLoader = imageLoader,
                )
                val document = PdfDocument()
                try {
                    pages.indices.forEach { pageIndex ->
                        val info = PdfDocument.PageInfo.Builder(
                            PdfStoryboardRenderer.PAGE_WIDTH,
                            PdfStoryboardRenderer.PAGE_HEIGHT,
                            pageIndex + 1,
                        ).create()
                        val page = document.startPage(info)
                        renderer.drawPage(page.canvas, detail, pages, pageIndex)
                        document.finishPage(page)
                    }
                    FileOutputStream(file).use { document.writeTo(it) }
                } finally {
                    document.close()
                }
                file
            } catch (cancelled: CancellationException) {
                file.delete()
                throw cancelled
            } catch (error: Throwable) {
                file.delete()
                throw IOException("PDF export failed", error)
            }
        }

    // ------------------------------------------------------------ Long image

    suspend fun exportLongImage(detail: ProjectDetail, options: ExportOptions): File =
        withContext(Dispatchers.IO) {
            if (detail.exportScenes(options.order).isEmpty()) throw IOException("No shots to export")

            val timestamp = System.currentTimeMillis()
            val file = newExportFile(
                detail = detail,
                suffixRes = R.string.export_file_suffix_image,
                timestamp = timestamp,
                extension = "png",
            )
            try {
                LongImageExporter(
                    context = appContext,
                    options = options,
                    exportedAt = timestamp,
                    imageLoader = imageLoader,
                ).write(detail, file)
                file
            } catch (cancelled: CancellationException) {
                file.delete()
                throw cancelled
            } catch (error: Throwable) {
                file.delete()
                throw IOException("Long image export failed", error)
            }
        }

    // ------------------------------------------------------------- Plain text

    fun exportPlainText(detail: ProjectDetail, options: ExportOptions): String =
        PlainTextExporter(appContext, options).build(detail)

    // ----------------------------------------------------------------- Share

    fun shareFile(file: File, mimeType: String) {
        require(file.exists()) { "Export file does not exist: ${file.absolutePath}" }
        val uri = FileProvider.getUriForFile(shareContext, FILE_PROVIDER_AUTHORITY, file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        launchChooser(send)
    }

    fun shareText(text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        launchChooser(send)
    }

    // --------------------------------------------------------------- Preview

    fun pageCount(detail: ProjectDetail, order: ShotOrder = ShotOrder.SCENE): Int =
        ExportPaging.paginate(detail.exportScenes(order).map { it.shots.size }).size

    /** `2.39:1 · 3 场 · 12 镜 · 总时长 00:30.0` */
    fun summary(detail: ProjectDetail): String =
        ExportLabels(appContext).totalStats(detail)

    /**
     * Renders a real page thumbnail with the PDF painter. The screen shows it
     * as the WYSIWYG preview; returning null simply falls back to a spinner.
     */
    suspend fun renderPagePreview(
        detail: ProjectDetail,
        options: ExportOptions,
        pageIndex: Int,
        scale: Float = 1.45f,
    ): Bitmap? = withContext(Dispatchers.Default) {
        try {
            val pages = ExportPaging.paginate(detail.exportScenes(options.order).map { it.shots.size })
            if (pages.isEmpty()) return@withContext null
            val safeIndex = pageIndex.coerceIn(0, pages.lastIndex)
            PdfStoryboardRenderer(
                context = appContext,
                options = options,
                exportedAt = System.currentTimeMillis(),
                imageLoader = imageLoader,
            ).renderBitmap(detail, pages, safeIndex, scale)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            null
        }
    }

    // ------------------------------------------------------------- Internals

    private fun newExportFile(
        detail: ProjectDetail,
        @StringRes suffixRes: Int,
        timestamp: Long,
        extension: String,
    ): File {
        val folder = File(appContext.cacheDir, EXPORT_DIRECTORY)
        if (!folder.isDirectory && !folder.mkdirs()) {
            throw IOException("Unable to create export directory")
        }
        val suffix = appContext.getString(suffixRes)
        return File(
            folder,
            ExportPaging.buildFileName(detail.project.name, suffix, timestamp, extension),
        )
    }

    private fun launchChooser(send: Intent) {
        val chooser = Intent.createChooser(
            send,
            appContext.getString(R.string.export_share_chooser),
        )
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (shareContext !is Activity) {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        shareContext.startActivity(chooser)
    }

    private companion object {
        const val FILE_PROVIDER_AUTHORITY = "com.shotbox.app.fileprovider"
        const val EXPORT_DIRECTORY = "exports"
    }
}
