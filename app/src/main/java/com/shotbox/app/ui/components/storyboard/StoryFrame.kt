package com.shotbox.app.ui.components.storyboard

import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.timelineEntries
import com.shotbox.app.domain.model.ShotStatus

/**
 * One flat animatic frame: a shot plus the scene it belongs to.
 *
 * [globalIndex] is the position inside the whole project in edit order, while
 * [sceneIndex] counts shots inside the current contiguous run of this scene
 * and [isSceneStart] marks the first frame of such a run, so the film strip
 * and HUD can label scenes even when the edit cuts back to a scene later.
 */
data class StoryFrame(
    val scene: Scene,
    val shot: Shot,
    val globalIndex: Int,
    val sceneIndex: Int,
    val isSceneStart: Boolean,
) {
    val id: Long get() = shot.id
    val status: ShotStatus get() = ShotStatus.fromStorage(shot.status)
}

/** Scene filter chip source. [sceneId] is null for the "all scenes" entry. */
data class StorySceneFilter(
    val sceneId: Long?,
    val number: String,
    val title: String,
    val count: Int,
)

/**
 * Flattens the project into frames in edit / final-cut order ("剪辑顺序").
 * This is the order the film will actually play, not the shooting order.
 */
fun buildStoryFrames(detail: ProjectDetail): List<StoryFrame> {
    val frames = ArrayList<StoryFrame>()
    var previousSceneId = -1L
    var sceneIndex = 0
    detail.timelineEntries().forEachIndexed { globalIndex, entry ->
        if (entry.scene.id != previousSceneId) {
            previousSceneId = entry.scene.id
            sceneIndex = 0
        }
        frames += StoryFrame(
            scene = entry.scene,
            shot = entry.shot,
            globalIndex = globalIndex,
            sceneIndex = sceneIndex,
            isSceneStart = sceneIndex == 0,
        )
        sceneIndex += 1
    }
    return frames
}

fun buildSceneFilters(frames: List<StoryFrame>): List<StorySceneFilter> {
    val filters = ArrayList<StorySceneFilter>()
    filters += StorySceneFilter(sceneId = null, number = "", title = "", count = frames.size)
    frames.forEach { frame ->
        if (filters.none { it.sceneId == frame.scene.id }) {
            val count = frames.count { it.scene.id == frame.scene.id }
            filters += StorySceneFilter(
                sceneId = frame.scene.id,
                number = frame.scene.number,
                title = frame.scene.title,
                count = count,
            )
        }
    }
    return filters
}

/** First not-yet-done frame, falling back to the first frame. */
fun List<StoryFrame>.firstUnfinishedIndex(): Int {
    val index = indexOfFirst { it.status != ShotStatus.DONE }
    return if (index >= 0) index else 0
}
