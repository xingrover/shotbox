package com.shotbox.app.domain.model

/**
 * How shots are sequenced across the app.
 *
 * [SCENE] groups shots under their scene (shooting / director view) while
 * [TIMELINE] is a flat project-wide list in final-cut order ("剪辑顺序") that
 * may interleave shots from different scenes.
 */
enum class ShotOrder {
    SCENE,
    TIMELINE,
    ;

    fun toggled(): ShotOrder = if (this == SCENE) TIMELINE else SCENE
}