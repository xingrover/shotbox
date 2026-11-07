package com.shotbox.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.shotbox.app.ui.screens.export.ExportScreen
import com.shotbox.app.ui.screens.projectdetail.ProjectDetailScreen
import com.shotbox.app.ui.screens.onset.OnSetScreen
import com.shotbox.app.ui.screens.projects.ProjectsScreen
import com.shotbox.app.ui.screens.settings.SettingsScreen
import com.shotbox.app.ui.screens.shotedit.ShotEditScreen
import com.shotbox.app.ui.screens.shootlist.ShootListScreen
import com.shotbox.app.ui.screens.storyboard.StoryboardScreen

@Composable
fun ShotBoxNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = ShotBoxDestinations.PROJECTS,
        modifier = modifier,
    ) {
        composable(ShotBoxDestinations.PROJECTS) {
            ProjectsScreen(
                onOpenProject = { projectId ->
                    navController.navigate(ShotBoxDestinations.projectDetail(projectId))
                },
            )
        }

        composable(
            route = ShotBoxDestinations.PROJECT_DETAIL,
            arguments = listOf(
                navArgument(ShotBoxDestinations.ARG_PROJECT_ID) { type = NavType.LongType },
            ),
        ) { entry ->
            val projectId = entry.arguments
                ?.getLong(ShotBoxDestinations.ARG_PROJECT_ID)
                ?: 0L
            ProjectDetailScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() },
                onOpenShot = { shotId ->
                    navController.navigate(ShotBoxDestinations.shotEdit(shotId))
                },
                onOpenShootList = {
                    navController.navigate(ShotBoxDestinations.shootList(projectId))
                },
                onOpenStoryboard = {
                    navController.navigate(ShotBoxDestinations.storyboard(projectId))
                },
                onExportProject = { id ->
                    navController.navigate(ShotBoxDestinations.export(id))
                },
                onOpenDuplicatedProject = { newProjectId ->
                    navController.navigate(ShotBoxDestinations.projectDetail(newProjectId))
                },
            )
        }

        composable(
            route = ShotBoxDestinations.SHOT_EDIT,
            arguments = listOf(
                navArgument(ShotBoxDestinations.ARG_SHOT_ID) { type = NavType.LongType },
            ),
        ) { entry ->
            val shotId = entry.arguments
                ?.getLong(ShotBoxDestinations.ARG_SHOT_ID)
                ?: 0L
            ShotEditScreen(
                shotId = shotId,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = ShotBoxDestinations.SHOOT_LIST,
            arguments = listOf(
                navArgument(ShotBoxDestinations.ARG_PROJECT_ID) { type = NavType.LongType },
            ),
        ) { entry ->
            val projectId = entry.arguments
                ?.getLong(ShotBoxDestinations.ARG_PROJECT_ID)
                ?: 0L
            ShootListScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() },
                onOpenOnSet = {
                    navController.navigate(ShotBoxDestinations.onSet(projectId))
                },
            )
        }

        composable(
            route = ShotBoxDestinations.STORYBOARD,
            arguments = listOf(
                navArgument(ShotBoxDestinations.ARG_PROJECT_ID) { type = NavType.LongType },
            ),
        ) { entry ->
            val projectId = entry.arguments
                ?.getLong(ShotBoxDestinations.ARG_PROJECT_ID)
                ?: 0L
            StoryboardScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() },
                onOpenShot = { shotId ->
                    navController.navigate(ShotBoxDestinations.shotEdit(shotId))
                },
            )
        }

        composable(
            route = ShotBoxDestinations.ON_SET,
            arguments = listOf(
                navArgument(ShotBoxDestinations.ARG_PROJECT_ID) { type = NavType.LongType },
            ),
        ) { entry ->
            val projectId = entry.arguments
                ?.getLong(ShotBoxDestinations.ARG_PROJECT_ID)
                ?: 0L
            OnSetScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() },
                onOpenShot = { shotId ->
                    navController.navigate(ShotBoxDestinations.shotEdit(shotId))
                },
            )
        }

        composable(
            route = ShotBoxDestinations.EXPORT,
            arguments = listOf(
                navArgument(ShotBoxDestinations.ARG_PROJECT_ID) { type = NavType.LongType },
            ),
        ) { entry ->
            val projectId = entry.arguments
                ?.getLong(ShotBoxDestinations.ARG_PROJECT_ID)
                ?: 0L
            ExportScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() },
            )
        }

        composable(ShotBoxDestinations.SETTINGS) {
            SettingsScreen(onBack = null)
        }
    }
}
