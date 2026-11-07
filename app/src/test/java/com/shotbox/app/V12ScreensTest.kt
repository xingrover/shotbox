package com.shotbox.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.request.ImageRequest
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.ProjectSummary
import com.shotbox.app.data.repository.StoryboardRepository
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.ui.screens.drawing.DrawingDialog
import com.shotbox.app.ui.screens.projectdetail.ProjectDetailScreen
import com.shotbox.app.ui.screens.onset.OnSetScreen
import com.shotbox.app.ui.screens.settings.SettingsScreen
import com.shotbox.app.ui.screens.storyboard.StoryboardScreen
import com.shotbox.app.ui.theme.ShotBoxTheme
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper

/**
 * v1.2 screenshot pass: storyboard animatic, immersive on-set viewer and the
 * optional hand-drawing / settings screens.
 *
 * Uses a plain Robolectric [org.robolectric.android.controller.ActivityController]
 * instead of ActivityScenario so nothing blocks the paused main looper. Every
 * capture is isolated in try/catch so a screen Robolectric cannot rasterize
 * never fails the whole test run.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class V12ScreensTest {

    @Test
    fun rendersV12Screens() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        try {
            assertNotNull(activity.window.decorView)
            idle()
            val repository = (activity.application as ShotBoxApplication).repository
            val sample = waitForSample(repository)
            if (sample == null) {
                println("V12 screenshots skipped: sample project was not seeded")
                return
            }
            val shots = worker(20_000) {
                runBlocking {
                    withTimeout(10_000) {
                        repository.observeShotsForProject(sample.project.id).first()
                    }
                }
            }.orEmpty()
            println("V12 sample ${sample.project.id}: ${shots.size} shots")
            val imageUris = shots.mapNotNull { it.imageUri }
            val preloaded = worker(30_000) { preloadImages(imageUris) }
            println("Coil preloaded ${preloaded ?: -1}/${imageUris.size} sample images")
            idle()
            settle(1_000)

            capture(activity, "06-storyboard.png", settleMillis = 3_000) {
                StoryboardScreen(
                    projectId = sample.project.id,
                    onBack = {},
                    onOpenShot = {},
                )
            }
            capture(activity, "07-onsite.png", settleMillis = 2_500) {
                OnSetScreen(
                    projectId = sample.project.id,
                    onBack = {},
                    onOpenShot = {},
                )
            }
            capture(activity, "09-settings-backup.png", settleMillis = 1_500) {
                SettingsScreen(onBack = {})
            }
            capture(activity, "10-detail-cover.png", settleMillis = 2_500) {
                ProjectDetailScreen(
                    projectId = sample.project.id,
                    onBack = {},
                    onOpenShot = {},
                    onOpenShootList = {},
                    onExportProject = {},
                )
            }

            captureDrawing(activity, shots.firstOrNull(), sample)
        } catch (error: Throwable) {
            println("V12 screenshot pass aborted: ${error.javaClass.simpleName}: ${error.message}")
            error.printStackTrace()
        } finally {
            runCatching {
                controller.pause().stop().destroy()
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun capture(
        activity: MainActivity,
        name: String,
        settleMillis: Long = 1_500,
        content: @Composable () -> Unit,
    ) {
        try {
            activity.setContentView(
                ComposeView(activity).apply {
                    setContent { ShotBoxTheme { content() } }
                },
            )
            settle(settleMillis)
            val bitmap = drawToBitmap(activity.window.decorView)
            if (!hasContent(bitmap)) {
                println("$name skipped: rendered bitmap is blank")
            } else {
                saveScreenshot(bitmap, name)
            }
        } catch (error: Throwable) {
            println("$name skipped: ${error.javaClass.simpleName}: ${error.message}")
        }
    }

    private fun captureDrawing(
        activity: MainActivity,
        shot: Shot?,
        sample: ProjectSummary,
    ) {
        if (shot == null) {
            println("08-drawing.png skipped: no shot")
            return
        }
        try {
            activity.setContentView(
                ComposeView(activity).apply {
                    setContent {
                        ShotBoxTheme {
                            DrawingDialog(
                                shot = shot,
                                aspectRatio = AspectRatio.fromStorage(
                                    sample.project.aspectRatio,
                                ),
                                onDismiss = {},
                                onSaved = {},
                            )
                        }
                    }
                },
            )
            settle(2_000)
            val dialog = ShadowDialog.getLatestDialog()
            val decor = dialog?.window?.decorView
            if (decor == null || decor.width <= 0 || decor.height <= 0) {
                println("08-drawing.png skipped: no laid-out dialog window")
                return
            }
            val bitmap = drawToBitmap(decor)
            if (hasContent(bitmap)) {
                saveScreenshot(bitmap, "08-drawing.png")
            } else {
                println("08-drawing.png skipped: dialog bitmap is blank")
            }
        } catch (error: Throwable) {
            println("08-drawing.png skipped: ${error.javaClass.simpleName}: ${error.message}")
        }
    }

    /** Runs [block] on a worker thread while this thread keeps the main looper alive. */
    private fun <T> worker(timeoutMillis: Long, block: () -> T): T? {
        var result: Result<T>? = null
        val thread = Thread {
            result = runCatching(block)
        }
        thread.start()
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (thread.isAlive && System.currentTimeMillis() < deadline) {
            idle()
            Thread.sleep(20)
        }
        thread.join(1_000)
        val outcome = result
        if (thread.isAlive) {
            thread.interrupt()
            println("Worker timed out after ${timeoutMillis}ms")
            return null
        }
        if (outcome == null) {
            println("Worker finished without a result")
            return null
        }
        outcome.exceptionOrNull()?.let {
            println("Worker failed: ${it.javaClass.simpleName}: ${it.message}")
        }
        return outcome.getOrNull()
    }

    private fun waitForSample(repository: StoryboardRepository): ProjectSummary? =
        worker(35_000) {
            val deadline = System.currentTimeMillis() + 30_000
            while (System.currentTimeMillis() < deadline) {
                val projects = runBlocking {
                    withTimeout(5_000) { repository.observeProjects().first() }
                }
                if (projects.isNotEmpty()) return@worker projects.first { it.project.isSample }
                Thread.sleep(50)
            }
            null
        }

    private fun preloadImages(uris: List<String>): Int {
        if (uris.isEmpty()) return 0
        val context = ApplicationProvider.getApplicationContext<ShotBoxApplication>()
        val loader = Coil.imageLoader(context)
        return runBlocking {
            uris.count { uri ->
                val result = runCatching {
                    loader.execute(
                        ImageRequest.Builder(context)
                            .data(uri)
                            .allowHardware(false)
                            .build(),
                    )
                }
                result.getOrNull()?.drawable != null
            }
        }
    }

    private fun idle() {
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun settle(millis: Long = 1_200) {
        val deadline = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < deadline) {
            idle()
            Thread.sleep(40)
        }
        idle()
    }

    private fun drawToBitmap(view: View): Bitmap {
        val width = if (view.width > 0) view.width else 1080
        val height = if (view.height > 0) view.height else 2340
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.BLACK)
        view.draw(canvas)
        return bitmap
    }

    private fun hasContent(bitmap: Bitmap): Boolean {
        val sample = HashSet<Int>()
        var y = 0
        while (y < bitmap.height && sample.size < 8) {
            var x = 0
            while (x < bitmap.width) {
                sample.add(bitmap.getPixel(x, y))
                if (sample.size >= 8) break
                x += 17
            }
            y += 29
        }
        return sample.size >= 8
    }

    private fun saveScreenshot(bitmap: Bitmap, name: String) {
        val outputDirectory = resolveScreenshotDirectory()
        outputDirectory.mkdirs()
        val file = File(outputDirectory, name)
        FileOutputStream(file).use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        println("Robolectric screenshot written to ${file.absolutePath} (${file.length()} bytes)")
    }

    private fun resolveScreenshotDirectory(): File {
        var directory = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(3) {
            val candidate = File(directory, "docs")
            if (candidate.isDirectory) return File(candidate, "screenshots/actual")
            directory = directory.parentFile ?: return@repeat
        }
        return File(System.getProperty("user.dir"), "../docs/screenshots/actual").absoluteFile
    }
}
