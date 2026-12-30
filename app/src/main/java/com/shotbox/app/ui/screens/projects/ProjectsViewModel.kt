package com.shotbox.app.ui.screens.projects

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shotbox.app.R
import com.shotbox.app.data.local.relation.ProjectSummary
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ProjectsUiState {
    data object Loading : ProjectsUiState
    data class Success(val projects: List<ProjectSummary>) : ProjectsUiState
    data class Error(@StringRes val messageRes: Int) : ProjectsUiState
}

sealed interface ProjectsEvent {
    data class Message(@StringRes val messageRes: Int) : ProjectsEvent
    data object ProjectCreated : ProjectsEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectsViewModel(
    private val repository: StoryboardRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val retryTrigger = MutableStateFlow(0)
    private val mutableEvents = MutableSharedFlow<ProjectsEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<ProjectsEvent> = mutableEvents.asSharedFlow()

    val uiState: StateFlow<ProjectsUiState> = combine(query, retryTrigger) { currentQuery, _ ->
        currentQuery
    }
        .flatMapLatest { currentQuery ->
            repository.observeProjects()
                .map<List<ProjectSummary>, ProjectsUiState> { projects ->
                    val keyword = currentQuery.trim()
                    val filtered = if (keyword.isEmpty()) {
                        projects
                    } else {
                        projects.filter { summary ->
                            summary.project.name.contains(keyword, ignoreCase = true)
                        }
                    }
                    ProjectsUiState.Success(filtered)
                }
                .catch { emit(ProjectsUiState.Error(R.string.error_load_failed)) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProjectsUiState.Loading,
        )

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun retry() {
        retryTrigger.value += 1
    }

    fun createProject(
        name: String,
        aspectRatio: AspectRatio,
        coverColor: Int,
        coverImageUri: String? = null,
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            try {
                repository.createProject(
                    name = name.trim(),
                    aspectRatio = aspectRatio,
                    coverColor = coverColor,
                    coverImageUri = coverImageUri,
                )
                mutableEvents.tryEmit(ProjectsEvent.ProjectCreated)
                mutableEvents.tryEmit(ProjectsEvent.Message(R.string.ui_projects_snack_created))
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableEvents.tryEmit(
                    ProjectsEvent.Message(R.string.ui_projects_snack_create_failed),
                )
            }
        }
    }

    fun renameProject(projectId: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            try {
                val project = repository.getProject(projectId) ?: return@launch
                repository.updateProject(project.copy(name = name.trim()))
                mutableEvents.tryEmit(ProjectsEvent.Message(R.string.ui_projects_snack_renamed))
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableEvents.tryEmit(
                    ProjectsEvent.Message(R.string.ui_projects_snack_rename_failed),
                )
            }
        }
    }

    fun duplicateProject(projectId: Long) {
        viewModelScope.launch {
            try {
                val newId = repository.duplicateProject(projectId)
                if (newId != null) {
                    mutableEvents.tryEmit(
                        ProjectsEvent.Message(R.string.ui_projects_snack_duplicated),
                    )
                } else {
                    mutableEvents.tryEmit(
                        ProjectsEvent.Message(R.string.ui_projects_snack_duplicate_failed),
                    )
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableEvents.tryEmit(
                    ProjectsEvent.Message(R.string.ui_projects_snack_duplicate_failed),
                )
            }
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            try {
                repository.deleteProject(projectId)
                mutableEvents.tryEmit(ProjectsEvent.Message(R.string.ui_projects_snack_deleted))
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableEvents.tryEmit(
                    ProjectsEvent.Message(R.string.ui_projects_snack_delete_failed),
                )
            }
        }
    }
}
