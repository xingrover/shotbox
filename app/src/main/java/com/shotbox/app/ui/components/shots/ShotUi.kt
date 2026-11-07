package com.shotbox.app.ui.components.shots

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.shotbox.app.domain.model.AspectRatio
import java.util.Locale

/** Tabular-looking label font for shot numbers, durations and counters. */
val ShotMono: FontFamily = FontFamily.Monospace

val ShotRowHeight = 72.dp

/** Display ratio of a project aspect ratio. */
val AspectRatio.frameRatio: Float
    get() = when (this) {
        AspectRatio.R16_9 -> 16f / 9f
        AspectRatio.R2_39 -> 2.39f
        AspectRatio.R4_3 -> 4f / 3f
        AspectRatio.R9_16 -> 9f / 16f
    }

/** "4s" / "1:12" compact duration used inside dense rows. */
fun formatShotDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return if (safe >= 60) {
        String.format(Locale.US, "%d:%02d", safe / 60, safe % 60)
    } else {
        "${safe}s"
    }
}

/** "00:30.0" project-style timecode. */
fun formatTotalDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d.0", safe / 60, safe % 60)
}

/** Scene numbers are free text; zero-pad plain integers for the HUD. */
fun displaySceneNumber(raw: String?): String {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return "—"
    return if (value.all(Char::isDigit) && value.length == 1) "0$value" else value
}
