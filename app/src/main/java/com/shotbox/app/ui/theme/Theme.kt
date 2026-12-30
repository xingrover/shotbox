package com.shotbox.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Material mapping for the dark-room palette. Every M3 surface role is filled
 * so bottom sheets, menus and dialogs pick the right lift automatically; the
 * old code only mapped `surface` and `surfaceVariant`, which made sheets and
 * cards share one grey.
 */
private val ShotBoxDarkColors = darkColorScheme(
    primary = ShotBoxPrimary,
    onPrimary = ShotBoxOnPrimary,
    primaryContainer = ShotBoxPrimaryContainer,
    onPrimaryContainer = ShotBoxOnPrimaryContainer,
    inversePrimary = ShotBoxAmberDeep,
    secondary = ShotBoxSecondary,
    onSecondary = ShotBoxOnPrimary,
    secondaryContainer = ShotBoxSecondaryContainer,
    onSecondaryContainer = ShotBoxOnSecondaryContainer,
    tertiary = ShotBoxTertiary,
    onTertiary = ShotBoxOnPrimary,
    tertiaryContainer = ShotBoxTertiaryContainer,
    onTertiaryContainer = Color(0xFFFFD3C6),
    error = ShotBoxError,
    onError = ShotBoxOnPrimary,
    errorContainer = Color(0xFF3A1C1C),
    onErrorContainer = Color(0xFFFFD2D2),
    background = ShotBoxBg,
    onBackground = ShotBoxOnSurface,
    surface = ShotBoxSurface,
    onSurface = ShotBoxOnSurface,
    surfaceVariant = ShotBoxSurfaceVariant,
    onSurfaceVariant = ShotBoxOnSurfaceVariant,
    surfaceTint = Color.Transparent,
    inverseSurface = ShotBoxOnSurface,
    inverseOnSurface = ShotBoxBg,
    outline = ShotBoxOutline,
    outlineVariant = ShotBoxOutlineVariant,
    scrim = ShotBoxScrim,
    surfaceBright = ShotBoxSurfaceElevated,
    surfaceDim = ShotBoxBg,
    surfaceContainerLowest = Color(0xFF07070A),
    surfaceContainerLow = Color(0xFF101014),
    surfaceContainer = ShotBoxSurface,
    surfaceContainerHigh = ShotBoxSurfaceVariant,
    surfaceContainerHighest = ShotBoxSurfaceElevated,
)

/** 20dp cards, 16dp controls, 28dp sheets: a touch rounder than v1.3. */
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
        colorScheme = ShotBoxDarkColors,
        typography = ShotBoxTypography,
        shapes = ShotBoxShapes,
        content = content,
    )
}
