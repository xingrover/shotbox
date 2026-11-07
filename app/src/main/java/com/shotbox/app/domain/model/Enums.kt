package com.shotbox.app.domain.model

import android.content.Context
import androidx.annotation.StringRes
import com.shotbox.app.R

/**
 * All enum values are persisted by [name] in Room. Never persist [labelRes]
 * or a Chinese label.
 */
enum class ShotSize(@StringRes val labelRes: Int) {
    EXTREME_WIDE(R.string.shot_size_extreme_wide),
    WIDE(R.string.shot_size_wide),
    MEDIUM(R.string.shot_size_medium),
    MEDIUM_CLOSE(R.string.shot_size_medium_close),
    CLOSE(R.string.shot_size_close),
    EXTREME_CLOSE(R.string.shot_size_extreme_close);

    companion object {
        fun fromStorage(value: String?): ShotSize =
            entries.firstOrNull { it.name == value } ?: MEDIUM
    }
}

enum class CameraMove(@StringRes val labelRes: Int) {
    STATIC(R.string.camera_move_static),
    PUSH(R.string.camera_move_push),
    PULL(R.string.camera_move_pull),
    PAN(R.string.camera_move_pan),
    TRACK(R.string.camera_move_track),
    FOLLOW(R.string.camera_move_follow),
    CRANE(R.string.camera_move_crane),
    HANDHELD(R.string.camera_move_handheld),
    ORBIT(R.string.camera_move_orbit);

    companion object {
        fun fromStorage(value: String?): CameraMove =
            entries.firstOrNull { it.name == value } ?: STATIC
    }
}

enum class ShotStatus(@StringRes val labelRes: Int) {
    TODO(R.string.shot_status_todo),
    DONE(R.string.shot_status_done),
    RESHOOT(R.string.shot_status_reshoot);

    companion object {
        fun fromStorage(value: String?): ShotStatus =
            entries.firstOrNull { it.name == value } ?: TODO
    }
}

enum class AspectRatio(@StringRes val labelRes: Int) {
    R16_9(R.string.aspect_ratio_16_9),
    R2_39(R.string.aspect_ratio_2_39),
    R4_3(R.string.aspect_ratio_4_3),
    R9_16(R.string.aspect_ratio_9_16);

    companion object {
        fun fromStorage(value: String?): AspectRatio =
            entries.firstOrNull { it.name == value } ?: R16_9
    }
}

fun ShotSize.label(context: Context): String = context.getString(labelRes)
fun CameraMove.label(context: Context): String = context.getString(labelRes)
fun ShotStatus.label(context: Context): String = context.getString(labelRes)
fun AspectRatio.label(context: Context): String = context.getString(labelRes)
