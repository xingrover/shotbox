package com.shotbox.app.ui.screens.shootlist

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shotbox.app.R
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.SceneWithShots
import com.shotbox.app.data.repository.StoryboardRepository
import com.shotbox.app.domain.model.ShotStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Client-side filter for the shoot list. */
enum class ShootFilter(val status: ShotStatus?) {
    ALL(null),
    TODO(ShotStatus.TODO),
    DONE(ShotStatus.DONE),
    RESHOOT(ShotStatus.RESHOOT),
    ;

    fun matches(value: ShotStatus): Boolean = status == null || status == value
}

data class ShootStats(
    val total: Int,
    val done: Int,
    val todo: Int,
    val reshoot: Int,
    val totalSec: Int,
    val doneSec: Int,
) {
    val progress: Float get() = if (total <= 0) 0f else done.toFloat() / total
    val percent: Int get() = (progress * 100f).roundToInt()
    val remainingSec: Int get() = (totalSec - doneSec).coerceAtLeast(0)
    val allDone: Boolean get() = total > 0 && done >= total
}

sealed interface ShootListUiState {
    data object Loading : ShootListUiState

    data class Success(
        val project: Project,
        val scenes: List<SceneWithShots>,
        val stats: ShootStats,
        val filter: ShootFilter,
    ) : ShootListUiState {
        /** Scenes trimmed to the active filter; empty scenes are dropped. */
        val visibleScenes: List<SceneWithShots>
            get() = scenes.mapNotNull { sceneWithShots ->
                val shots = sceneWithShots.shots.filter { shot ->
                    filter.matches(ShotStatus.fromStorage(shot.status))
                }
                if (shots.isEmpty()) null else sceneWithShots.copy(shots = shots)
            }

        val allShots: List<Shot> get() = scenes.flatMap { it.shots }

        val visibleShotCount: Int get() = visibleScenes.sumOf { it.shots.size }
    }

    data class Error(@StringRes val messageRes: Int) : ShootListUiState
}

class ShootListViewModel(
    private val repository: StoryboardRepository,
    private val projectId: Long,
) : ViewModel() {

    private val filter = MutableStateFlow(ShootFilter.ALL)

    val uiState: StateFlow<ShootListUiState> =
        combine(repository.observeProjectDetail(projectId), filter) { detail, activeFilter ->
            if (detail == null) {
                ShootListUiState.Error(R.string.error_project_not_found)
            } else {
                ShootListUiState.Success(
                    project = detail.project,
                    scenes = detail.scenes,
                    stats = detail.scenes.toStats(),
                    filter = activeFilter,
                )
            }
        }
            .catch { emit(ShootListUiState.Error(R.string.error_load_failed)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = ShootListUiState.Loading,
            )

    fun setFilter(value: ShootFilter) {
        filter.value = value
    }

    /** Row tap: DONE → TODO, anything else → DONE. */
    fun toggleStatus(shotId: Long) {
        viewModelScope.launch {
            val shot = repository.getShot(shotId) ?: return@launch
            val current = ShotStatus.fromStorage(shot.status)
            val next = if (current == ShotStatus.DONE) ShotStatus.TODO else ShotStatus.DONE
            repository.updateShotStatus(shotId, next)
        }
    }

    fun setStatus(shotId: Long, status: ShotStatus) {
        viewModelScope.launch {
            repository.updateShotStatus(shotId, status)
        }
    }

    /** Marks every not-yet-done shot of one scene as DONE. */
    fun batchMarkSceneDone(sceneId: Long) {
        val success = uiState.value as? ShootListUiState.Success ?: return
        val scene = success.scenes.firstOrNull { it.scene.id == sceneId } ?: return
        val pending = scene.shots.filter {
            ShotStatus.fromStorage(it.status) != ShotStatus.DONE
        }
        if (pending.isEmpty()) return
        viewModelScope.launch {
            pending.forEach { shot ->
                repository.updateShotStatus(shot.id, ShotStatus.DONE)
            }
        }
    }
}

private fun List<SceneWithShots>.toStats(): ShootStats {
    var total = 0
    var done = 0
    var todo = 0
    var reshoot = 0
    var totalSec = 0
    var doneSec = 0
    forEach { sceneWithShots ->
        sceneWithShots.shots.forEach { shot ->
            total += 1
            totalSec += shot.durationSec
            when (ShotStatus.fromStorage(shot.status)) {
                ShotStatus.DONE -> {
                    done += 1
                    doneSec += shot.durationSec
                }

                ShotStatus.RESHOOT -> reshoot += 1
                ShotStatus.TODO -> todo += 1
            }
        }
    }
    return ShootStats(
        total = total,
        done = done,
        todo = todo,
        reshoot = reshoot,
        totalSec = totalSec,
        doneSec = doneSec,
    )
}
