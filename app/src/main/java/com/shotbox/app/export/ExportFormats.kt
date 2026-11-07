package com.shotbox.app.export

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Shared number / date formatting for PDF, long image, text and the UI. */
object ExportFormats {

    /** `00:30.0`; hours are only added past 60 minutes. */
    fun clock(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d.0", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d.0", minutes, seconds)
        }
    }

    /** Per shot duration, e.g. `4.0s`. */
    fun shotSeconds(seconds: Int): String =
        String.format(Locale.US, "%.1fs", seconds.coerceAtLeast(0).toFloat())

    /** `2026.11.03` for paper headers. */
    fun dateStamp(timestampMillis: Long): String =
        SimpleDateFormat("yyyy.MM.dd", Locale.CHINA).format(Date(timestampMillis))

    /** `2026-11-03 22:15` for the text export. */
    fun dateTimeStamp(timestampMillis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(timestampMillis))

    /** Human readable file size: `820B`, `36KB`, `2.4MB`. */
    fun fileSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0)
        return when {
            safe >= 1024L * 1024L ->
                String.format(Locale.US, "%.1fMB", safe.toDouble() / (1024.0 * 1024.0))

            safe >= 1024L ->
                String.format(Locale.US, "%.0fKB", safe.toDouble() / 1024.0)

            else -> "${safe}B"
        }
    }

    /** `1.8s` / `640ms`. */
    fun elapsedLabel(elapsedMillis: Long): String {
        val safe = elapsedMillis.coerceAtLeast(0)
        return if (safe < 1000) {
            "${safe}ms"
        } else {
            String.format(Locale.US, "%.1fs", safe / 1000.0)
        }
    }

    /** Collapses line breaks so a field always stays on one block in exports. */
    fun singleLine(raw: String): String = raw
        .replace("\r\n", " ")
        .replace('\n', ' ')
        .replace('\r', ' ')
        .replace('\t', ' ')
        .replace(Regex("\\s{2,}"), " ")
        .trim()
}
