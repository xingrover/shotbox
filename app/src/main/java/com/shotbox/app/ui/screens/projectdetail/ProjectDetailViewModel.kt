package com.shotbox.app.ui.screens.projectdetail

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shotbox.app.R
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.SceneWithShots
import com.shotbox.app.data.local.relation.timelineShots
import com.shotbox.app.data.repository.StoryboardRepository
import com.shotbox.app.domain.model.AspectRatio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ProjectDetailUiState {
    data object Loading : ProjectDetailUiState
    data class Success(val detail: ProjectDetail) : ProjectDetailUiState
    data class Error(@StringRes val messageRes: Int) : ProjectDetailUiState
}

sealed interface ProjectDetailEvent {
    data class Message(@StringRes val messageRes: Int) : ProjectDetailEvent
    data class OpenShot(val shotId: Long) : ProjectDetailEvent
    data object ProjectDeleted : ProjectDetailEvent
    data class ProjectDuplicated(val projectId: Long) : ProjectDetailEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectDetailViewModel(
    private val repository: StoryboardRepository,
    private val projectId: Long,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)
    private val mutableEvents = MutableSharedFlow<ProjectDetailEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<ProjectDetailEvent> = mutableEvents.asSharedFlow()

    val uiState: StateFlow<ProjectDetailUiState> = retryTrigger
        .flatMapLatest {
            repository.observeProjectDetail(projectId)
                .map<ProjectDetail?, ProjectDetailUiState> { detail ->
                    if (detail == null) {
                        ProjectDetailUiState.Error(R.string.error_project_not_found)
                    } else {
                        ProjectDetailUiState.Success(detail)
                    }
                }
                .catch { emit(ProjectDetailUiState.Error(R.string.error_load_failed)) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProjectDetailUiState.Loading,
        )

    fun retry() {
        retryTrigger.value += 1
    }

    fun renameProject(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            try {
                val project = repository.getProject(projectId) ?: return@launch
                repository.updateProject(project.copy(name = name.trim()))
                emitMessage(R.string.ui_projects_project_renamed)
            } catch (error: Exception) {
                handleFailure(error, R.string.ui_projects_project_rename_failed)
            }
        }
    }

    fun duplicateProject() {
        viewModelScope.launch {
            try {
                val newId = repository.duplicateProject(projectId)
                if (newId == null) {
                    emitMessage(R.string.ui_projects_project_duplicate_failed)
                } else {
                    mutableEvents.tryEmit(ProjectDetailEvent.ProjectDuplicated(newId))
                    emitMessage(R.string.ui_projects_project_duplicated)
                }
            } catch (error: Exception) {
                handleFailure(error, R.string.ui_projects_project_duplicate_failed)
            }
        }
    }

    fun deleteProject() {
        viewModelScope.launch {
            try {
                repository.deleteProject(projectId)
                mutableEvents.tryEmit(ProjectDetailEvent.ProjectDeleted)
                emitMessage(R.string.ui_projects_project_deleted)
            } catch (error: Exception) {
                handleFailure(error, R.string.ui_projects_project_delete_failed)
            }
        }
    }

    fun updateAspectRatio(ratio: AspectRatio) {
        viewModelScope.launch {
            try {
                val project = repository.getProject(projectId) ?: return@launch
                if (project.aspectRatio == ratio.name) return@launch
                repository.updateProject(project.copy(aspectRatio = ratio.name))
            } catch (error: Exception) {
                handleFailure(error, R.string.ui_projects_snack_save_failed)
            }
        }
    }

    fun createScene(
        number: String,
        title: String,
        location: String,
        timeOfDay: String,
        notes: String,
    ) {
        if (number.isBlank() || title.isBlank()) return
        viewModelScope.launch {
            try {
                repository.createScene(
                    projectId = projectId,
                    number = number.trim(),
                    title = title.trim(),
                    location = location.trim(),
                    timeOfDay = timeOfDay,
                    notes = notes.trim(),
                )
                emitMessage(R.string.ui_projects_scene_created)
            } catch (error: Exception) {
                handleFailure(error, R.string.ui_projects_scene_save_failed)
            }
        }
    }

    fun updateScene(
        scene: Scene,
        number: String,
        title: String,
        location: String,
        timeOfDay: String,
        notes: String,
    ) {
        if (number.isBlank() || title.isBlank()) return
        viewModelScope.launch {
            try {
                repository.updateScene(
                    scene.copy(
                        number = number.trim(),
                        title = title.trim(),
                        location = location.trim(),
                        timeOfDay = timeOfDay,
                        notes = notes.trim(),
                    ),
                )
                emitMessage(R.string.ui_projects_scene_updated)
            } catch (error: Exception) {
                handleFailure(error, R.string.ui_projects_scene_save_failed)
            }
        }
    }

    fun deleteScene(sceneId: Long) {
        viewModelScope.launch {
            try {
                repository.deleteScene(sceneId)
                emitMessage(R.string.ui_projects_scene_deleted)
            } catch (error: Exception) {
                handleFailure(error, R.string.ui_projects_scene_delete_failed)
            }
        }
    }

    fun createShot(scene: SceneWithShots) {
        viewModelScope.launch {
            try {
                val prefix = "${scene.scene.number}-"
                val suffixes = scene.shots.mapNotNull { shot ->
                    shot.shotNumber.substringAfter(prefix, "").toIntOrNull()
                }
                val nextSequence = suffixes.maxOrNull()?.plus(1)
                    ?: ((scene.shots.maxOfOrNull { it.orderIndex } ?: -1) + 2)
                val shotId = repository.createShot(
                    sceneId = scene.scene.id,
                    shotNumber = "$prefix$nextSequence",
                )
                mutableEvents.tryEmit(ProjectDetailEvent.OpenShot(shotId))
                emitMessage(R.string.ui_projects_shot_added)
            } catch (error: Exception) {
                handleFailure(error, R.string.ui_projects_shot_add_failed)
            }
        }
    }

    fun moveShot(shotId: Long, targetIndex: Int) {
        val current = uiState.value as? ProjectDetailUiState.Success ?: return
        val scene = current.detail.scenes.firstOrNull { sceneWithShots ->
            sceneWithShots.shots.any { it.id == shotId }
        } ?: return
        val shots = scene.shots.toMutableList()
        val fromIndex = shots.indexOfFirst { it.id == shotId }
        if (fromIndex < 0) return
        val toIndex = targetIndex.coerceIn(0, shots.lastIndex)
        if (fromIndex == toIndex) return

        val moved = shots.removeAt(fromIndex)
        shots.add(toIndex, moved)
        viewModelScope.launch {
            try {
                shots.forEachIndexed { index, shot ->
                    if (shot.orderIndex != index) {
                        repository.saveShot(shot.copy(orderIndex = index))
                    }
                }
                emitMessage(R.string.ui_projects_shot_moved)
            } catch (error: Exception) {
                handleFailure(error, R.string.ui_projects_shot_move_failed)
            }
        }
    }

    /**
     * Moves a shot to [targetIndex] in the project-wide edit order
     * ("剪辑顺序"). Shots may come from different scenes, so the whole
     * timeline is renumbered 0..n-1 in one repository call.
     */
    fun moveTimelineShot(shotId: Long, targetIndex: Int) {
        val current = uiState.value as? ProjectDetailUiState.Success ?: return
        val orderedIds = current.detail.timelineShots().map { it.id }.toMutableList()
        val fromIndex = orderedIds.indexOf(shotId)
        if (fromIndex < 0) return
        val toIndex = targetIndex.coerceIn(0, orderedIds.lastIndex)
        if (fromIndex == toIndex) return

        orderedIds.removeAt(fromIndex)
        orderedIds.add(toIndex, shotId)
        viewModelScope.launch {
            try {
                repository.reorderShotsByEditOrder(projectId, orderedIds)
                emitMessage(R.string.ui_projects_shot_moved)
            } catch (error: Exception) {
                handleFailure(error, R.string.ui_projects_shot_move_failed)
            }
        }
    }

    private fun emitMessage(@StringRes messageRes: Int) {
        mutableEvents.tryEmit(ProjectDetailEvent.Message(messageRes))
    }

    private fun handleFailure(error: Exception, @StringRes messageRes: Int) {
        if (error is CancellationException) throw error
        emitMessage(messageRes)
    }
}
