package com.shotbox.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Shared gradients. A gradient is only allowed where one light source makes
 * sense (buttons, progress, card top-light), never as a decorative banner.
 */
object ShotBoxBrushes {
    /** Primary button / FAB fill: vermilion to a warmer orange. */
    val Amber = Brush.horizontalGradient(listOf(ShotBoxPrimary, Color(0xFFFF7A45)))

    /** Progress fills; reads as "lit from the left" on the paper track. */
    val Progress = Brush.horizontalGradient(listOf(ShotBoxPrimary, Color(0xFFFF9E5E)))

    /** Top-light on cards: a barely brighter sheen fading into the card colour. */
    val CardTopLight = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.6f), Color.Transparent),
    )
}

/** Card fill: crisp white at the top sinking to a barely warm paper bottom. */
@Composable
fun cardSurfaceBrush(): Brush = Brush.verticalGradient(
    listOf(
        MaterialTheme.colorScheme.surface,
        MaterialTheme.colorScheme.surfaceContainerLow,
    ),
)

/** Sheet / dialog fill: a clean lifted white. */
@Composable
fun elevatedSurfaceBrush(): Brush = Brush.verticalGradient(
    listOf(
        MaterialTheme.colorScheme.surfaceContainerLowest,
        MaterialTheme.colorScheme.surfaceContainerLowest,
    ),
)

/** Soft ambient shadow for paper cards on the warm canvas. */
val ShotBoxCardShadow = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.05f), Color.Black.copy(alpha = 0.09f)))