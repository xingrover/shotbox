package com.shotbox.app.data

import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.SceneWithShots
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.ShotStatus
import com.shotbox.app.ui.components.storyboard.buildStoryFrames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Storyboard / on-set frames must play in edit order, not scene order. */
class StoryFrameOrderTest {

    @Test
    fun storyFramesFollowEditOrderAndMarkEachSceneRunStart() {
        // Edit: A1, B1, B2, A2
        val a1 = shot(id = 1, sceneId = 10, orderIndex = 0, editOrder = 0, number = "1-1")
        val a2 = shot(id = 2, sceneId = 10, orderIndex = 1, editOrder = 3, number = "1-2")
        val b1 = shot(id = 3, sceneId = 20, orderIndex = 0, editOrder = 1, number = "2-1")
        val b2 = shot(id = 4, sceneId = 20, orderIndex = 1, editOrder = 2, number = "2-2")
        val detail = ProjectDetail(
            project = Project(
                id = 1,
                name = "测试项目",
                aspectRatio = AspectRatio.R16_9.name,
                coverColor = 0,
                createdAt = 0L,
                updatedAt = 0L,
                isSample = false,
            ),
            scenes = listOf(
                SceneWithShots(scene(10, 0, "A"), listOf(a1, a2)),
                SceneWithShots(scene(20, 1, "B"), listOf(b1, b2)),
            ),
        )

        val frames = buildStoryFrames(detail)

        assertEquals(listOf("1-1", "2-1", "2-2", "1-2"), frames.map { it.shot.shotNumber })
        assertEquals(listOf(0, 1, 2, 3), frames.map { it.globalIndex })
        // Scene A starts twice because the cut returns to it.
        assertEquals(listOf(true, true, false, true), frames.map { it.isSceneStart })
        assertEquals(listOf(0, 0, 1, 0), frames.map { it.sceneIndex })
        assertFalse(frames[2].isSceneStart)
        assertTrue(frames[3].isSceneStart)
    }

    private fun scene(id: Long, order: Int, title: String) = Scene(
        id = id,
        projectId = 1,
        orderIndex = order,
        number = if (title == "A") "1" else "2",
        title = title,
        location = "",
        timeOfDay = "DAY",
        notes = "",
    )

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
        description = "",
        dialogue = "",
        notes = "",
        imageUri = null,
        status = ShotStatus.TODO.name,
        createdAt = 0L,
        updatedAt = 0L,
    )
}