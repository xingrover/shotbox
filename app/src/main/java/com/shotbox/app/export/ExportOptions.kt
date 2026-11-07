package com.shotbox.app.export

/**
 * User selectable content switches shared by every export format.
 *
 * Kept free of Android types so the export contract stays stable and testable.
 */
data class ExportOptions(
    val includeImages: Boolean = true,
    val includeDialogue: Boolean = true,
    val includeNotes: Boolean = true,
)
