package com.shotbox.app.export

import android.content.Context
import com.shotbox.app.R
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.SceneWithShots
import com.shotbox.app.data.local.relation.orderedShotGroups
import com.shotbox.app.data.local.relation.shotCount
import com.shotbox.app.data.local.relation.totalDurationSec
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotOrder
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.label

/**
 * Scenes that actually carry shots, in the requested order. Empty scenes are
 * hidden from every export. In [ShotOrder.TIMELINE] a scene can appear more
 * than once (once per contiguous run of its shots in the edit).
 */
internal fun ProjectDetail.exportScenes(
    order: ShotOrder = ShotOrder.SCENE,
): List<SceneWithShots> = orderedShotGroups(order)

/** Translates the persisted enum names into the user facing Chinese labels. */
internal class ExportLabels(private val context: Context) {

    fun aspect(value: String): String = AspectRatio.fromStorage(value).label(context)

    fun shotSize(value: String): String = ShotSize.fromStorage(value).label(context)

    fun cameraMove(value: String): String = CameraMove.fromStorage(value).label(context)

    fun dayNight(value: String?): String =
        if (value.equals(TIME_OF_DAY_NIGHT, ignoreCase = true)) {
            context.getString(R.string.export_day_night_night)
        } else {
            context.getString(R.string.export_day_night_day)
        }

    fun sceneNumber(scene: Scene): String =
        scene.number.ifBlank { (scene.orderIndex + 1).toString() }

    fun sceneTitle(scene: Scene): String =
        scene.title.ifBlank { context.getString(R.string.export_scene_untitled) }

    fun sceneLocation(scene: Scene): String =
        scene.location.ifBlank { context.getString(R.string.export_unknown_location) }

    fun sceneHeading(scene: Scene): String = context.getString(
        R.string.export_scene_heading,
        sceneNumber(scene),
        sceneTitle(scene),
    )

    /** `远景 / 固定` */
    fun shotMeta(shot: Shot): String = context.getString(
        R.string.export_shot_meta,
        shotSize(shot.shotSize),
        cameraMove(shot.cameraMove),
    )

    fun sceneStats(scene: SceneWithShots): String = context.getString(
        R.string.export_scene_stats,
        scene.shots.size,
        ExportFormats.clock(scene.shots.sumOf { it.durationSec }),
    )

    fun totalStats(detail: ProjectDetail): String = context.getString(
        R.string.export_total_stats,
        aspect(detail.project.aspectRatio),
        detail.exportScenes().size,
        detail.shotCount,
        ExportFormats.clock(detail.totalDurationSec),
    )

    fun dialogueLine(shot: Shot): String =
        context.getString(R.string.export_shot_dialogue, ExportFormats.singleLine(shot.dialogue))

    fun notesLine(shot: Shot): String =
        context.getString(R.string.export_shot_note, ExportFormats.singleLine(shot.notes))

    companion object {
        const val TIME_OF_DAY_NIGHT = "NIGHT"
    }
}
