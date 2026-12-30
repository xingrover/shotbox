package com.shotbox.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.SceneWithShots
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.ShotStatus
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.6: the long-image cover must follow the project's editable cover — the
 * custom photo when one is set, otherwise the light generated poster — instead
 * of a fixed colour block.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class LongImageCoverTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun coverUsesCustomCoverPhotoWhenSet() {
        val photoUri = "content://com.shotbox.app.fileprovider/images/cover_custom.png"
        val requested = ArrayList<String?>()
        // The real loader decodes via ImageDecoder, which Robolectric shadows
        // out; a fake source returns a solid magenta frame and records the URI.
        val fakeLoader = object : ExportBitmapSource {
            override fun load(uriString: String?, targetWidthPx: Int): Bitmap? {
                requested += uriString
                if (uriString != photoUri) return null
                return Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(Color.MAGENTA)
                }
            }
        }

        val output = File(context.cacheDir, "long-cover-photo.png")
        LongImageExporter(
            context = context,
            options = ExportOptions(),
            exportedAt = 1_700_000_000_000L,
            imageLoader = fakeLoader,
        ).write(detail(coverImageUri = photoUri), output)

        assertTrue("cover draw must ask for the project's cover URI", requested.contains(photoUri))
        val rendered = decode(output)
        assertEquals(1240, rendered.width)
        // Upper-middle of the cover: clear of the pills and the glass title card.
        val pixel = rendered.getPixel(620, 110)
        assertTrue("red channel should carry the magenta photo: $pixel", Color.red(pixel) > 200)
        assertTrue("blue channel should carry the magenta photo: $pixel", Color.blue(pixel) > 200)
        assertTrue("green channel should stay low for magenta: $pixel", Color.green(pixel) < 80)
    }

    @Test
    fun coverFallsBackToLightGeneratedPoster() {
        val output = File(context.cacheDir, "long-cover-generated.png")
        LongImageExporter(
            context = context,
            options = ExportOptions(),
            exportedAt = 1_700_000_000_000L,
            imageLoader = ExportImageLoader(context),
        ).write(detail(coverImageUri = null), output)

        val rendered = decode(output)
        assertEquals(1240, rendered.width)
        val pixel = rendered.getPixel(620, 120)
        val luma = (Color.red(pixel) + Color.green(pixel) + Color.blue(pixel)) / 3
        assertTrue("generated cover should be a light pastel, luma=$luma pixel=$pixel", luma > 130)
    }

    private fun decode(file: File): Bitmap {
        assertTrue("export should exist", file.isFile && file.length() > 0)
        return BitmapFactory.decodeFile(file.absolutePath)
            ?: throw AssertionError("exported PNG could not be decoded")
    }

    private fun detail(coverImageUri: String?): ProjectDetail {
        val timestamp = 1_700_000_000_000L
        val project = Project(
            id = 7L,
            name = "封面试样",
            aspectRatio = AspectRatio.R16_9.name,
            coverColor = 0xFF3F66C9.toInt(),
            coverImageUri = coverImageUri,
            createdAt = timestamp,
            updatedAt = timestamp,
            isSample = false,
        )
        val scene = Scene(
            id = 11L,
            projectId = 7L,
            orderIndex = 0,
            number = "1",
            title = "清晨",
            location = "出租屋",
            timeOfDay = "清晨",
            notes = "",
        )
        val shot = Shot(
            id = 21L,
            sceneId = 11L,
            orderIndex = 0,
            editOrder = 0,
            shotNumber = "001",
            shotSize = ShotSize.WIDE.name,
            cameraMove = CameraMove.STATIC.name,
            durationSec = 4,
            lens = "24mm",
            equipment = "",
            description = "窗框把天光切成竖条。",
            dialogue = "",
            notes = "",
            imageUri = null,
            status = ShotStatus.TODO.name,
            createdAt = timestamp,
            updatedAt = timestamp,
        )
        return ProjectDetail(project, listOf(SceneWithShots(scene, listOf(shot))))
    }
}