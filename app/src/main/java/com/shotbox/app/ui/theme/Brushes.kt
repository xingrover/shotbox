package com.shotbox.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Shared gradients. The design rule from DESIGN.md still holds: a gradient
 * is only allowed where a single warm light source makes sense (buttons,
 * progress, card top-light), never as a decorative banner.
 */
object ShotBoxBrushes {
    /** Primary button / FAB fill: amber to a deeper tungsten orange. */
    val Amber = Brush.horizontalGradient(listOf(ShotBoxPrimary, ShotBoxAmberDeep))

    /** Progress fills; reads as "lit from the left" on the dark track. */
    val Progress = Brush.horizontalGradient(listOf(ShotBoxPrimary, Color(0xFFFF9E5E)))

    /** Top-light on cards: a barely lighter surface fading into the card colour. */
    val CardTopLight = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.045f), Color.Transparent),
    )
}

/** Card fill: page surface at the top sinking one step darker at the bottom. */
@Composable
fun cardSurfaceBrush(): Brush = Brush.verticalGradient(
    listOf(
        MaterialTheme.colorScheme.surface,
        MaterialTheme.colorScheme.surfaceContainerLow,
    ),
)

/** Sheet / dialog fill, one step lighter than cards. */
@Composable
fun elevatedSurfaceBrush(): Brush = Brush.verticalGradient(
    listOf(
        MaterialTheme.colorScheme.surfaceContainerHighest,
        MaterialTheme.colorScheme.surfaceContainerHigh,
    ),
)
