package com.shotbox.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Small, defensive image loader used by the PDF / long image painters.
 *
 * - prefers ImageDecoder (software allocator, HEIC/HDR aware) on API 28+
 * - falls back to BitmapFactory with `inSampleSize`
 * - never keeps a bitmap longer than 1600px
 * - accepts `content://`, `file://` and plain absolute paths (older seeds)
 * - returns null instead of crashing when a reference image is missing
 *
 * Callers own the returned bitmap and must recycle it once drawn.
 */
/** Decodes export reference images; replaceable in unit tests. */
internal interface ExportBitmapSource {
    fun load(uriString: String?, targetWidthPx: Int): Bitmap?
}

internal class ExportImageLoader(private val context: Context) : ExportBitmapSource {

    override fun load(uriString: String?, targetWidthPx: Int): Bitmap? {
        val raw = uriString?.trim().orEmpty()
        if (raw.isEmpty()) return null

        var decoded: Bitmap? = null
        return try {
            val uri = Uri.parse(raw)
            decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                decodeWithImageDecoder(uri)
            } else {
                null
            }
            if (decoded == null) {
                decoded = decodeWithBitmapFactory(uri, targetWidthPx)
            }
            decoded = decoded?.let { downscaleIfNeeded(it) }
            decoded
        } catch (oom: OutOfMemoryError) {
            decoded?.recycle()
            Log.w(TAG, "Reference image is too large, using placeholder", oom)
            null
        } catch (exception: Exception) {
            decoded?.recycle()
            Log.w(TAG, "Unable to decode reference image", exception)
            null
        }
    }

    /**
     * ImageDecoder understands HEIC/HEIF, EXIF orientation and HDR base frames
     * that BitmapFactory may reject. A software bitmap is required so the PDF
     * canvas can draw it and callers can recycle it.
     */
    private fun decodeWithImageDecoder(uri: Uri): Bitmap? {
        val source = createDecoderSource(uri) ?: return null
        return try {
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                if (width > 0 && height > 0) {
                    val longEdge = max(width, height)
                    if (longEdge > MAX_LONG_EDGE) {
                        val ratio = MAX_LONG_EDGE.toDouble() / longEdge
                        decoder.setTargetSize(
                            max(1, (width * ratio).roundToInt()),
                            max(1, (height * ratio).roundToInt()),
                        )
                    }
                }
            }
        } catch (oom: OutOfMemoryError) {
            Log.w(TAG, "ImageDecoder ran out of memory for $uri", oom)
            null
        } catch (error: Exception) {
            Log.w(TAG, "ImageDecoder failed for $uri", error)
            null
        }
    }

    private fun createDecoderSource(uri: Uri): ImageDecoder.Source? {
        return try {
            when (uri.scheme?.lowercase(Locale.US)) {
                null, "file" -> uri.path?.let { ImageDecoder.createSource(File(it)) }
                else -> ImageDecoder.createSource(context.contentResolver, uri)
            }
        } catch (error: Exception) {
            Log.w(TAG, "Unable to open ImageDecoder source for $uri", error)
            null
        }
    }

    private fun decodeWithBitmapFactory(uri: Uri, targetWidthPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, targetWidthPx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return openStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    }

    private fun downscaleIfNeeded(bitmap: Bitmap): Bitmap {
        val longEdge = max(bitmap.width, bitmap.height)
        if (longEdge <= MAX_LONG_EDGE) return bitmap
        val ratio = MAX_LONG_EDGE.toFloat() / longEdge
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            max(1, (bitmap.width * ratio).roundToInt()),
            max(1, (bitmap.height * ratio).roundToInt()),
            true,
        )
        if (scaled !== bitmap) {
            bitmap.recycle()
        }
        return scaled
    }

    private fun openStream(uri: Uri): InputStream? = when (uri.scheme?.lowercase(Locale.US)) {
        null, "file" -> uri.path?.let { FileInputStream(File(it)) }
        else -> context.contentResolver.openInputStream(uri)
    }

    /**
     * Picks a power of two that leaves the long edge somewhat larger than the
     * target box so cropping still looks sharp without decoding the full image.
     */
    private fun sampleSizeFor(width: Int, height: Int, targetWidthPx: Int): Int {
        val target = (targetWidthPx.coerceAtLeast(64) * 2).coerceAtMost(MAX_LONG_EDGE)
        var sampleSize = 1
        while (max(width, height) / (sampleSize * 2) >= target) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private companion object {
        const val TAG = "ExportImageLoader"
        const val MAX_LONG_EDGE = 1600
    }
}
