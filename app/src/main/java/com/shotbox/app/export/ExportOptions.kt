package com.shotbox.app.export

import com.shotbox.app.domain.model.ShotOrder

/**
 * User selectable content switches shared by every export format.
 *
 * Kept free of Android types so the export contract stays stable and testable.
 */
data class ExportOptions(
    val includeImages: Boolean = true,
    val includeDialogue: Boolean = true,
    val includeNotes: Boolean = true,
    /**
     * [ShotOrder.SCENE] groups the sheet by scene (shooting board);
     * [ShotOrder.TIMELINE] follows the final-cut edit order and repeats a
     * scene header whenever the cut returns to that scene.
     */
    val order: ShotOrder = ShotOrder.SCENE,
)