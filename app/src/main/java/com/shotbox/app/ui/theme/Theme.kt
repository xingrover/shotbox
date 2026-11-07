package com.shotbox.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ShotBoxDarkColors = darkColorScheme(
    primary = ShotBoxPrimary,
    onPrimary = ShotBoxOnPrimary,
    primaryContainer = ShotBoxPrimary,
    onPrimaryContainer = ShotBoxOnPrimary,
    secondary = ShotBoxSecondary,
    onSecondary = ShotBoxOnPrimary,
    background = ShotBoxBg,
    onBackground = ShotBoxOnSurface,
    surface = ShotBoxSurface,
    onSurface = ShotBoxOnSurface,
    surfaceVariant = ShotBoxSurfaceVariant,
    onSurfaceVariant = ShotBoxOnSurfaceVariant,
    outline = ShotBoxOutline,
    error = ShotBoxError,
    onError = ShotBoxOnPrimary,
)

@Composable
fun ShotBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShotBoxDarkColors,
        typography = ShotBoxTypography,
        content = content,
    )
}
