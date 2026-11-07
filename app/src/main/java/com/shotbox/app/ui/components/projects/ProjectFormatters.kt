package com.shotbox.app.ui.components.projects

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.shotbox.app.R
import com.shotbox.app.domain.model.AspectRatio
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** width / height for the frozen aspect-ratio enum. */
fun aspectRatioValue(ratio: AspectRatio): Float = when (ratio) {
    AspectRatio.R16_9 -> 16f / 9f
    AspectRatio.R2_39 -> 2.39f
    AspectRatio.R4_3 -> 4f / 3f
    AspectRatio.R9_16 -> 9f / 16f
}

/** Compact duration used on cards: 30s / 1:12 / 1:02:03. */
fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return when {
        safe < 60 -> "${safe}s"
        safe < 3600 -> "%d:%02d".format(Locale.US, safe / 60, safe % 60)
        else -> "%d:%02d:%02d".format(Locale.US, safe / 3600, (safe % 3600) / 60, safe % 60)
    }
}

/** Timecode with one decimal digit, as used in the storyboard documents. */
fun formatTimecode(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "%02d:%02d.0".format(Locale.US, safe / 60, safe % 60)
}

fun formatClock(timestamp: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))

/** "01", "02" ... keeps non-numeric scene numbers untouched. */
fun formatSceneNumber(number: String): String {
    val numeric = number.trim().toIntOrNull() ?: return number.trim()
    return numeric.toString().padStart(2, '0')
}

/** Next scene number for the "new scene" sheet. */
fun nextSceneNumber(numbers: List<String>): String {
    val max = numbers.mapNotNull { it.trim().toIntOrNull() }.maxOrNull() ?: 0
    return (max + 1).toString()
}

/**
 * Relative timestamp for project cards: 刚刚 / x 分钟前 / 今天 HH:mm /
 * 昨天 HH:mm / M月d日 / yyyy年M月d日.
 */
@Composable
fun relativeTimeLabel(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diffMinutes = ((now - timestamp).coerceAtLeast(0L)) / 60_000L
    val clock = remember(timestamp) { formatClock(timestamp) }
    val timestampCalendar = remember(timestamp) {
        Calendar.getInstance().apply { timeInMillis = timestamp }
    }
    val nowCalendar = remember(now) {
        Calendar.getInstance().apply { timeInMillis = now }
    }
    return when {
        diffMinutes < 1L -> stringResource(R.string.ui_projects_time_just_now)
        diffMinutes < 60L -> stringResource(R.string.ui_projects_time_minutes, diffMinutes.toInt())
        isSameDay(timestampCalendar, nowCalendar) ->
            stringResource(R.string.ui_projects_time_today, clock)
        isYesterday(timestampCalendar, nowCalendar) ->
            stringResource(R.string.ui_projects_time_yesterday, clock)
        timestampCalendar.get(Calendar.YEAR) == nowCalendar.get(Calendar.YEAR) ->
            stringResource(
                R.string.ui_projects_time_month_day,
                timestampCalendar.get(Calendar.MONTH) + 1,
                timestampCalendar.get(Calendar.DAY_OF_MONTH),
            )
        else -> stringResource(
            R.string.ui_projects_time_full_date,
            timestampCalendar.get(Calendar.YEAR),
            timestampCalendar.get(Calendar.MONTH) + 1,
            timestampCalendar.get(Calendar.DAY_OF_MONTH),
        )
    }
}

private fun isSameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

private fun isYesterday(a: Calendar, b: Calendar): Boolean {
    val yesterday = (b.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    return isSameDay(a, yesterday)
}

/** timeOfDay is stored as a plain string; labels stay in resources. */
data class SceneTimeOption(val value: String, @StringRes val labelRes: Int)

val SceneTimeOptions = listOf(
    SceneTimeOption("DAY", R.string.ui_projects_time_day),
    SceneTimeOption("NIGHT", R.string.ui_projects_time_night),
    SceneTimeOption("MORNING", R.string.ui_projects_time_morning),
    SceneTimeOption("DUSK", R.string.ui_projects_time_dusk),
)

@StringRes
fun sceneTimeLabelRes(value: String?): Int =
    SceneTimeOptions.firstOrNull { it.value == value }?.labelRes
        ?: R.string.ui_projects_time_day
