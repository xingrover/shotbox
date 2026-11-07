package com.shotbox.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.shotbox.app.ShotBoxApplication
import com.shotbox.app.data.repository.StoryboardRepository
import com.shotbox.app.ui.screens.projectdetail.ProjectDetailViewModel
import com.shotbox.app.ui.screens.projects.ProjectsViewModel
import com.shotbox.app.ui.screens.settings.SettingsViewModel
import com.shotbox.app.ui.screens.shotedit.ShotEditViewModel
import com.shotbox.app.ui.screens.shootlist.ShootListViewModel

/** Manual factory: the project deliberately does not use Hilt. */
class ShotBoxViewModelFactory(
    private val repository: StoryboardRepository,
    private val projectId: Long = 0L,
    private val shotId: Long = 0L,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val viewModel: ViewModel = when {
            modelClass.isAssignableFrom(ProjectsViewModel::class.java) ->
                ProjectsViewModel(repository)

            modelClass.isAssignableFrom(ProjectDetailViewModel::class.java) ->
                ProjectDetailViewModel(repository, projectId)

            modelClass.isAssignableFrom(ShotEditViewModel::class.java) ->
                ShotEditViewModel(repository, shotId)

            modelClass.isAssignableFrom(ShootListViewModel::class.java) ->
                ShootListViewModel(repository, projectId)

            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(repository)

            else -> error("Unknown ViewModel class: ${modelClass.name}")
        }
        return viewModel as T
    }
}

@Composable
fun rememberShotBoxViewModelFactory(
    projectId: Long = 0L,
    shotId: Long = 0L,
): ShotBoxViewModelFactory {
    val application = LocalContext.current.applicationContext as ShotBoxApplication
    return remember(application, projectId, shotId) {
        ShotBoxViewModelFactory(application.repository, projectId, shotId)
    }
}
