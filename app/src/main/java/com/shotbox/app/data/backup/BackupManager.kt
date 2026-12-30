package com.shotbox.app.data.backup

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.shotbox.app.R
import com.shotbox.app.data.local.ShotBoxDatabase
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.ShotStatus
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Project backup / restore for the settings screen.
 *
 * Export writes a UTF-8 zip under `cacheDir/backups/` containing one
 * `manifest.json` plus every referenced app-private image under `images/`
 * (shot pictures and custom project covers alike). Restore is a merge import:
 * it never deletes existing projects, assigns fresh Room ids, copies images
 * back into `filesDir/images/` and points each shot and cover at a new
 * FileProvider URI. All database writes happen in a single
 * [ShotBoxDatabase.withTransaction] block, so a failure rolls back cleanly and
 * the images copied during the attempt are removed.
 *
 * Images are only read from this app's private `filesDir/images` tree. External
 * URIs in the database are never opened; they are exported as `null` instead.
 */
class BackupManager(
    context: Context,
    private val database: ShotBoxDatabase,
    private val now: () -> Long = System::currentTimeMillis,
) {

    private val appContext: Context = context.applicationContext
    private val projectDao = database.projectDao()
    private val sceneDao = database.sceneDao()
    private val shotDao = database.shotDao()

    private val imagesDir: File
        get() = File(appContext.filesDir, IMAGE_DIR).also { it.mkdirs() }

    private val fileProviderAuthority: String
        get() = appContext.packageName + FILE_PROVIDER_SUFFIX

    // -------------------------------------------------------------- Export

    /** Packages every project, scene, shot and referenced image into a zip. */
    suspend fun exportAll(): File = withContext(Dispatchers.IO) {
        val projects = projectDao.getAllProjects()
        if (projects.isEmpty()) {
            throw BackupException(BackupError.NO_PROJECTS, "There are no projects to export")
        }

        val exportedAt = now()
        // Entry name -> source file, de-duplicated so a picture shared by a shot
        // and a cover (or by several shots) is written to the zip once.
        val imageEntries = LinkedHashMap<String, File>()
        val entryBySource = HashMap<String, String>()

        // App-private images are copied into the zip once; external or missing
        // URIs resolve to null and are recorded as "no picture" in the manifest.
        fun imageEntryFor(rawUri: String?): String? {
            val source = rawUri?.let { resolveImageFile(it) } ?: return null
            return entryBySource.getOrPut(source.canonicalPath) {
                val entryName = "$IMAGE_PREFIX${UUID.randomUUID()}.${extensionOf(source.name)}"
                imageEntries[entryName] = source
                entryName
            }
        }

        val manifestProjects = projects.map { project ->
            val scenes = sceneDao.getScenesForProject(project.id).map { scene ->
                val shots = shotDao.getShotsForScene(scene.id).map { shot ->
                    val imageEntry = imageEntryFor(shot.imageUri)
                    ManifestShot(
                        orderIndex = shot.orderIndex,
                        editOrder = shot.editOrder,
                        shotNumber = shot.shotNumber,
                        shotSize = shot.shotSize,
                        cameraMove = shot.cameraMove,
                        durationSec = shot.durationSec.coerceAtLeast(0),
                        lens = shot.lens,
                        equipment = shot.equipment,
                        description = shot.description,
                        dialogue = shot.dialogue,
                        notes = shot.notes,
                        imageUri = imageEntry,
                        status = shot.status,
                        createdAt = shot.createdAt,
                        updatedAt = shot.updatedAt,
                    )
                }
                ManifestScene(
                    orderIndex = scene.orderIndex,
                    number = scene.number,
                    title = scene.title,
                    location = scene.location,
                    timeOfDay = scene.timeOfDay,
                    notes = scene.notes,
                    shots = shots,
                )
            }
            ManifestProject(
                name = project.name,
                aspectRatio = project.aspectRatio,
                coverColor = project.coverColor,
                coverImageUri = imageEntryFor(project.coverImageUri),
                createdAt = project.createdAt,
                updatedAt = project.updatedAt,
                isSample = project.isSample,
                scenes = scenes,
            )
        }

        val manifest = BackupManifest(
            version = BackupManifestCodec.FORMAT_VERSION,
            exportedAt = exportedAt,
            projects = manifestProjects,
        )
        val manifestBytes = BackupManifestCodec.encode(manifest).toByteArray(Charsets.UTF_8)

        // Keep the backup within the same limits the importer enforces, so the
        // app can always restore an archive it produced itself.
        if (manifestBytes.size > MAX_MANIFEST_BYTES) {
            throw BackupException(
                BackupError.TOO_LARGE,
                "manifest.json exceeds $MAX_MANIFEST_BYTES bytes",
            )
        }
        if (imageEntries.size + 1 > MAX_ENTRIES) {
            throw BackupException(
                BackupError.TOO_MANY_ENTRIES,
                "Backup would contain ${imageEntries.size + 1} entries",
            )
        }
        val imageBytes = imageEntries.values.sumOf { it.length() }
        if (imageBytes + manifestBytes.size > MAX_UNCOMPRESSED_BYTES) {
            throw BackupException(
                BackupError.TOO_LARGE,
                "Backup would exceed $MAX_UNCOMPRESSED_BYTES uncompressed bytes",
            )
        }

        val directory = backupsDirectory()
        val target = File(directory, buildBackupFileName(exportedAt))
        val temp = File(directory, ".${UUID.randomUUID()}.tmp")
        try {
            writeZip(temp, manifestBytes, exportedAt, imageEntries)
            replaceFile(temp, target)
            target
        } catch (cancelled: CancellationException) {
            temp.delete()
            throw cancelled
        } catch (error: Throwable) {
            temp.delete()
            target.delete()
            if (error is BackupException) throw error
            throw BackupException(BackupError.STORAGE, "Unable to write backup zip", error)
        }
    }

    // -------------------------------------------------------------- Inspect

    /** Reads only the manifest and returns counts for the confirmation dialog. */
    suspend fun inspect(uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val contents = openArchive(uri).use { stream ->
            readArchive(stream, outputDirectory = null)
        }
        val manifest = decodeManifest(contents.manifestBytes)
        BackupSummary(
            projectCount = manifest.projects.size,
            sceneCount = manifest.projects.sumOf { it.scenes.size },
            shotCount = manifest.projects.sumOf { project ->
                project.scenes.sumOf { it.shots.size }
            },
            imageCount = contents.imageEntryCount,
            exportedAt = manifest.exportedAt,
        )
    }

    // -------------------------------------------------------------- Restore

    /**
     * Merge-imports the archive. Existing projects are untouched; imported
     * projects get the localized "(restored)" suffix, `isSample = false` and
     * brand-new ids. Returns [RestoreResult.Failure] instead of throwing so the
     * UI can map the reason to a readable message.
     */
    suspend fun restore(uri: Uri): RestoreResult = withContext(Dispatchers.IO) {
        val tempDirectory = File(appContext.cacheDir, "restore-${UUID.randomUUID()}")
        if (!tempDirectory.isDirectory && !tempDirectory.mkdirs()) {
            return@withContext RestoreResult.Failure(
                BackupError.STORAGE,
                IOException("Unable to create restore scratch directory"),
            )
        }
        val createdImages = ArrayList<File>()
        var success = false
        try {
            val contents = openArchive(uri).use { stream ->
                readArchive(stream, outputDirectory = tempDirectory)
            }
            val manifest = decodeManifest(contents.manifestBytes)
            val stats = database.withTransaction {
                insertManifest(manifest, contents.images, createdImages)
            }
            success = true
            RestoreResult.Success(
                projectCount = stats.projectCount,
                sceneCount = stats.sceneCount,
                shotCount = stats.shotCount,
                imageCount = stats.imageCount,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: BackupException) {
            RestoreResult.Failure(error.reason, error)
        } catch (error: Exception) {
            RestoreResult.Failure(BackupError.RESTORE_FAILED, error)
        } finally {
            tempDirectory.deleteRecursively()
            if (!success) {
                createdImages.forEach { it.delete() }
            }
        }
    }

    private suspend fun insertManifest(
        manifest: BackupManifest,
        extractedImages: Map<String, File>,
        createdImages: MutableList<File>,
    ): RestoreStats {
        val timestamp = now()
        val suffix = appContext.getString(R.string.backup_restore_suffix)
        val restoredUris = HashMap<String, String>()
        var projectCount = 0
        var sceneCount = 0
        var shotCount = 0
        var imageCount = 0

        // Copies one zip image into app storage (once per entry) and returns the
        // fresh FileProvider URI. Missing entries become null, so old backups
        // without a cover field or with a pruned picture still restore cleanly.
        fun restoreImage(entryName: String?): String? {
            if (entryName == null) return null
            restoredUris[entryName]?.let { return it }
            val source = extractedImages[entryName] ?: return null
            val copied = copyImageToStorage(source, entryName, timestamp)
            createdImages += copied
            imageCount++
            return fileProviderUri(copied).also { restoredUris[entryName] = it }
        }

        manifest.projects.forEach { project ->
            val projectId = projectDao.insert(
                Project(
                    name = project.name.trim() + suffix,
                    aspectRatio = AspectRatio.fromStorage(project.aspectRatio).name,
                    coverColor = project.coverColor,
                    coverImageUri = restoreImage(project.coverImageUri),
                    createdAt = project.createdAt.takeIf { it > 0L } ?: timestamp,
                    updatedAt = timestamp,
                    isSample = false,
                ),
            )
            projectCount++

            // Pre-v1.5 backups carry no editOrder: fall back to the order the
            // shots are listed in (scene order), one running index per project.
            var fallbackEditOrder = 0
            project.scenes.forEach { scene ->
                val sceneId = sceneDao.insert(
                    Scene(
                        projectId = projectId,
                        orderIndex = scene.orderIndex,
                        number = scene.number,
                        title = scene.title,
                        location = scene.location,
                        timeOfDay = scene.timeOfDay.ifBlank { DEFAULT_TIME_OF_DAY },
                        notes = scene.notes,
                    ),
                )
                sceneCount++

                scene.shots.forEach { shot ->
                    val restoredImageUri = restoreImage(shot.imageUri)
                    val restoredEditOrder = if (shot.editOrder >= 0) {
                        shot.editOrder
                    } else {
                        val next = fallbackEditOrder
                        fallbackEditOrder += 1
                        next
                    }

                    shotDao.insert(
                        Shot(
                            sceneId = sceneId,
                            orderIndex = shot.orderIndex,
                            editOrder = restoredEditOrder,
                            shotNumber = shot.shotNumber,
                            shotSize = ShotSize.fromStorage(shot.shotSize).name,
                            cameraMove = CameraMove.fromStorage(shot.cameraMove).name,
                            durationSec = shot.durationSec.coerceAtLeast(0),
                            lens = shot.lens,
                            equipment = shot.equipment,
                            description = shot.description,
                            dialogue = shot.dialogue,
                            notes = shot.notes,
                            imageUri = restoredImageUri,
                            status = ShotStatus.fromStorage(shot.status).name,
                            createdAt = shot.createdAt.takeIf { it > 0L } ?: timestamp,
                            updatedAt = shot.updatedAt.takeIf { it > 0L } ?: timestamp,
                        ),
                    )
                    shotCount++
                }
            }
        }

        return RestoreStats(
            projectCount = projectCount,
            sceneCount = sceneCount,
            shotCount = shotCount,
            imageCount = imageCount,
        )
    }

    // --------------------------------------------------------------- Share

    /**
     * Opens the system share sheet for a generated zip. The caller catches
     * `ActivityNotFoundException` and shows the share-failed message.
     */
    fun shareBackup(file: File) {
        require(file.exists()) { "Backup file does not exist: ${file.absolutePath}" }
        val uri = FileProvider.getUriForFile(appContext, fileProviderAuthority, file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = MIME_ZIP
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, appContext.getString(R.string.backup_share_chooser))
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(chooser)
    }

    // ----------------------------------------------------------- Zip write

    private fun writeZip(
        target: File,
        manifestBytes: ByteArray,
        exportedAt: Long,
        images: Map<String, File>,
    ) {
        FileOutputStream(target).use { fileOutput ->
            ZipOutputStream(fileOutput).use { zip ->
                zip.setLevel(Deflater.DEFAULT_COMPRESSION)
                zip.putNextEntry(ZipEntry(BackupManifestCodec.MANIFEST_ENTRY).apply {
                    time = exportedAt
                })
                zip.write(manifestBytes)
                zip.closeEntry()

                images.forEach { (entryName, source) ->
                    zip.putNextEntry(ZipEntry(entryName).apply {
                        time = source.lastModified().takeIf { it > 0L } ?: exportedAt
                    })
                    source.inputStream().use { input ->
                        input.copyTo(zip, BUFFER_SIZE)
                    }
                    zip.closeEntry()
                }
            }
        }
    }

    private fun replaceFile(temp: File, target: File) {
        if (target.exists()) target.delete()
        if (temp.renameTo(target)) return
        temp.copyTo(target, overwrite = true)
        if (!temp.delete()) {
            temp.deleteOnExit()
        }
    }

    // ------------------------------------------------------------ Zip read

    /**
     * Streams the archive once. The manifest is kept in memory (bounded), image
     * entries are written to [outputDirectory] when provided and ignored
     * otherwise. Entry count and total inflated bytes are capped to stop zip
     * bombs; unsafe entry names abort the import.
     */
    private fun readArchive(input: InputStream, outputDirectory: File?): ArchiveContents {
        val budget = ArchiveBudget()
        var manifestBytes: ByteArray? = null
        val extractedImages = LinkedHashMap<String, File>()
        var imageEntryCount = 0
        val buffer = ByteArray(BUFFER_SIZE)

        BufferedInputStream(input).use { buffered ->
            ZipInputStream(buffered, Charsets.UTF_8).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    budget.onEntry()
                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }

                    val name = entry.name
                    when {
                        name == BackupManifestCodec.MANIFEST_ENTRY -> {
                            if (manifestBytes != null) {
                                throw BackupException(
                                    BackupError.MANIFEST_INVALID,
                                    "Archive contains more than one manifest.json",
                                )
                            }
                            manifestBytes = readEntryBounded(
                                zip = zip,
                                maxBytes = MAX_MANIFEST_BYTES,
                                budget = budget,
                            )
                        }

                        name.startsWith(IMAGE_PREFIX) -> {
                            val fileName = name.removePrefix(IMAGE_PREFIX)
                            if (!isSafeImageEntry(fileName)) {
                                throw BackupException(
                                    BackupError.INVALID_ZIP,
                                    "Unsafe image entry name: $name",
                                )
                            }
                            imageEntryCount++
                            if (outputDirectory == null) {
                                drainEntry(zip, buffer, budget)
                            } else {
                                val destination = File(outputDirectory, fileName)
                                try {
                                    val written = copyEntry(
                                        zip = zip,
                                        destination = destination,
                                        buffer = buffer,
                                        budget = budget,
                                    )
                                    if (written > 0L) {
                                        extractedImages[name] = destination
                                    } else {
                                        destination.delete()
                                    }
                                } catch (error: Throwable) {
                                    destination.delete()
                                    throw error
                                }
                            }
                        }

                        else -> {
                            // Unknown future entry: ignore it but keep the byte
                            // budget honest so it cannot be used as a bomb.
                            drainEntry(zip, buffer, budget)
                        }
                    }
                    zip.closeEntry()
                }
            }
        }

        val bytes = manifestBytes ?: throw BackupException(
            BackupError.MANIFEST_MISSING,
            "Archive has no manifest.json",
        )
        return ArchiveContents(
            manifestBytes = bytes,
            images = extractedImages,
            imageEntryCount = imageEntryCount,
        )
    }

    private fun readEntryBounded(
        zip: ZipInputStream,
        maxBytes: Int,
        budget: ArchiveBudget,
    ): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = zip.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            total += read
            if (total > maxBytes) {
                throw BackupException(
                    BackupError.TOO_LARGE,
                    "manifest.json exceeds $maxBytes bytes",
                )
            }
            budget.add(read.toLong())
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun drainEntry(zip: ZipInputStream, buffer: ByteArray, budget: ArchiveBudget) {
        while (true) {
            val read = zip.read(buffer)
            if (read < 0) return
            if (read == 0) continue
            budget.add(read.toLong())
        }
    }

    private fun copyEntry(
        zip: ZipInputStream,
        destination: File,
        buffer: ByteArray,
        budget: ArchiveBudget,
    ): Long {
        var written = 0L
        FileOutputStream(destination).use { output ->
            while (true) {
                val read = zip.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                budget.add(read.toLong())
                output.write(buffer, 0, read)
                written += read
            }
        }
        return written
    }

    // -------------------------------------------------------------- Images

    /**
     * Resolves an app-private image URI to a file. Only `content://` URIs owned
     * by this app's FileProvider and `file://` URIs inside `filesDir/images`
     * are accepted; anything else returns null (exported as a missing image).
     */
    private fun resolveImageFile(rawUri: String): File? {
        val uri = try {
            Uri.parse(rawUri)
        } catch (_: Exception) {
            return null
        }
        val candidate = when (uri.scheme?.lowercase(Locale.US)) {
            "file" -> uri.path?.let(::File)
            "content" -> {
                if (uri.authority != fileProviderAuthority) {
                    null
                } else {
                    uri.lastPathSegment?.let { File(imagesDir, it) }
                }
            }

            else -> null
        } ?: return null

        val canonical = try {
            candidate.canonicalFile
        } catch (_: IOException) {
            return null
        }
        val imagesRoot = try {
            imagesDir.canonicalFile
        } catch (_: IOException) {
            return null
        }
        if (canonical.parentFile != imagesRoot) return null
        return canonical.takeIf { it.isFile && it.length() > 0L }
    }

    private fun copyImageToStorage(source: File, entryName: String, timestamp: Long): File {
        val directory = imagesDir
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw BackupException(BackupError.STORAGE, "Unable to create images directory")
        }
        val destination = File(
            directory,
            "restored_${timestamp}_${UUID.randomUUID()}.${extensionOf(entryName)}",
        )
        try {
            source.inputStream().use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output, BUFFER_SIZE)
                }
            }
            if (destination.length() <= 0L) {
                throw IOException("Restored image is empty")
            }
            return destination
        } catch (error: Throwable) {
            destination.delete()
            if (error is BackupException) throw error
            throw BackupException(BackupError.STORAGE, "Unable to restore image", error)
        }
    }

    private fun fileProviderUri(file: File): String = try {
        FileProvider.getUriForFile(appContext, fileProviderAuthority, file).toString()
    } catch (error: IllegalArgumentException) {
        throw BackupException(
            BackupError.STORAGE,
            "FileProvider rejected restored image ${file.name}",
            error,
        )
    }

    // ------------------------------------------------------------- Helpers

    private fun openArchive(uri: Uri): InputStream {
        try {
            return when (uri.scheme?.lowercase(Locale.US)) {
                null, "" -> FileInputStream(File(uri.toString()))
                "file" -> {
                    val path = uri.path
                        ?: throw BackupException(
                            BackupError.UNREADABLE_SOURCE,
                            "file:// backup has no path",
                        )
                    FileInputStream(File(path))
                }

                "content", "android.resource" -> {
                    appContext.contentResolver.openInputStream(uri)
                        ?: throw BackupException(
                            BackupError.UNREADABLE_SOURCE,
                            "Content resolver returned no stream for $uri",
                        )
                }

                else -> throw BackupException(
                    BackupError.UNREADABLE_SOURCE,
                    "Unsupported backup URI scheme: ${uri.scheme}",
                )
            }
        } catch (error: BackupException) {
            throw error
        } catch (error: Exception) {
            throw BackupException(
                BackupError.UNREADABLE_SOURCE,
                "Unable to open backup archive",
                error,
            )
        }
    }

    private fun decodeManifest(bytes: ByteArray): BackupManifest {
        val text = String(bytes, Charsets.UTF_8)
        return try {
            BackupManifestCodec.decode(
                text = text,
                fallbackProjectName = appContext.getString(R.string.backup_unnamed_project),
            )
        } catch (error: BackupException) {
            throw error
        } catch (error: Exception) {
            throw BackupException(
                BackupError.MANIFEST_INVALID,
                "Unable to parse manifest.json",
                error,
            )
        }
    }

    private fun backupsDirectory(): File {
        val directory = File(appContext.cacheDir, BACKUP_DIRECTORY)
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw BackupException(BackupError.STORAGE, "Unable to create backup directory")
        }
        return directory
    }

    private fun buildBackupFileName(exportedAt: Long): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(exportedAt))
        return "shotbox-backup-$stamp.zip"
    }

    private fun extensionOf(fileName: String): String {
        val raw = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val clean = raw.filter { it.isLetterOrDigit() }
        return clean.takeIf { it.isNotEmpty() && it.length <= MAX_EXTENSION_LENGTH } ?: "jpg"
    }

    private fun isSafeImageEntry(name: String): Boolean =
        name.isNotEmpty() &&
            name != "." &&
            name != ".." &&
            !name.contains('/') &&
            !name.contains('\\') &&
            SAFE_IMAGE_ENTRY_NAME.matches(name)

    // -------------------------------------------------------------- Types

    private class ArchiveBudget {
        private var entries = 0
        private var bytes = 0L

        fun onEntry() {
            entries++
            if (entries > MAX_ENTRIES) {
                throw BackupException(
                    BackupError.TOO_MANY_ENTRIES,
                    "Archive has more than $MAX_ENTRIES entries",
                )
            }
        }

        fun add(count: Long) {
            bytes += count
            if (bytes > MAX_UNCOMPRESSED_BYTES) {
                throw BackupException(
                    BackupError.TOO_LARGE,
                    "Archive inflates beyond $MAX_UNCOMPRESSED_BYTES bytes",
                )
            }
        }
    }

    private data class ArchiveContents(
        val manifestBytes: ByteArray,
        val images: Map<String, File>,
        val imageEntryCount: Int,
    )

    private data class RestoreStats(
        val projectCount: Int,
        val sceneCount: Int,
        val shotCount: Int,
        val imageCount: Int,
    )

    private companion object {
        const val BACKUP_DIRECTORY = "backups"
        const val IMAGE_DIR = "images"
        const val IMAGE_PREFIX = "images/"
        const val FILE_PROVIDER_SUFFIX = ".fileprovider"
        const val MIME_ZIP = "application/zip"
        const val DEFAULT_TIME_OF_DAY = "DAY"
        const val MAX_EXTENSION_LENGTH = 8

        const val MAX_ENTRIES = 2_000
        const val MAX_UNCOMPRESSED_BYTES = 100L * 1024L * 1024L
        const val MAX_MANIFEST_BYTES = 8 * 1024 * 1024
        const val BUFFER_SIZE = 64 * 1024

        val SAFE_IMAGE_ENTRY_NAME = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")
    }
}
