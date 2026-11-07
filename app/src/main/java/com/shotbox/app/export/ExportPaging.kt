package com.shotbox.app.export

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure pagination and file naming rules for the storyboard sheet.
 *
 * Kept independent from Android so the layout maths and the file name
 * sanitation can be verified with a plain JVM unit test.
 *
 * A page is a grid of [COLUMNS] x [ROWS_PER_PAGE] slots. A scene header spans
 * one full row and never ends up alone at the bottom of a page.
 */
object ExportPaging {

    const val COLUMNS = 2
    const val ROWS_PER_PAGE = 3

    private const val MAX_NAME_LENGTH = 48
    const val FALLBACK_PROJECT_NAME = "未命名项目"

    /** One visual row on a PDF page. */
    sealed interface Row {
        data class SceneHeader(val sceneIndex: Int) : Row

        /**
         * A row of up to [COLUMNS] cards. [firstShotIndex] is the index of the
         * first shot inside the scene's shot list.
         */
        data class ShotRow(val sceneIndex: Int, val firstShotIndex: Int) : Row
    }

    /**
     * Flows scenes into pages of at most [rowsPerPage] rows. Scenes without
     * shots are skipped. A scene header is never placed as the last row of a
     * page because it always drags at least one card row with it.
     */
    fun paginate(
        sceneShotCounts: List<Int>,
        rowsPerPage: Int = ROWS_PER_PAGE,
    ): List<List<Row>> {
        require(rowsPerPage >= 2) { "A page needs room for a scene header and a card row" }

        val pages = mutableListOf<List<Row>>()
        var current = mutableListOf<Row>()

        fun flush() {
            if (current.isNotEmpty()) {
                pages += current.toList()
                current = mutableListOf()
            }
        }

        fun ensureRoom() {
            if (current.size >= rowsPerPage) flush()
        }

        sceneShotCounts.forEachIndexed { sceneIndex, shotCount ->
            if (shotCount <= 0) return@forEachIndexed

            // Header + at least one card row must fit together.
            if (rowsPerPage - current.size < 2) flush()
            current += Row.SceneHeader(sceneIndex)

            var firstShot = 0
            while (firstShot < shotCount) {
                ensureRoom()
                current += Row.ShotRow(sceneIndex, firstShot)
                firstShot += COLUMNS
            }
        }
        flush()
        return pages
    }

    fun pageCount(sceneShotCounts: List<Int>): Int = paginate(sceneShotCounts).size

    /** Replaces characters that are illegal in file names and collapses noise. */
    fun sanitizeFileNamePart(
        raw: String,
        fallback: String = FALLBACK_PROJECT_NAME,
    ): String {
        val replaced = raw
            .replace(WHITESPACE_RUN, " ")
            .replace(ILLEGAL_FILE_CHARS, "_")
        val trimmed = replaced
            .trim()
            .trim('.', '_', ' ')
            .replace(UNDERSCORE_RUN, "_")
        val limited = trimmed
            .take(MAX_NAME_LENGTH)
            .trim('.', '_', ' ')
        return limited.ifBlank { fallback }
    }

    /** e.g. `30 秒城市短片_分镜表_20261103_221530.pdf` */
    fun buildFileName(
        projectName: String,
        suffix: String,
        timestampMillis: Long,
        extension: String,
    ): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
            .format(Date(timestampMillis))
        val safeProject = sanitizeFileNamePart(projectName)
        val safeSuffix = sanitizeFileNamePart(suffix, "分镜表")
        val safeExtension = extension.trimStart('.').ifBlank { "dat" }
        return "${safeProject}_${safeSuffix}_$stamp.$safeExtension"
    }

    private val ILLEGAL_FILE_CHARS = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F\\u007F]")
    private val WHITESPACE_RUN = Regex("\\s+")
    private val UNDERSCORE_RUN = Regex("_+")
}
