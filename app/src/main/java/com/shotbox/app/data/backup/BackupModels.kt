package com.shotbox.app.data.backup

import androidx.annotation.StringRes
import com.shotbox.app.R
import java.io.IOException

/**
 * Lightweight preview of a backup archive, shown before the user confirms a
 * restore. Produced by [BackupManager.inspect] and never mutates the database.
 */
data class BackupSummary(
    val projectCount: Int,
    val sceneCount: Int,
    val shotCount: Int,
    val imageCount: Int,
    val exportedAt: Long,
)

/** Counts describing what a successful merge import actually inserted. */
sealed interface RestoreResult {

    data class Success(
        val projectCount: Int,
        val sceneCount: Int,
        val shotCount: Int,
        val imageCount: Int,
    ) : RestoreResult

    /**
     * The import was rolled back. [reason] maps to a user-facing string via
     * [userMessageRes]; [cause] is for logs only and must not be shown raw.
     */
    data class Failure(
        val reason: BackupError,
        val cause: Throwable? = null,
    ) : RestoreResult
}

/** Everything that can go wrong while reading, writing or importing a backup. */
enum class BackupError {
    NO_PROJECTS,
    UNREADABLE_SOURCE,
    INVALID_ZIP,
    MANIFEST_MISSING,
    MANIFEST_INVALID,
    UNSUPPORTED_VERSION,
    TOO_LARGE,
    TOO_MANY_ENTRIES,
    STORAGE,
    RESTORE_FAILED,
}

@StringRes
fun BackupError.userMessageRes(): Int = when (this) {
    BackupError.NO_PROJECTS -> R.string.backup_error_no_projects
    BackupError.UNREADABLE_SOURCE -> R.string.backup_error_unreadable
    BackupError.INVALID_ZIP -> R.string.backup_error_invalid_zip
    BackupError.MANIFEST_MISSING -> R.string.backup_error_manifest_missing
    BackupError.MANIFEST_INVALID -> R.string.backup_error_manifest_invalid
    BackupError.UNSUPPORTED_VERSION -> R.string.backup_error_unsupported_version
    BackupError.TOO_LARGE -> R.string.backup_error_too_large
    BackupError.TOO_MANY_ENTRIES -> R.string.backup_error_too_many_entries
    BackupError.STORAGE -> R.string.backup_error_storage
    BackupError.RESTORE_FAILED -> R.string.backup_error_restore_failed
}

/**
 * Typed backup failure. Messages are developer-facing English; the UI always
 * renders [reason] through [userMessageRes] so no untranslated text leaks.
 */
class BackupException(
    val reason: BackupError,
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)
