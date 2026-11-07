package com.shotbox.app.ui.screens.settings

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shotbox.app.BuildConfig
import com.shotbox.app.R
import com.shotbox.app.data.local.relation.ProjectSummary
import com.shotbox.app.data.repository.StoryboardRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface SettingsUiState {
    data object Loading : SettingsUiState
    data class Success(
        val projectCount: Int,
        val appVersion: String,
    ) : SettingsUiState

    data class Error(@StringRes val messageRes: Int) : SettingsUiState
}

class SettingsViewModel(
    repository: StoryboardRepository,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = repository.observeProjects()
        .map<List<ProjectSummary>, SettingsUiState> { projects ->
            SettingsUiState.Success(
                projectCount = projects.size,
                appVersion = BuildConfig.VERSION_NAME,
            )
        }
        .catch { emit(SettingsUiState.Error(R.string.error_load_failed)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState.Loading,
        )
}
