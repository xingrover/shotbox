package com.shotbox.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.request.ImageRequest
import com.shotbox.app.data.local.relation.ProjectSummary
import com.shotbox.app.data.repository.StoryboardRepository
import com.shotbox.app.ui.screens.export.ExportScreen
import com.shotbox.app.ui.screens.projectdetail.ProjectDetailScreen
import com.shotbox.app.ui.screens.shotedit.ShotEditScreen
import com.shotbox.app.ui.screens.shootlist.ShootListScreen
import com.shotbox.app.ui.theme.ShotBoxTheme
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * First-launch smoke test without a device.
 *
 * Boots [MainActivity] under Robolectric, waits for the Room seed, asserts the
 * bundled sample project is intact, preloads the 8 bundled reference images
 * through Coil and renders screenshots of the main screens into
 * `docs/screenshots/actual/`. Robolectric rendering is a stand-in for a real
 * device, not a replacement for one.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class AppSmokeTest {

    @Test
    fun firstLaunchSeedsSampleProjectAndRendersMainScreens() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull("MainActivity content view was not created", activity.window.decorView)
                idle()
                assertTrue(
                    "decorView has no children",
                    (activity.window.decorView as ViewGroup).childCount > 0,
                )
            }

            val repository = repository()
            idle()
            val sample = waitForSample(repository)
            assertEquals("30 秒城市短片", sample.project.name)
            assertEquals(3, sample.sceneCount)
            assertEquals(12, sample.shotCount)
            assertEquals(30, sample.totalDuration)
            assertEquals(6, sample.doneCount)

            val shots = runBlocking {
                withTimeout(5_000) { repository.observeShotsForProject(sample.project.id).first() }
            }
            assertEquals(12, shots.size)
            val imageUris = shots.mapNotNull { it.imageUri }
            assertEquals("sample project should have 8 bundled reference images", 8, imageUris.size)

            // Warm Coil's memory cache so the async thumbnails have a chance to
            // appear in the screenshots. On a device this happens during scroll.
            val preloaded = preloadImages(imageUris)
            println("Coil preloaded $preloaded/${imageUris.size} sample images")

            // Let Room / Compose settle before drawing the start screen.
            idle()
            settle()
            scenario.onActivity { activity ->
                val bitmap = drawToBitmap(activity.window.decorView)
                assertTrue("01-projects.png looks blank", hasContent(bitmap))
                saveScreenshot(bitmap, "01-projects.png")
            }

            val firstShotId = shots.first().id
            scenario.capture("02-detail.png") {
                ProjectDetailScreen(
                    projectId = sample.project.id,
                    onBack = {},
                    onOpenShot = {},
                    onOpenShootList = {},
                    onExportProject = {},
                )
            }
            scenario.capture("03-shot-edit.png") {
                ShotEditScreen(shotId = firstShotId, onBack = {})
            }
            scenario.capture("04-shoot-list.png") {
                ShootListScreen(projectId = sample.project.id, onBack = {})
            }
            scenario.capture("05-export.png", settleMillis = 4_000) {
                ExportScreen(projectId = sample.project.id, onBack = {})
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun ActivityScenario<MainActivity>.capture(
        name: String,
        settleMillis: Long = 1_200,
        content: @Composable () -> Unit,
    ) {
        onActivity { activity ->
            activity.setContentView(
                ComposeView(activity).apply {
                    setContent { ShotBoxTheme { content() } }
                },
            )
        }
        settle(settleMillis)
        onActivity { activity ->
            val bitmap = drawToBitmap(activity.window.decorView)
            assertTrue("$name looks blank", hasContent(bitmap))
            saveScreenshot(bitmap, name)
        }
    }

    private fun repository(): StoryboardRepository {
        val application = ApplicationProvider.getApplicationContext<ShotBoxApplication>()
        return application.repository
    }

    private fun waitForSample(repository: StoryboardRepository): ProjectSummary {
        val deadline = System.currentTimeMillis() + 30_000
        var lastError: Throwable? = null
        while (System.currentTimeMillis() < deadline) {
            idle()
            val projects = try {
                runBlocking { withTimeout(5_000) { repository.observeProjects().first() } }
            } catch (error: Throwable) {
                lastError = error
                emptyList()
            }
            if (projects.isNotEmpty()) {
                return projects.first { it.project.isSample }
            }
            Thread.sleep(50)
        }
        throw AssertionError("Sample project was not seeded within 30s", lastError)
    }

    private fun preloadImages(uris: List<String>): Int {
        if (uris.isEmpty()) return 0
        val context = ApplicationProvider.getApplicationContext<Context>()
        val loader = Coil.imageLoader(context)
        return runBlocking {
            uris.count { uri ->
                // Only warms Coil's cache for prettier screenshots; never let a
                // stalled image decode (or a paused Robolectric looper) hang CI.
                val result = runCatching {
                    withTimeoutOrNull(2_500) {
                        loader.execute(
                            ImageRequest.Builder(context)
                                .data(uri)
                                .allowHardware(false)
                                .build(),
                        )
                    }
                }
                val drawable = result.getOrNull()?.drawable
                println("Coil load $uri -> ${result.exceptionOrNull() ?: drawable?.javaClass?.simpleName}")
                drawable != null
            }
        }
    }

    private fun idle() {
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** Advances main-thread work and gives real background threads time to finish. */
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
        // Gradle runs test workers from the module directory (app/).
        return File(System.getProperty("user.dir"), "../docs/screenshots/actual").absoluteFile
    }
}
