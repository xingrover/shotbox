package com.shotbox.app.data.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Outcome of importing a gallery image into app-private storage. */
sealed interface ImageImportResult {

    /** The image is stored and [uri] is its FileProvider content URI. */
    data class Success(val uri: String) : ImageImportResult

    /** The source URI is no longer readable (stale grant / revoked permission). */
    data object PermissionDenied : ImageImportResult

    /** The source is not a supported image, and the original could not be kept. */
    data object UnsupportedFormat : ImageImportResult

    /** The source exceeds the 60 MB import limit, or decoding needs too much memory. */
    data object TooLarge : ImageImportResult

    /** Reading the source or writing into app storage failed. */
    data object StorageFailure : ImageImportResult

    /** The source stream was empty. */
    data object EmptyInput : ImageImportResult

    /** The import did not finish within [ImageStore.IMPORT_TIMEOUT_MS]. */
    data object Timeout : ImageImportResult

    /** Anything else, kept as a distinct state so callers never see a silent null. */
    data object Unknown : ImageImportResult
}

/**
 * Imports gallery images into app-private storage.
 *
 * The source URI is copied into a cache file *before* any decoding. Photo
 * Picker grants, cloud-backed streams and activity lifecycle changes therefore
 * cannot interrupt the actual decode. The copy is decoded (ImageDecoder on
 * API 28+, BitmapFactory + ExifInterface below), downscaled to a 1600px long
 * edge and re-encoded as JPEG q90. When both decoders reject the file but it
 * still looks like an image, the original bytes are kept verbatim so a HEIC /
 * HDR file is displayed by Coil instead of being dropped.
 */
class ImageStore(private val context: Context) {

    private val imagesDir: File
        get() = File(context.filesDir, IMAGE_DIR).also { it.mkdirs() }

    suspend fun importFromUri(source: Uri): ImageImportResult =
        try {
            withContext(Dispatchers.IO) {
                withTimeout(IMPORT_TIMEOUT_MS) { importInternal(source) }
            }
        } catch (timeout: TimeoutCancellationException) {
            Log.e(TAG, "Import timed out after ${IMPORT_TIMEOUT_MS}ms for $source", timeout)
            ImageImportResult.Timeout
        } catch (cancelled: CancellationException) {
            // The caller's scope was cancelled; never report it as an import error.
            throw cancelled
        } catch (security: SecurityException) {
            Log.e(TAG, "Permission denied while importing $source", security)
            ImageImportResult.PermissionDenied
        } catch (oom: OutOfMemoryError) {
            Log.e(TAG, "Out of memory while importing $source", oom)
            ImageImportResult.TooLarge
        } catch (io: IOException) {
            Log.e(TAG, "Storage failure while importing $source", io)
            ImageImportResult.StorageFailure
        } catch (invalid: IllegalArgumentException) {
            Log.e(TAG, "Unsupported or invalid image $source", invalid)
            ImageImportResult.UnsupportedFormat
        } catch (error: Throwable) {
            Log.e(TAG, "Unexpected failure while importing $source", error)
            ImageImportResult.Unknown
        }

    private suspend fun importInternal(source: Uri): ImageImportResult {
        var tempFile: File? = null
        var outputFile: File? = null
        var keepOutput = false
        try {
            val copy = copyToCache(source)
            if (copy is TempCopy.Failure) return copy.result
            copy as TempCopy.Copied
            tempFile = copy.file

            coroutineContext.ensureActive()
            val decoded = decodeBitmap(copy.file)
            coroutineContext.ensureActive()
            if (decoded == null) {
                Log.e(
                    TAG,
                    "Both decoders failed for ${copy.file.name} (${copy.mime}); " +
                        "falling back to the original bytes",
                )
                val salvaged = salvageOriginal(copy.file, copy.mime, copy.extension)
                outputFile = salvaged.file
                keepOutput = salvaged.file != null
                return salvaged.result
            }

            val jpeg = try {
                writeJpeg(decoded)
            } finally {
                decoded.recycle()
            }
            outputFile = jpeg
            coroutineContext.ensureActive()

            val uri = try {
                fileProviderUri(jpeg)
            } catch (error: Exception) {
                Log.e(TAG, "Unable to expose imported image via FileProvider", error)
                return ImageImportResult.StorageFailure
            }
            keepOutput = true
            Log.i(TAG, "Imported ${copy.extension} as ${jpeg.name} (${jpeg.length()} bytes)")
            return ImageImportResult.Success(uri)
        } finally {
            if (!keepOutput) outputFile?.delete()
            tempFile?.delete()
        }
    }

    // ------------------------------------------------------------ cache copy

    private suspend fun copyToCache(source: Uri): TempCopy {
        val metadata = readMetadata(source)
        if (metadata.size != null && metadata.size > MAX_INPUT_BYTES) {
            Log.e(TAG, "Rejected ${metadata.size} byte source (limit $MAX_INPUT_BYTES)")
            return TempCopy.Failure(ImageImportResult.TooLarge)
        }

        val mime = resolveMime(source, metadata.name)
        val extension = extensionOf(metadata.name)
            ?: extensionForMime(mime)
            ?: DEFAULT_EXTENSION
        val temp = File(context.cacheDir, "import_${UUID.randomUUID()}.$extension")
        var copied = false
        try {
            val stream = try {
                context.contentResolver.openInputStream(source)
            } catch (security: SecurityException) {
                Log.e(TAG, "openInputStream denied for $source", security)
                return TempCopy.Failure(ImageImportResult.PermissionDenied)
            } catch (notFound: FileNotFoundException) {
                Log.e(TAG, "openInputStream could not find $source", notFound)
                return TempCopy.Failure(ImageImportResult.PermissionDenied)
            }
            if (stream == null) {
                Log.e(TAG, "openInputStream returned null for $source")
                return TempCopy.Failure(ImageImportResult.EmptyInput)
            }

            var total = 0L
            stream.use { input ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(COPY_BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_INPUT_BYTES) {
                            Log.e(TAG, "Source exceeded $MAX_INPUT_BYTES bytes while copying")
                            return TempCopy.Failure(ImageImportResult.TooLarge)
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
            if (total == 0L) {
                Log.e(TAG, "Source stream was empty: $source")
                return TempCopy.Failure(ImageImportResult.EmptyInput)
            }
            copied = true
            return TempCopy.Copied(temp, mime, extension)
        } catch (security: SecurityException) {
            Log.e(TAG, "Permission denied while copying $source", security)
            return TempCopy.Failure(ImageImportResult.PermissionDenied)
        } catch (io: IOException) {
            Log.e(TAG, "I/O failure while copying $source", io)
            return TempCopy.Failure(ImageImportResult.StorageFailure)
        } finally {
            if (!copied) temp.delete()
        }
    }

    private fun readMetadata(source: Uri): SourceMetadata {
        return try {
            context.contentResolver.query(
                source,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use SourceMetadata(null, null)
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    cursor.getString(nameIndex)
                } else {
                    null
                }
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    cursor.getLong(sizeIndex)
                } else {
                    null
                }
                SourceMetadata(name, size)
            } ?: SourceMetadata(null, null)
        } catch (error: Exception) {
            Log.w(TAG, "Unable to read display name for $source", error)
            SourceMetadata(null, null)
        }
    }

    private fun resolveMime(source: Uri, name: String?): String? {
        val declared = try {
            context.contentResolver.getType(source)
        } catch (error: Exception) {
            Log.w(TAG, "Unable to read MIME type for $source", error)
            null
        }
        if (!declared.isNullOrBlank()) return declared.lowercase(Locale.US)
        val extension = extensionOf(name) ?: return null
        return MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(extension)
            ?.lowercase(Locale.US)
    }

    // --------------------------------------------------------------- decode

    private fun decodeBitmap(file: File): Bitmap? {
        var bitmap: Bitmap? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            bitmap = decodeWithImageDecoder(file)
        }
        if (bitmap == null) {
            bitmap = decodeWithBitmapFactory(file)
        }
        return bitmap?.let { scaleDown(it) }
    }

    /** API 28+: ImageDecoder handles HEIC/HEIF, EXIF orientation and HDR base frames. */
    private fun decodeWithImageDecoder(file: File): Bitmap? {
        return try {
            val source = ImageDecoder.createSource(file)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                // Hardware bitmaps cannot be rotated or compressed reliably.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val longEdge = max(width, height)
                if (width > 0 && height > 0 && longEdge > MAX_LONG_EDGE) {
                    val ratio = MAX_LONG_EDGE.toDouble() / longEdge
                    decoder.setTargetSize(
                        max(1, (width * ratio).roundToInt()),
                        max(1, (height * ratio).roundToInt()),
                    )
                }
            }
        } catch (oom: OutOfMemoryError) {
            Log.e(TAG, "ImageDecoder ran out of memory for ${file.name}", oom)
            null
        } catch (error: Exception) {
            Log.e(TAG, "ImageDecoder failed for ${file.name}", error)
            null
        }
    }

    /** API 26–27 fallback (also used when ImageDecoder rejects the file). */
    private fun decodeWithBitmapFactory(file: File): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            FileInputStream(file).use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                Log.e(TAG, "BitmapFactory found no image bounds in ${file.name}")
                return null
            }

            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(
                    bounds.outWidth,
                    bounds.outHeight,
                    MAX_LONG_EDGE,
                )
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var decoded = FileInputStream(file).use {
                BitmapFactory.decodeStream(it, null, options)
            }
            if (decoded == null) {
                Log.e(TAG, "BitmapFactory returned null for ${file.name}")
                return null
            }

            val rotation = readExifRotation(file)
            if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                val rotated = Bitmap.createBitmap(
                    decoded,
                    0,
                    0,
                    decoded.width,
                    decoded.height,
                    matrix,
                    true,
                )
                if (rotated !== decoded) {
                    decoded.recycle()
                    decoded = rotated
                }
            }
            decoded
        } catch (oom: OutOfMemoryError) {
            Log.e(TAG, "BitmapFactory ran out of memory for ${file.name}", oom)
            null
        } catch (error: Exception) {
            Log.e(TAG, "BitmapFactory failed for ${file.name}", error)
            null
        }
    }

    private fun readExifRotation(file: File): Int {
        return try {
            val exif = ExifInterface(file.absolutePath)
            when (
                exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (error: Exception) {
            Log.w(TAG, "Unable to read EXIF orientation for ${file.name}", error)
            0
        }
    }

    private fun scaleDown(bitmap: Bitmap): Bitmap {
        val longEdge = max(bitmap.width, bitmap.height)
        if (longEdge <= MAX_LONG_EDGE) return bitmap
        val ratio = MAX_LONG_EDGE.toFloat() / longEdge
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            max(1, (bitmap.width * ratio).roundToInt()),
            max(1, (bitmap.height * ratio).roundToInt()),
            true,
        )
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    // -------------------------------------------------------------- persist

    private fun writeJpeg(source: Bitmap): File {
        val destination = File(
            imagesDir,
            "shot_${System.currentTimeMillis()}_${UUID.randomUUID()}.jpg",
        )
        var composite: Bitmap? = null
        try {
            var bitmap = source
            if (source.hasAlpha()) {
                // JPEG has no alpha channel; composite transparency onto white.
                composite = Bitmap.createBitmap(
                    source.width,
                    source.height,
                    Bitmap.Config.ARGB_8888,
                )
                Canvas(composite).apply {
                    drawColor(Color.WHITE)
                    drawBitmap(source, 0f, 0f, null)
                }
                bitmap = composite
            }
            FileOutputStream(destination).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                    throw IOException("JPEG compression failed")
                }
            }
            if (destination.length() <= 0L) {
                throw IOException("JPEG output was empty")
            }
            return destination
        } catch (error: Throwable) {
            destination.delete()
            throw error
        } finally {
            composite?.recycle()
        }
    }

    /** Last resort: keep the original bytes so the image still reaches Coil. */
    private fun salvageOriginal(
        temp: File,
        mime: String?,
        extension: String,
    ): Salvaged {
        if (!isImage(mime, extension)) {
            Log.e(TAG, "Decoders failed and ${temp.name} is not recognized as an image")
            return Salvaged(ImageImportResult.UnsupportedFormat, null)
        }

        val destination = File(
            imagesDir,
            "shot_${System.currentTimeMillis()}_${UUID.randomUUID()}.$extension",
        )
        return try {
            if (!temp.renameTo(destination)) {
                temp.inputStream().use { input ->
                    FileOutputStream(destination).use { output -> input.copyTo(output) }
                }
                temp.delete()
            }
            if (!destination.exists() || destination.length() <= 0L) {
                Log.e(TAG, "Original fallback produced an empty file")
                destination.delete()
                return Salvaged(ImageImportResult.StorageFailure, null)
            }
            val uri = fileProviderUri(destination)
            Log.e(
                TAG,
                "Kept original .$extension file (${destination.length()} bytes) after decode failures",
            )
            Salvaged(ImageImportResult.Success(uri), destination)
        } catch (security: SecurityException) {
            Log.e(TAG, "Permission denied while keeping original image", security)
            destination.delete()
            Salvaged(ImageImportResult.PermissionDenied, null)
        } catch (io: IOException) {
            Log.e(TAG, "Unable to keep original image", io)
            destination.delete()
            Salvaged(ImageImportResult.StorageFailure, null)
        } catch (error: Exception) {
            Log.e(TAG, "Unexpected failure while keeping original image", error)
            destination.delete()
            Salvaged(ImageImportResult.Unknown, null)
        }
    }

    /**
     * Copies a pre-sized bundled JPEG from assets into app-private storage
     * without decoding or re-compressing it. Returns a FileProvider URI.
     */
    suspend fun importFromAsset(assetPath: String): String? = withContext(Dispatchers.IO) {
        var destination: File? = null
        try {
            val fileName = assetPath.substringAfterLast('/')
            if (fileName.isBlank()) return@withContext null
            destination = File(
                imagesDir,
                "sample_${UUID.randomUUID()}_$fileName",
            )
            val outputFile = destination
            context.assets.open(assetPath).use { input ->
                FileOutputStream(outputFile).use { output ->
                    input.copyTo(output)
                }
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outputFile,
            ).toString()
        } catch (cancelled: CancellationException) {
            destination?.delete()
            throw cancelled
        } catch (_: Exception) {
            destination?.delete()
            null
        }
    }

    /**
     * Compresses [bitmap] to a q90 JPEG in app-private storage and returns its
     * FileProvider URI, or null when compression/writing fails.
     *
     * The caller owns [bitmap] and is responsible for recycling it; this method
     * never recycles its input. JPEG has no alpha, so the caller must composite
     * transparency onto a concrete colour first.
     */
    suspend fun saveBitmap(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        var destination: File? = null
        try {
            if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
                return@withContext null
            }
            val outputFile = File(
                imagesDir,
                "draw_${System.currentTimeMillis()}_${UUID.randomUUID()}.jpg",
            )
            destination = outputFile
            FileOutputStream(outputFile).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                    throw IOException("JPEG compression failed")
                }
            }
            if (outputFile.length() <= 0L) {
                throw IOException("JPEG output was empty")
            }
            fileProviderUri(outputFile)
        } catch (cancelled: CancellationException) {
            destination?.delete()
            throw cancelled
        } catch (error: Throwable) {
            Log.e(TAG, "Unable to persist hand-drawn bitmap", error)
            destination?.delete()
            null
        }
    }

    // -------------------------------------------------------------- helpers

    private fun fileProviderUri(file: File): String =
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        ).toString()

    private fun calculateInSampleSize(width: Int, height: Int, targetLongEdge: Int): Int {
        var sampleSize = 1
        while (max(width, height) / sampleSize > targetLongEdge * 2) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun isImage(mime: String?, extension: String): Boolean =
        mime?.startsWith("image/") == true || extension in IMAGE_EXTENSIONS

    private fun extensionOf(name: String?): String? {
        if (name.isNullOrBlank()) return null
        val raw = name.substringAfterLast('.', "").lowercase(Locale.US)
        val clean = raw.filter { it.isLetterOrDigit() }
        return clean.takeIf { it.isNotEmpty() && it.length <= MAX_EXTENSION_LENGTH }
    }

    private fun extensionForMime(mime: String?): String? {
        if (mime.isNullOrBlank()) return null
        MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
            ?.lowercase(Locale.US)
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        return when (mime) {
            "image/jpeg" -> "jpg"
            "image/heic" -> "heic"
            "image/heif" -> "heif"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "image/avif" -> "avif"
            else -> null
        }
    }

    private data class SourceMetadata(val name: String?, val size: Long?)

    private sealed interface TempCopy {
        data class Copied(
            val file: File,
            val mime: String?,
            val extension: String,
        ) : TempCopy

        data class Failure(val result: ImageImportResult) : TempCopy
    }

    private data class Salvaged(val result: ImageImportResult, val file: File?)

    companion object {
        private const val TAG = "ShotBoxImage"
        private const val IMAGE_DIR = "images"
        private const val JPEG_QUALITY = 90
        private const val MAX_LONG_EDGE = 1600
        private const val MAX_INPUT_BYTES = 60L * 1024L * 1024L
        private const val IMPORT_TIMEOUT_MS = 25_000L
        private const val COPY_BUFFER_SIZE = 64 * 1024
        private const val MAX_EXTENSION_LENGTH = 8
        private const val DEFAULT_EXTENSION = "bin"
        private val IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "heic", "heif",
            "gif", "bmp", "avif", "dng", "tif", "tiff",
        )
    }
}
