package com.shotbox.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.shotbox.app.data.local.ShotBoxDatabase
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.shotCount
import com.shotbox.app.data.local.relation.totalDurationSec
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.ShotStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShotBoxDatabaseTest {

    private lateinit var database: ShotBoxDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ShotBoxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun projectSummaryAggregatesShotsDurationAndDoneCount() = runTest {
        val projectId = database.projectDao().insert(project())
        val sceneA = database.sceneDao().insert(scene(projectId, orderIndex = 0, number = "1"))
        val sceneB = database.sceneDao().insert(scene(projectId, orderIndex = 1, number = "2"))

        database.shotDao().insert(shot(sceneA, durationSec = 4, status = ShotStatus.DONE, order = 0))
        database.shotDao().insert(shot(sceneA, durationSec = 5, status = ShotStatus.TODO, order = 1))
        database.shotDao().insert(shot(sceneB, durationSec = 6, status = ShotStatus.RESHOOT, order = 0))

        val summary = database.projectDao().observeProjectSummaries().first().single()

        assertEquals(projectId, summary.project.id)
        assertEquals(2, summary.sceneCount)
        assertEquals(3, summary.shotCount)
        assertEquals(15, summary.totalDuration)
        assertEquals(1, summary.doneCount)
    }

    @Test
    fun projectDetailLoadsRelationsAndCascadeDeleteRemovesChildren() = runTest {
        val projectId = database.projectDao().insert(project())
        val sceneId = database.sceneDao().insert(scene(projectId, orderIndex = 0, number = "1"))
        database.shotDao().insert(shot(sceneId, durationSec = 3, status = ShotStatus.DONE, order = 0))
        database.shotDao().insert(shot(sceneId, durationSec = 2, status = ShotStatus.TODO, order = 1))

        val detail = database.projectDao().observeProjectDetail(projectId).first()
        assertNotNull(detail)
        assertEquals(1, detail?.scenes?.size)
        assertEquals(2, detail?.shotCount)
        assertEquals(5, detail?.totalDurationSec)

        database.projectDao().deleteById(projectId)

        assertTrue(database.projectDao().observeProjectSummaries().first().isEmpty())
        assertTrue(database.sceneDao().getScenesForProject(projectId).isEmpty())
        assertTrue(database.shotDao().getShotsForScene(sceneId).isEmpty())
    }

    @Test
    fun projectCoverImageUriPersistsInVersion2Schema() = runTest {
        val storedUri = "content://com.shotbox.app.fileprovider/images/cover_abc.jpg"
        val projectId = database.projectDao().insert(project(coverImageUri = storedUri))

        assertEquals(storedUri, database.projectDao().getProject(projectId)?.coverImageUri)
        assertEquals(
            storedUri,
            database.projectDao().observeProjectSummaries().first().single().project.coverImageUri,
        )

        val loaded = requireNotNull(database.projectDao().getProject(projectId))
        database.projectDao().update(loaded.copy(coverImageUri = null))
        assertNull(database.projectDao().getProject(projectId)?.coverImageUri)
    }

    @Test
    fun editOrderQueryReturnsInterleavedShotsAcrossScenes() = runTest {
        val projectId = database.projectDao().insert(project())
        val sceneA = database.sceneDao().insert(scene(projectId, orderIndex = 0, number = "1"))
        val sceneB = database.sceneDao().insert(scene(projectId, orderIndex = 1, number = "2"))
        // Scene order: A0, A1, B0.  Edit order: A0, B0, A1.
        database.shotDao().insert(
            shot(sceneA, durationSec = 2, status = ShotStatus.TODO, order = 0)
                .copy(editOrder = 0, shotNumber = "1-1"),
        )
        database.shotDao().insert(
            shot(sceneA, durationSec = 2, status = ShotStatus.TODO, order = 1)
                .copy(editOrder = 2, shotNumber = "1-2"),
        )
        database.shotDao().insert(
            shot(sceneB, durationSec = 2, status = ShotStatus.TODO, order = 0)
                .copy(editOrder = 1, shotNumber = "2-1"),
        )

        val byEdit = database.shotDao().getShotsForProjectByEditOrder(projectId)
        // Scene-ordered detail still groups by scene.
        val detail = database.projectDao().observeProjectDetail(projectId).first()

        assertEquals(listOf("1-1", "2-1", "1-2"), byEdit.map { it.shotNumber })
        assertEquals(2, database.shotDao().maxEditOrder(projectId))
        assertEquals(listOf("1-1", "1-2"), detail?.scenes?.first()?.shots?.map { it.shotNumber })
    }

    private fun project(coverImageUri: String? = null) = Project(
        name = "测试项目",
        aspectRatio = AspectRatio.R16_9.name,
        coverColor = 0xFF46648F.toInt(),
        coverImageUri = coverImageUri,
        createdAt = 1_000L,
        updatedAt = 1_000L,
        isSample = false,
    )

    private fun scene(projectId: Long, orderIndex: Int, number: String) = Scene(
        projectId = projectId,
        orderIndex = orderIndex,
        number = number,
        title = "场 $number",
        location = "测试地点",
        timeOfDay = "DAY",
        notes = "",
    )

    private fun shot(
        sceneId: Long,
        durationSec: Int,
        status: ShotStatus,
        order: Int,
    ) = Shot(
        sceneId = sceneId,
        orderIndex = order,
        shotNumber = "00$order",
        shotSize = ShotSize.MEDIUM.name,
        cameraMove = CameraMove.STATIC.name,
        durationSec = durationSec,
        lens = "50mm",
        equipment = "测试设备",
        description = "画面",
        dialogue = "",
        notes = "",
        imageUri = null,
        status = status.name,
        createdAt = 1_000L,
        updatedAt = 1_000L,
    )
}
