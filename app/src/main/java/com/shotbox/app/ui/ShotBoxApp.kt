package com.shotbox.app.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shotbox.app.ui.navigation.ShotBoxBottomBar
import com.shotbox.app.ui.navigation.ShotBoxDestinations
import com.shotbox.app.ui.navigation.ShotBoxNavHost

@Composable
fun ShotBoxApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute == ShotBoxDestinations.PROJECTS ||
        currentRoute == ShotBoxDestinations.SETTINGS

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        // Each screen owns its top-bar insets; only the bottom bar is global.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                ShotBoxBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = { route ->
                        navController.navigate(route) {
                            popUpTo(ShotBoxDestinations.PROJECTS)
                            launchSingleTop = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        ShotBoxNavHost(
            navController = navController,
            modifier = Modifier.padding(innerPadding),
        )
    }
}
