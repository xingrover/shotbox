package com.shotbox.app.data

import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.SceneWithShots
import com.shotbox.app.data.local.relation.orderedShotGroups
import com.shotbox.app.data.local.relation.timelineEntries
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotOrder
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.ShotStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure JVM tests for the "按场次 / 剪辑顺序" ordering helpers (no Android). */
class ProjectOrderingTest {

    @Test
    fun timelineEntriesFollowEditOrderAcrossScenes() {
        val a1 = shot(id = 1, sceneId = 10, orderIndex = 0, editOrder = 0, number = "1-1")
        val a2 = shot(id = 2, sceneId = 10, orderIndex = 1, editOrder = 3, number = "1-2")
        val b1 = shot(id = 3, sceneId = 20, orderIndex = 0, editOrder = 1, number = "2-1")
        val b2 = shot(id = 4, sceneId = 20, orderIndex = 1, editOrder = 2, number = "2-2")
        val detail = detail(
            sceneA(a1, a2),
            sceneB(b1, b2),
        )

        val ids = detail.timelineEntries().map { it.shot.id }

        assertEquals(listOf(1L, 3L, 4L, 2L), ids)
    }

    @Test
    fun timelineEntriesExposeOwningSceneForEveryShot() {
        val a1 = shot(id = 1, sceneId = 10, orderIndex = 0, editOrder = 1, number = "1-1")
        val b1 = shot(id = 2, sceneId = 20, orderIndex = 0, editOrder = 0, number = "2-1")
        val detail = detail(sceneA(a1), sceneB(b1))

        val entries = detail.timelineEntries()

        assertEquals(listOf("2-1", "1-1"), entries.map { it.shot.shotNumber })
        assertEquals(listOf("B", "A"), entries.map { it.scene.title })
    }

    @Test
    fun timelineGroupsSplitIntoContiguousSceneRuns() {
        // Edit: A1, B1, B2, A2  →  [A: A1] [B: B1 B2] [A: A2]
        val a1 = shot(id = 1, sceneId = 10, orderIndex = 0, editOrder = 0, number = "1-1")
        val a2 = shot(id = 2, sceneId = 10, orderIndex = 1, editOrder = 3, number = "1-2")
        val b1 = shot(id = 3, sceneId = 20, orderIndex = 0, editOrder = 1, number = "2-1")
        val b2 = shot(id = 4, sceneId = 20, orderIndex = 1, editOrder = 2, number = "2-2")
        val detail = detail(sceneA(a1, a2), sceneB(b1, b2))

        val groups = detail.orderedShotGroups(ShotOrder.TIMELINE)

        assertEquals(3, groups.size)
        assertEquals(listOf("A", "B", "A"), groups.map { it.scene.title })
        assertEquals(
            listOf(
                listOf("1-1"),
                listOf("2-1", "2-2"),
                listOf("1-2"),
            ),
            groups.map { group -> group.shots.map { it.shotNumber } },
        )
    }

    @Test
    fun sceneOrderKeepsSceneGroupingAndDropsEmptyScenes() {
        val a1 = shot(id = 1, sceneId = 10, orderIndex = 0, editOrder = 9, number = "1-1")
        val a2 = shot(id = 2, sceneId = 10, orderIndex = 1, editOrder = 0, number = "1-2")
        val b1 = shot(id = 3, sceneId = 20, orderIndex = 0, editOrder = 5, number = "2-1")
        val empty = SceneWithShots(scene(id = 30, order = 2, title = "空场"), emptyList())
        val detail = detail(sceneA(a1, a2), sceneB(b1), empty)

        val groups = detail.orderedShotGroups(ShotOrder.SCENE)

        assertEquals(listOf("A", "B"), groups.map { it.scene.title })
        assertEquals(listOf("1-1", "1-2"), groups.first().shots.map { it.shotNumber })
    }

    @Test
    fun equalEditOrderFallsBackToIdSoLegacyDataStaysStable() {
        val first = shot(id = 5, sceneId = 10, orderIndex = 0, editOrder = 0, number = "old-1")
        val second = shot(id = 8, sceneId = 10, orderIndex = 1, editOrder = 0, number = "old-2")
        // Pass them in reverse id order on purpose.
        val detail = detail(SceneWithShots(scene(10, 0, "A"), listOf(second, first)))

        assertEquals(listOf(5L, 8L), detail.timelineEntries().map { it.shot.id })
        assertTrue(detail.orderedShotGroups(ShotOrder.TIMELINE).size == 1)
    }

    // ------------------------------------------------------------- Fixtures

    private fun detail(vararg scenes: SceneWithShots) = ProjectDetail(
        project = Project(
            id = 1,
            name = "测试项目",
            aspectRatio = AspectRatio.R16_9.name,
            coverColor = 0xFF46648F.toInt(),
            createdAt = 1_000L,
            updatedAt = 1_000L,
            isSample = false,
        ),
        scenes = scenes.toList(),
    )

    private fun scene(id: Long, order: Int, title: String) = Scene(
        id = id,
        projectId = 1,
        orderIndex = order,
        number = if (title == "A") "1" else "2",
        title = title,
        location = "测试地点",
        timeOfDay = "DAY",
        notes = "",
    )

    private fun sceneA(vararg shots: Shot) = SceneWithShots(scene(10, 0, "A"), shots.toList())

    private fun sceneB(vararg shots: Shot) = SceneWithShots(scene(20, 1, "B"), shots.toList())

    private fun shot(
        id: Long,
        sceneId: Long,
        orderIndex: Int,
        editOrder: Int,
        number: String,
    ) = Shot(
        id = id,
        sceneId = sceneId,
        orderIndex = orderIndex,
        editOrder = editOrder,
        shotNumber = number,
        shotSize = ShotSize.MEDIUM.name,
        cameraMove = CameraMove.STATIC.name,
        durationSec = 2,
        lens = "",
        equipment = "",
        description = "画面",
        dialogue = "",
        notes = "",
        imageUri = null,
        status = ShotStatus.TODO.name,
        createdAt = 1_000L,
        updatedAt = 1_000L,
    )
}