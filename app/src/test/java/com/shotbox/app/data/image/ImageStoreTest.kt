package com.shotbox.app.data.image

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Robolectric coverage for the image import path that a real Photo Picker
 * exercises: a `content://` FileProvider URI is read, copied, decoded and
 * persisted as a JPEG. No device is involved.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class ImageStoreTest {

    private lateinit var context: Context
    private lateinit var store: ImageStore
    private lateinit var imagesDir: File
    private lateinit var cacheDir: File

    @Before
    fun setUp() {
        // FileProvider caches its parsed path strategy in a static map keyed by
        // authority. Robolectric gives every test a different data directory,
        // so a strategy from an earlier test would reject this test's files.
        clearFileProviderPathCache()

        context = ApplicationProvider.getApplicationContext()
        store = ImageStore(context)
        imagesDir = File(context.filesDir, "images")
        imagesDir.deleteRecursively()
        imagesDir.mkdirs()
        cacheDir = context.cacheDir
    }

    @After
    fun tearDown() {
        // Do not leave this test's temp path strategy for later test classes.
        clearFileProviderPathCache()
    }

    private fun clearFileProviderPathCache() {
        try {
            val field = FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            (field.get(null) as? MutableMap<*, *>)?.clear()
        } catch (_: Exception) {
            // Reflective reset is a test-only convenience; failing to clear it
            // must not make the production import path fail.
        }
    }

    @Test
    fun importsPngContentUriAsDownscaledJpeg() = runBlocking {
        val source = createPng(width = 2400, height = 1200)
        val uri = contentUri(source)

        val result = store.importFromUri(uri)

        assertTrue("Expected Success but got $result", result is ImageImportResult.Success)
        val success = result as ImageImportResult.Success
        assertTrue("expected a FileProvider URI: ${success.uri}", success.uri.startsWith("content://"))
        assertTrue(
            "expected the app FileProvider authority: ${success.uri}",
            success.uri.contains("fileprovider"),
        )

        val outputs = imagesDir.listFiles { file -> file.isFile && file.name.startsWith("shot_") }
            .orEmpty()
        assertEquals("expected exactly one imported image", 1, outputs.size)
        val output = outputs.single()
        assertTrue("output file was deleted: ${output.absolutePath}", output.exists())
        assertTrue("output file is empty", output.length() > 0L)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(output.absolutePath, bounds)
        assertTrue("decoded JPEG has no bounds", bounds.outWidth > 0 && bounds.outHeight > 0)
        val longEdge = maxOf(bounds.outWidth, bounds.outHeight)
        assertTrue("long edge $longEdge exceeds 1600", longEdge <= 1600)
        assertEquals(
            "aspect ratio should be preserved",
            2.0,
            bounds.outWidth.toDouble() / bounds.outHeight.toDouble(),
            0.05,
        )
    }

    @Test
    fun corruptImageDoesNotCrashAndFallsBackOrIsRejected() = runBlocking {
        val source = File(cacheDir, "broken-${System.nanoTime()}.png")
        val contents = "this is definitely not a portable network graphic"
        source.writeText(contents)

        // FileProvider reports image/png from the extension, so the "keep the
        // original" fallback is expected; UnsupportedFormat is the acceptable
        // alternative if a future decoder rejects it before the fallback.
        val result = store.importFromUri(contentUri(source))

        when (result) {
            is ImageImportResult.Success -> {
                assertTrue(result.uri.startsWith("content://"))
                val kept = imagesDir.listFiles { file ->
                    file.isFile && file.name.startsWith("shot_") && file.extension == "png"
                }.orEmpty()
                assertEquals("fallback did not keep the original .png", 1, kept.size)
                assertEquals(contents, kept.single().readText())
            }

            ImageImportResult.UnsupportedFormat -> Unit

            else -> fail("Unexpected result for a corrupt image: $result")
        }
    }

    private fun createPng(width: Int, height: Int): File {
        val file = File(cacheDir, "source-${System.nanoTime()}.png")
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(Color.rgb(180, 60, 40))
        FileOutputStream(file).use { output ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
        bitmap.recycle()
        return file
    }

    private fun contentUri(file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
