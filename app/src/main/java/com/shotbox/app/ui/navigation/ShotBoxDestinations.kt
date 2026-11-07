package com.shotbox.app.ui.navigation

/** Frozen route names. No screen may hard-code a route string. */
object ShotBoxDestinations {
    const val PROJECTS = "projects"
    const val PROJECT_DETAIL = "project/{projectId}"
    const val SHOT_EDIT = "shot/{shotId}"
    const val SHOOT_LIST = "shoot/{projectId}"
    const val EXPORT = "export/{projectId}"
    const val STORYBOARD = "storyboard/{projectId}"
    const val ON_SET = "onset/{projectId}"
    const val SETTINGS = "settings"

    const val ARG_PROJECT_ID = "projectId"
    const val ARG_SHOT_ID = "shotId"

    fun projectDetail(projectId: Long): String = "project/$projectId"
    fun shotEdit(shotId: Long): String = "shot/$shotId"
    fun shootList(projectId: Long): String = "shoot/$projectId"
    fun export(projectId: Long): String = "export/$projectId"
    fun storyboard(projectId: Long): String = "storyboard/$projectId"
    fun onSet(projectId: Long): String = "onset/$projectId"
}
