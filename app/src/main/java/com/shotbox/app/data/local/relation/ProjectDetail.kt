package com.shotbox.app.data.local.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot

/** Aggregate row for the projects list. Counts and duration are computed in SQL. */
data class ProjectSummary(
    @Embedded val project: Project,
    val sceneCount: Int,
    val shotCount: Int,
    val totalDuration: Int,
    val doneCount: Int,
)

data class SceneWithShots(
    @Embedded val scene: Scene,
    @Relation(parentColumn = "id", entityColumn = "sceneId")
    val shots: List<Shot>,
)

/** Project detail graph. Scene/shot lists are sorted by the repository. */
data class ProjectDetail(
    @Embedded val project: Project,
    @Relation(
        entity = Scene::class,
        parentColumn = "id",
        entityColumn = "projectId",
    )
    val scenes: List<SceneWithShots>,
)

val ProjectDetail.shotCount: Int
    get() = scenes.sumOf { it.shots.size }

val ProjectDetail.totalDurationSec: Int
    get() = scenes.sumOf { scene -> scene.shots.sumOf { it.durationSec } }
