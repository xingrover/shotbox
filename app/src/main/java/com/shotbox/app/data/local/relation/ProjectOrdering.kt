package com.shotbox.app.data.local.relation

import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.domain.model.ShotOrder

/**
 * One shot paired with the scene it belongs to. Used by the flat edit-order
 * ("剪辑顺序") views where shots from different scenes are interleaved.
 */
data class TimelineEntry(
    val scene: Scene,
    val shot: Shot,
)

/**
 * All shots of the project in edit / final-cut order. Ties on [Shot.editOrder]
 * fall back to id so freshly migrated rows keep the legacy scene order.
 */
fun ProjectDetail.timelineEntries(): List<TimelineEntry> =
    scenes.flatMap { sceneWithShots ->
        sceneWithShots.shots.map { shot -> TimelineEntry(sceneWithShots.scene, shot) }
    }.sortedWith(compareBy({ it.shot.editOrder }, { it.shot.id }))

/** All shots of the project in edit / final-cut order. */
fun ProjectDetail.timelineShots(): List<Shot> = timelineEntries().map { it.shot }

/**
 * Groups the project's shots for [order]. Empty scenes are dropped.
 *
 * - [ShotOrder.SCENE]: one group per scene, shots in scene order.
 * - [ShotOrder.TIMELINE]: consecutive runs of the same scene in edit order.
 *   When the timeline cuts back to a scene, that scene produces another group
 *   (e.g. A1, A2, B1, A3 → [A: A1,A2], [B: B1], [A: A3]).
 *
 * Exports render one header per group, so both orders reuse the same renders.
 */
fun ProjectDetail.orderedShotGroups(order: ShotOrder): List<SceneWithShots> = when (order) {
    ShotOrder.SCENE -> scenes
        .sortedWith(compareBy({ it.scene.orderIndex }, { it.scene.id }))
        .map { sceneWithShots ->
            sceneWithShots.copy(
                shots = sceneWithShots.shots.sortedWith(
                    compareBy({ it.orderIndex }, { it.id }),
                ),
            )
        }
        .filter { it.shots.isNotEmpty() }

    ShotOrder.TIMELINE -> {
        val groups = ArrayList<SceneWithShots>()
        var runningScene: Scene? = null
        var runningShots = ArrayList<Shot>()
        timelineEntries().forEach { entry ->
            val current = runningScene
            if (current == null || current.id != entry.scene.id) {
                if (current != null) groups += SceneWithShots(current, runningShots)
                runningScene = entry.scene
                runningShots = ArrayList()
            }
            runningShots.add(entry.shot)
        }
        runningScene?.let { groups += SceneWithShots(it, runningShots) }
        groups
    }
}