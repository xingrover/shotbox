package com.shotbox.app.data.backup

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.shotbox.app.data.local.ShotBoxDatabase
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Round-trip coverage for the settings-screen backup feature.
 *
 * A one-project / one-scene / one-shot graph with a real file in
 * `filesDir/images` is exported, inspected, deleted from Room, then restored.
 * The test asserts the zip layout, the manifest fields, merge semantics and
 * that the picture is copied back to a fresh FileProvider URI. No device is
 * involved; [FileProvider] is cleared between tests because Robolectric gives
 * each test a different data directory.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BackupManagerTest {

    private lateinit var context: Context
    private lateinit var database: ShotBoxDatabase
    private lateinit var manager: BackupManager

    private val fixedNow = 1_700_000_000_000L

    @Before
    fun setUp() {
        clearFileProviderPathCache()
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, ShotBoxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        manager = BackupManager(context, database) { fixedNow }

        File(context.filesDir, "images").deleteRecursively()
        File(context.filesDir, "images").mkdirs()
        File(context.cacheDir, "backups").deleteRecursively()
    }

    @After
    fun tearDown() {
        database.close()
        clearFileProviderPathCache()
    }

    @Test
    fun exportAndRestoreRoundTripsProjectGraphAndImage() = runBlocking {
        val originalBytes = ByteArray(4096) { index -> (index % 251).toByte() }
        val originalImage = writeImage("source.jpg", originalBytes)
        val originalUri = fileProviderUri(originalImage)

        val projectId = insertProject(
            name = "城市短片",
            aspectRatio = "R2_39",
            isSample = true,
        )
        val sceneId = database.sceneDao().insert(
            Scene(
                projectId = projectId,
                orderIndex = 3,
                number = "S01",
                title = "开场",
                location = "街道",
                timeOfDay = "NIGHT",
                notes = "雨夜",
            ),
        )
        database.shotDao().insert(
            Shot(
                sceneId = sceneId,
                orderIndex = 7,
                shotNumber = "A007",
                shotSize = "WIDE",
                cameraMove = "PAN",
                durationSec = 5,
                lens = "35mm",
                equipment = "稳定器",
                description = "远景",
                dialogue = "你好",
                notes = "注意反光",
                imageUri = originalUri,
                status = "DONE",
                createdAt = 1_100L,
                updatedAt = 1_200L,
            ),
        )

        val zip = manager.exportAll()

        assertTrue("Backup zip was not created", zip.exists())
        assertTrue(
            "Unexpected backup file name: ${zip.name}",
            zip.name.matches(Regex("""shotbox-backup-\d{8}-\d{4}\.zip""")),
        )
        assertEquals("backups", zip.parentFile?.name)

        val entries = readZipEntries(zip)
        assertTrue("manifest.json missing from zip", entries.containsKey("manifest.json"))
        val imageEntryNames = entries.keys.filter { it.startsWith("images/") }
        assertEquals(1, imageEntryNames.size)
        assertTrue(
            "image entry does not contain the original bytes",
            entries.getValue(imageEntryNames.first()).contentEquals(originalBytes),
        )

        val manifest = JSONObject(String(entries.getValue("manifest.json"), Charsets.UTF_8))
        assertEquals(BackupManifestCodec.FORMAT_VERSION, manifest.getInt("version"))
        assertEquals(fixedNow, manifest.getLong("exportedAt"))

        val projectJson = manifest.getJSONArray("projects").getJSONObject(0)
        assertEquals("城市短片", projectJson.getString("name"))
        assertEquals("R2_39", projectJson.getString("aspectRatio"))
        assertEquals(0xFF46648F.toInt(), projectJson.getInt("coverColor"))
        assertTrue(projectJson.getBoolean("isSample"))
        assertEquals(1_000L, projectJson.getLong("createdAt"))
        assertEquals(2_000L, projectJson.getLong("updatedAt"))

        val sceneJson = projectJson.getJSONArray("scenes").getJSONObject(0)
        assertEquals(3, sceneJson.getInt("orderIndex"))
        assertEquals("S01", sceneJson.getString("number"))
        assertEquals("开场", sceneJson.getString("title"))
        assertEquals("街道", sceneJson.getString("location"))
        assertEquals("NIGHT", sceneJson.getString("timeOfDay"))
        assertEquals("雨夜", sceneJson.getString("notes"))

        val shotJson = sceneJson.getJSONArray("shots").getJSONObject(0)
        assertEquals(7, shotJson.getInt("orderIndex"))
        assertEquals("A007", shotJson.getString("shotNumber"))
        assertEquals("WIDE", shotJson.getString("shotSize"))
        assertEquals("PAN", shotJson.getString("cameraMove"))
        assertEquals(5, shotJson.getInt("durationSec"))
        assertEquals("35mm", shotJson.getString("lens"))
        assertEquals("稳定器", shotJson.getString("equipment"))
        assertEquals("远景", shotJson.getString("description"))
        assertEquals("你好", shotJson.getString("dialogue"))
        assertEquals("注意反光", shotJson.getString("notes"))
        assertEquals("DONE", shotJson.getString("status"))
        assertEquals(1_100L, shotJson.getLong("createdAt"))
        assertEquals(1_200L, shotJson.getLong("updatedAt"))
        assertEquals(imageEntryNames.first(), shotJson.getString("imageUri"))

        val summary = manager.inspect(Uri.fromFile(zip))
        assertEquals(1, summary.projectCount)
        assertEquals(1, summary.sceneCount)
        assertEquals(1, summary.shotCount)
        assertEquals(1, summary.imageCount)
        assertEquals(fixedNow, summary.exportedAt)

        database.projectDao().deleteById(projectId)
        assertEquals(0, database.projectDao().countProjects())
        assertTrue("Could not remove original image", originalImage.delete())

        val result = manager.restore(Uri.fromFile(zip))
        assertTrue("Expected a successful restore but was $result", result is RestoreResult.Success)
        val success = result as RestoreResult.Success
        assertEquals(1, success.projectCount)
        assertEquals(1, success.sceneCount)
        assertEquals(1, success.shotCount)
        assertEquals(1, success.imageCount)

        val restoredProject = database.projectDao().getAllProjects().single()
        assertEquals("城市短片（恢复）", restoredProject.name)
        assertFalse(restoredProject.isSample)
        assertEquals("R2_39", restoredProject.aspectRatio)
        assertEquals(0xFF46648F.toInt(), restoredProject.coverColor)
        assertEquals(1_000L, restoredProject.createdAt)
        assertEquals(fixedNow, restoredProject.updatedAt)

        val restoredScene = database.sceneDao().getScenesForProject(restoredProject.id).single()
        assertEquals(3, restoredScene.orderIndex)
        assertEquals("S01", restoredScene.number)
        assertEquals("开场", restoredScene.title)
        assertEquals("街道", restoredScene.location)
        assertEquals("NIGHT", restoredScene.timeOfDay)
        assertEquals("雨夜", restoredScene.notes)

        val restoredShot = database.shotDao().getShotsForScene(restoredScene.id).single()
        assertEquals(7, restoredShot.orderIndex)
        assertEquals("A007", restoredShot.shotNumber)
        assertEquals("WIDE", restoredShot.shotSize)
        assertEquals("PAN", restoredShot.cameraMove)
        assertEquals(5, restoredShot.durationSec)
        assertEquals("35mm", restoredShot.lens)
        assertEquals("稳定器", restoredShot.equipment)
        assertEquals("远景", restoredShot.description)
        assertEquals("你好", restoredShot.dialogue)
        assertEquals("注意反光", restoredShot.notes)
        assertEquals("DONE", restoredShot.status)
        assertEquals(1_100L, restoredShot.createdAt)
        assertEquals(1_200L, restoredShot.updatedAt)
        assertNotNull("Restored shot lost its image", restoredShot.imageUri)
        assertNotEquals(originalUri, restoredShot.imageUri)

        val restoredUri = Uri.parse(restoredShot.imageUri)
        val restoredFile = File(
            File(context.filesDir, "images"),
            restoredUri.lastPathSegment ?: "",
        )
        assertTrue("Restored image file is missing", restoredFile.exists())
        val restoredBytes = context.contentResolver.openInputStream(restoredUri)!!.use {
            it.readBytes()
        }
        assertTrue(
            "Restored image bytes differ from the exported image",
            restoredBytes.contentEquals(originalBytes),
        )
    }

    @Test
    fun exportAndRestoreRoundTripsCustomCoverImage() = runBlocking {
        val coverBytes = ByteArray(3072) { index -> (index % 239).toByte() }
        val coverFile = writeImage("cover.jpg", coverBytes)
        val originalCoverUri = fileProviderUri(coverFile)
        val projectId = insertProject(
            name = "有封面的项目",
            aspectRatio = "R16_9",
            coverImageUri = originalCoverUri,
        )

        val zip = manager.exportAll()
        val entries = readZipEntries(zip)
        val projectJson = JSONObject(String(entries.getValue("manifest.json"), Charsets.UTF_8))
            .getJSONArray("projects").getJSONObject(0)
        val coverEntry = projectJson.getString("coverImageUri")
        assertTrue("Cover entry is not under images/: $coverEntry", coverEntry.startsWith("images/"))
        assertTrue(
            "Cover entry does not contain the original bytes",
            entries.getValue(coverEntry).contentEquals(coverBytes),
        )

        val summary = manager.inspect(Uri.fromFile(zip))
        assertEquals(1, summary.imageCount)

        database.projectDao().deleteById(projectId)
        assertTrue("Could not remove original cover", coverFile.delete())

        val result = manager.restore(Uri.fromFile(zip))
        assertTrue("Expected a successful restore but was $result", result is RestoreResult.Success)
        assertEquals(1, (result as RestoreResult.Success).imageCount)

        val restoredProject = database.projectDao().getAllProjects().single()
        val restoredCoverUri = restoredProject.coverImageUri
        assertNotNull("Restored project lost its cover", restoredCoverUri)
        assertNotEquals(originalCoverUri, restoredCoverUri)

        val restoredFile = File(
            File(context.filesDir, "images"),
            Uri.parse(restoredCoverUri).lastPathSegment ?: "",
        )
        assertTrue("Restored cover file is missing", restoredFile.exists())
        val restoredBytes = context.contentResolver.openInputStream(Uri.parse(restoredCoverUri))!!
            .use { it.readBytes() }
        assertTrue(
            "Restored cover bytes differ from the exported cover",
            restoredBytes.contentEquals(coverBytes),
        )
    }

    @Test
    fun restoreTreatsMissingCoverFieldAsNoCover() = runBlocking {
        val legacyZip = File(context.cacheDir, "legacy-no-cover.zip")
        writeManifestZip(
            legacyZip,
            """{"version":1,"exportedAt":1,"projects":[{"name":"旧备份",""" +
                """"aspectRatio":"R16_9","coverColor":-12163953,"createdAt":1000,""" +
                """"updatedAt":2000,"isSample":false,"scenes":[]}]}""",
        )

        val result = manager.restore(Uri.fromFile(legacyZip))

        assertTrue("Expected a successful restore but was $result", result is RestoreResult.Success)
        val restored = database.projectDao().getAllProjects().single()
        assertNull(restored.coverImageUri)
    }

    @Test
    fun restoreMergesIntoTargetDatabaseAndDropsUnavailableImages() = runBlocking {
        val backupProjectId = insertProject(name = "带外链的项目", aspectRatio = "R16_9")
        val backupSceneId = database.sceneDao().insert(
            Scene(
                projectId = backupProjectId,
                orderIndex = 0,
                number = "1",
                title = "外链场",
                location = "",
                timeOfDay = "DAY",
                notes = "",
            ),
        )
        database.shotDao().insert(
            Shot(
                sceneId = backupSceneId,
                orderIndex = 0,
                shotNumber = "001",
                shotSize = "MEDIUM",
                cameraMove = "STATIC",
                durationSec = 2,
                lens = "",
                equipment = "",
                description = "",
                dialogue = "",
                notes = "",
                // An external URI must never be opened by the backup manager.
                imageUri = "content://com.example.external/photo.jpg",
                status = "TODO",
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        val zip = manager.exportAll()
        val entries = readZipEntries(zip)
        assertTrue(entries.keys.none { it.startsWith("images/") })
        val shotJson = JSONObject(String(entries.getValue("manifest.json"), Charsets.UTF_8))
            .getJSONArray("projects").getJSONObject(0)
            .getJSONArray("scenes").getJSONObject(0)
            .getJSONArray("shots").getJSONObject(0)
        assertTrue("External image URI must be exported as null", shotJson.isNull("imageUri"))

        // Emulate a restore into another install that already owns a project.
        database.projectDao().deleteById(backupProjectId)
        val existingId = insertProject(name = "已有项目", aspectRatio = "R4_3")

        val result = manager.restore(Uri.fromFile(zip))
        assertTrue("Expected a successful restore but was $result", result is RestoreResult.Success)
        val success = result as RestoreResult.Success
        assertEquals(1, success.projectCount)
        assertEquals(0, success.imageCount)
        assertEquals(2, database.projectDao().countProjects())

        val projects = database.projectDao().getAllProjects()
        assertTrue(projects.any { it.id == existingId && it.name == "已有项目" })
        val restored = projects.single { it.name == "带外链的项目（恢复）" }
        assertFalse(restored.isSample)

        val restoredScene = database.sceneDao().getScenesForProject(restored.id).single()
        val restoredShot = database.shotDao().getShotsForScene(restoredScene.id).single()
        assertNull("Missing image should become null", restoredShot.imageUri)
    }

    @Test
    fun restoreRejectsUnsupportedManifestVersion() = runBlocking {
        val zip = File(context.cacheDir, "unsupported-version.zip")
        writeManifestZip(zip, """{"version":99,"exportedAt":1,"projects":[]}""")

        val result = manager.restore(Uri.fromFile(zip))

        assertTrue(result is RestoreResult.Failure)
        assertEquals(
            BackupError.UNSUPPORTED_VERSION,
            (result as RestoreResult.Failure).reason,
        )
        assertEquals(0, database.projectDao().countProjects())
    }

    @Test
    fun restoreRejectsArchivesWithTooManyEntries() = runBlocking {
        val zip = File(context.cacheDir, "too-many-entries.zip")
        ZipOutputStream(FileOutputStream(zip)).use { output ->
            for (index in 0..MAX_ALLOWED_ENTRIES) {
                output.putNextEntry(ZipEntry("junk/$index.bin"))
                output.closeEntry()
            }
        }

        val result = manager.restore(Uri.fromFile(zip))

        assertTrue(result is RestoreResult.Failure)
        assertEquals(
            BackupError.TOO_MANY_ENTRIES,
            (result as RestoreResult.Failure).reason,
        )
    }

    // ------------------------------------------------------------------ helpers

    private suspend fun insertProject(
        name: String,
        aspectRatio: String,
        isSample: Boolean = false,
        coverImageUri: String? = null,
    ): Long = database.projectDao().insert(
        Project(
            name = name,
            aspectRatio = aspectRatio,
            coverColor = 0xFF46648F.toInt(),
            coverImageUri = coverImageUri,
            createdAt = 1_000L,
            updatedAt = 2_000L,
            isSample = isSample,
        ),
    )

    private fun writeImage(name: String, bytes: ByteArray): File {
        val directory = File(context.filesDir, "images").apply { mkdirs() }
        return File(directory, name).also { file ->
            FileOutputStream(file).use { it.write(bytes) }
        }
    }

    private fun fileProviderUri(file: File): String =
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        ).toString()

    private fun readZipEntries(zip: File): Map<String, ByteArray> {
        val entries = LinkedHashMap<String, ByteArray>()
        FileInputStream(zip).use { input ->
            ZipInputStream(input).use { stream ->
                while (true) {
                    val entry = stream.nextEntry ?: break
                    if (!entry.isDirectory) {
                        entries[entry.name] = stream.readBytes()
                    }
                    stream.closeEntry()
                }
            }
        }
        return entries
    }

    private fun writeManifestZip(zip: File, manifest: String) {
        ZipOutputStream(FileOutputStream(zip)).use { output ->
            output.putNextEntry(ZipEntry("manifest.json"))
            output.write(manifest.toByteArray(Charsets.UTF_8))
            output.closeEntry()
        }
    }

    /**
     * FileProvider caches its parsed path strategy per authority for the
     * process. Robolectric creates a fresh data directory per test, so the
     * cached strategy from a previous test would reject this test's files.
     */
    private fun clearFileProviderPathCache() {
        try {
            val field = FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            (field.get(null) as? MutableMap<*, *>)?.clear()
        } catch (_: Exception) {
            // Test-only convenience; the production path must still work if this
            // reflective reset is unavailable on a future Android version.
        }
    }

    private companion object {
        const val MAX_ALLOWED_ENTRIES = 2_000
    }
}
