package com.shotbox.app.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.shotbox.app.R
import com.shotbox.app.data.image.ImageImportResult
import com.shotbox.app.data.image.ImageStore
import com.shotbox.app.data.local.ShotBoxDatabase
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.ProjectSummary
import com.shotbox.app.data.sample.SampleProjectSeed
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.ShotStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The only data entry point for ViewModels. All write operations update the
 * owning project's updatedAt timestamp in the same Room transaction.
 */
class StoryboardRepository(
    private val database: ShotBoxDatabase,
    private val imageStore: ImageStore,
    private val appContext: Context,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val projectDao = database.projectDao()
    private val sceneDao = database.sceneDao()
    private val shotDao = database.shotDao()
    private val seedMutex = Mutex()
    private val seedPreferences =
        appContext.getSharedPreferences("shotbox.sample", Context.MODE_PRIVATE)

    // ---------------------------------------------------------------- Reads

    fun observeProjects(): Flow<List<ProjectSummary>> = projectDao.observeProjectSummaries()

    fun observeProject(projectId: Long): Flow<Project?> = projectDao.observeProject(projectId)

    fun observeProjectDetail(projectId: Long): Flow<ProjectDetail?> =
        projectDao.observeProjectDetail(projectId).map { it?.sorted() }

    fun observeScenes(projectId: Long): Flow<List<Scene>> = sceneDao.observeScenes(projectId)

    fun observeShot(shotId: Long): Flow<Shot?> = shotDao.observeShot(shotId)

    fun observeShotsForScene(sceneId: Long): Flow<List<Shot>> =
        shotDao.observeShotsForScene(sceneId)

    fun observeShotsForProject(projectId: Long): Flow<List<Shot>> =
        shotDao.observeShotsForProject(projectId)

    suspend fun getProject(projectId: Long): Project? = projectDao.getProject(projectId)
    suspend fun getScene(sceneId: Long): Scene? = sceneDao.getScene(sceneId)
    suspend fun getShot(shotId: Long): Shot? = shotDao.getShot(shotId)

    // ------------------------------------------------------------- Projects

    suspend fun createProject(
        name: String,
        aspectRatio: AspectRatio = AspectRatio.R16_9,
        coverColor: Int = DEFAULT_COVER_COLOR,
        coverImageUri: String? = null,
    ): Long {
        require(name.isNotBlank()) { "Project name must not be blank" }
        val timestamp = now()
        return projectDao.insert(
            Project(
                name = name.trim(),
                aspectRatio = aspectRatio.name,
                coverColor = coverColor,
                coverImageUri = coverImageUri?.takeIf { it.isNotBlank() },
                createdAt = timestamp,
                updatedAt = timestamp,
                isSample = false,
            ),
        )
    }

    suspend fun updateProject(project: Project) {
        require(project.id != 0L) { "Project must already exist" }
        projectDao.update(project.copy(updatedAt = now()))
    }

    /**
     * Updates only the project cover. Passing a null [coverImageUri] clears the
     * custom photo and falls back to the generated colour cover. The project's
     * updatedAt is refreshed by [updateProject]; unknown ids are a no-op.
     */
    suspend fun updateProjectCover(
        projectId: Long,
        coverColor: Int,
        coverImageUri: String?,
    ) {
        val project = projectDao.getProject(projectId) ?: return
        updateProject(
            project.copy(
                coverColor = coverColor,
                coverImageUri = coverImageUri,
            ),
        )
    }

    suspend fun deleteProject(projectId: Long) {
        projectDao.deleteById(projectId)
    }

    suspend fun duplicateProject(projectId: Long): Long? = database.withTransaction {
        val source = projectDao.getProject(projectId) ?: return@withTransaction null
        val timestamp = now()
        val copySuffix = appContext.getString(R.string.project_copy_suffix)
        val newProjectId = projectDao.insert(
            source.copy(
                id = 0L,
                name = "${source.name} $copySuffix",
                createdAt = timestamp,
                updatedAt = timestamp,
                isSample = false,
            ),
        )
        sceneDao.getScenesForProject(projectId).forEach { scene ->
            val newSceneId = sceneDao.insert(scene.copy(id = 0L, projectId = newProjectId))
            shotDao.getShotsForScene(scene.id).forEach { shot ->
                shotDao.insert(
                    shot.copy(
                        id = 0L,
                        sceneId = newSceneId,
                        createdAt = timestamp,
                        updatedAt = timestamp,
                    ),
                )
            }
        }
        newProjectId
    }

    // --------------------------------------------------------------- Scenes

    suspend fun createScene(
        projectId: Long,
        number: String,
        title: String,
        location: String = "",
        timeOfDay: String = "DAY",
        notes: String = "",
    ): Long = database.withTransaction {
        val timestamp = now()
        val orderIndex = sceneDao.maxOrderIndex(projectId) + 1
        val sceneId = sceneDao.insert(
            Scene(
                projectId = projectId,
                orderIndex = orderIndex,
                number = number,
                title = title,
                location = location,
                timeOfDay = timeOfDay,
                notes = notes,
            ),
        )
        projectDao.touch(projectId, timestamp)
        sceneId
    }

    suspend fun updateScene(scene: Scene) {
        require(scene.id != 0L) { "Scene must already exist" }
        database.withTransaction {
            sceneDao.update(scene)
            projectDao.touch(scene.projectId, now())
        }
    }

    suspend fun deleteScene(sceneId: Long) {
        database.withTransaction {
            val scene = sceneDao.getScene(sceneId) ?: return@withTransaction
            sceneDao.deleteById(sceneId)
            projectDao.touch(scene.projectId, now())
        }
    }

    // ---------------------------------------------------------------- Shots

    @Suppress("LongParameterList")
    suspend fun createShot(
        sceneId: Long,
        shotNumber: String,
        shotSize: ShotSize = ShotSize.MEDIUM,
        cameraMove: CameraMove = CameraMove.STATIC,
        durationSec: Int = 0,
        lens: String = "",
        equipment: String = "",
        description: String = "",
        dialogue: String = "",
        notes: String = "",
        imageUri: String? = null,
        status: ShotStatus = ShotStatus.TODO,
    ): Long {
        require(durationSec >= 0) { "durationSec must not be negative" }
        return database.withTransaction {
            val scene = sceneDao.getScene(sceneId) ?: error("Scene $sceneId not found")
            val timestamp = now()
            val orderIndex = shotDao.maxOrderIndex(sceneId) + 1
            // New shots land at the end of the final-cut timeline.
            val editOrder = shotDao.maxEditOrder(scene.projectId) + 1
            val shotId = shotDao.insert(
                Shot(
                    sceneId = sceneId,
                    orderIndex = orderIndex,
                    editOrder = editOrder,
                    shotNumber = shotNumber,
                    shotSize = shotSize.name,
                    cameraMove = cameraMove.name,
                    durationSec = durationSec,
                    lens = lens,
                    equipment = equipment,
                    description = description,
                    dialogue = dialogue,
                    notes = notes,
                    imageUri = imageUri,
                    status = status.name,
                    createdAt = timestamp,
                    updatedAt = timestamp,
                ),
            )
            projectDao.touch(scene.projectId, timestamp)
            shotId
        }
    }

    suspend fun saveShot(shot: Shot) {
        require(shot.id != 0L) { "Use createShot for new shots" }
        require(shot.durationSec >= 0) { "durationSec must not be negative" }
        database.withTransaction {
            val existing = shotDao.getShot(shot.id) ?: error("Shot ${shot.id} not found")
            val scene = sceneDao.getScene(shot.sceneId) ?: error("Scene ${shot.sceneId} not found")
            val timestamp = now()
            shotDao.update(shot.copy(createdAt = existing.createdAt, updatedAt = timestamp))
            // Touch both projects if the shot was moved between scenes.
            sceneDao.getScene(existing.sceneId)?.let { projectDao.touch(it.projectId, timestamp) }
            projectDao.touch(scene.projectId, timestamp)
        }
    }

    suspend fun updateShotStatus(shotId: Long, status: ShotStatus) {
        database.withTransaction {
            val shot = shotDao.getShot(shotId) ?: return@withTransaction
            val scene = sceneDao.getScene(shot.sceneId) ?: return@withTransaction
            val timestamp = now()
            shotDao.updateStatus(shotId, status.name, timestamp)
            projectDao.touch(scene.projectId, timestamp)
        }
    }

    /**
     * Applies a new project-wide edit order ("剪辑顺序"). [orderedShotIds] is
     * the full timeline as the user sees it; ids that do not belong to the
     * project are ignored and any shot missing from the list is kept at the end
     * in its previous relative order. Positions are renumbered 0..n-1.
     */
    suspend fun reorderShotsByEditOrder(projectId: Long, orderedShotIds: List<Long>) {
        if (orderedShotIds.isEmpty()) return
        database.withTransaction {
            val existing = shotDao.getShotsForProjectByEditOrder(projectId)
            if (existing.isEmpty()) return@withTransaction
            val existingIds = existing.map { it.id }.toSet()
            val head = orderedShotIds.filter { it in existingIds }.distinct()
            val headIds = head.toSet()
            val tail = existing.map { it.id }.filter { it !in headIds }
            val timestamp = now()
            val editOrderById = existing.associate { it.id to it.editOrder }
            (head + tail).forEachIndexed { index, shotId ->
                if (editOrderById[shotId] != index) {
                    shotDao.updateEditOrder(shotId, index, timestamp)
                }
            }
            projectDao.touch(projectId, timestamp)
        }
    }

    suspend fun deleteShot(shotId: Long) {
        database.withTransaction {
            val shot = shotDao.getShot(shotId) ?: return@withTransaction
            val scene = sceneDao.getScene(shot.sceneId) ?: return@withTransaction
            shotDao.deleteById(shotId)
            projectDao.touch(scene.projectId, now())
        }
    }

    // ---------------------------------------------------------------- Images

    suspend fun importImage(source: Uri): ImageImportResult = imageStore.importFromUri(source)

    // ---------------------------------------------------------------- Sample

    /**
     * Inserts the bundled sample project once per install. Returns true when a
     * new sample was inserted, false when the seed was already handled.
     */
    suspend fun ensureSampleProject(): Boolean = seedMutex.withLock {
        if (seedPreferences.getBoolean(KEY_SAMPLE_SEEDED, false)) return@withLock false
        // Copy bundled images outside the DB transaction, then seed with the
        // resulting FileProvider URIs. Failures simply leave that shot's image null.
        val sampleImageUris = if (projectDao.countProjects() == 0) {
            importSampleImages()
        } else {
            emptyMap()
        }
        val inserted = database.withTransaction {
            if (projectDao.countProjects() > 0) {
                false
            } else {
                SampleProjectSeed.insert(
                    projectDao = projectDao,
                    sceneDao = sceneDao,
                    shotDao = shotDao,
                    imageUrisByShotNumber = sampleImageUris,
                )
                true
            }
        }
        seedPreferences.edit().putBoolean(KEY_SAMPLE_SEEDED, true).apply()
        inserted
    }

    private suspend fun importSampleImages(): Map<String, String> =
        SampleProjectSeed.imageAssetsByShotNumber.mapNotNull { (shotNumber, assetPath) ->
            imageStore.importFromAsset(assetPath)?.let { uri -> shotNumber to uri }
        }.toMap()

    private fun ProjectDetail.sorted(): ProjectDetail = copy(
        scenes = scenes
            .sortedWith(compareBy({ it.scene.orderIndex }, { it.scene.id }))
            .map { sceneWithShots ->
                sceneWithShots.copy(
                    shots = sceneWithShots.shots.sortedWith(
                        compareBy({ it.orderIndex }, { it.id }),
                    ),
                )
            },
    )

    companion object {
        const val DEFAULT_COVER_COLOR: Int = 0xFF46648F.toInt()
        private const val KEY_SAMPLE_SEEDED = "sample_seeded_v1"
    }
}
