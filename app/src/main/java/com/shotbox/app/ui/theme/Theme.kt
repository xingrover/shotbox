package com.shotbox.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Material mapping for the light "daylight studio" palette. Every M3 surface
 * role is filled so bottom sheets, menus and dialogs pick the right lift
 * automatically on a paper-white canvas.
 */
private val ShotBoxLightColors = lightColorScheme(
    primary = ShotBoxPrimary,
    onPrimary = ShotBoxOnPrimary,
    primaryContainer = ShotBoxPrimaryContainer,
    onPrimaryContainer = ShotBoxOnPrimaryContainer,
    inversePrimary = Color(0xFFFFB596),
    secondary = ShotBoxSecondary,
    onSecondary = Color.White,
    secondaryContainer = ShotBoxSecondaryContainer,
    onSecondaryContainer = ShotBoxOnSecondaryContainer,
    tertiary = ShotBoxTertiary,
    onTertiary = Color.White,
    tertiaryContainer = ShotBoxTertiaryContainer,
    onTertiaryContainer = Color(0xFF0F5138),
    error = ShotBoxError,
    onError = Color.White,
    errorContainer = Color(0xFFFDE8E8),
    onErrorContainer = Color(0xFF8E1B1F),
    background = ShotBoxBg,
    onBackground = ShotBoxOnSurface,
    surface = ShotBoxSurface,
    onSurface = ShotBoxOnSurface,
    surfaceVariant = ShotBoxSurfaceVariant,
    onSurfaceVariant = ShotBoxOnSurfaceVariant,
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFF1B1A17),
    inverseOnSurface = Color(0xFFF7F5F2),
    outline = ShotBoxOutline,
    outlineVariant = ShotBoxOutlineVariant,
    scrim = ShotBoxScrim,
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE7E4DE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBFAF8),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF1EFEA),
    surfaceContainerHighest = Color(0xFFE9E6E0),
)

/** 20dp cards, 16dp controls, 28dp sheets: soft, modern corners. */
private val ShotBoxShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ShotBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShotBoxLightColors,
        typography = ShotBoxTypography,
        shapes = ShotBoxShapes,
        content = content,
    )
}