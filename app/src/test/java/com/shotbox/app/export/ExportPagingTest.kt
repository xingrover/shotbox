package com.shotbox.app.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM tests for the parts of the export that are easy to get wrong:
 * page packing and file name sanitation.
 */
class ExportPagingTest {

    @Test
    fun sampleProjectPaginatesIntoFourBalancedPages() {
        val pages = ExportPaging.paginate(listOf(4, 5, 3))

        assertEquals(4, pages.size)
        assertEquals(listOf(3, 3, 3, 1), pages.map { it.size })
        pages.forEach { page ->
            assertTrue(page.size <= ExportPaging.ROWS_PER_PAGE)
            assertTrue(page.last() is ExportPaging.Row.ShotRow)
        }
    }

    @Test
    fun sceneHeaderAlwaysSharesThePageWithItsFirstCards() {
        val pages = ExportPaging.paginate(listOf(4, 5, 3))

        pages.forEach { page ->
            page.forEachIndexed { index, row ->
                if (row is ExportPaging.Row.SceneHeader) {
                    val next = page.getOrNull(index + 1)
                    assertTrue("a scene header must be followed by a card row", next is ExportPaging.Row.ShotRow)
                    next as ExportPaging.Row.ShotRow
                    assertEquals(row.sceneIndex, next.sceneIndex)
                }
            }
        }
    }

    @Test
    fun everyShotAppearsExactlyOnce() {
        val counts = listOf(4, 5, 3)
        val covered = List(counts.size) { mutableSetOf<Int>() }

        ExportPaging.paginate(counts)
            .flatten()
            .filterIsInstance<ExportPaging.Row.ShotRow>()
            .forEach { row ->
                for (offset in 0 until ExportPaging.COLUMNS) {
                    val shotIndex = row.firstShotIndex + offset
                    if (shotIndex < counts[row.sceneIndex]) {
                        assertTrue(
                            "shot ${row.sceneIndex}/$shotIndex was emitted twice",
                            covered[row.sceneIndex].add(shotIndex),
                        )
                    }
                }
            }

        counts.indices.forEach { sceneIndex ->
            assertEquals((0 until counts[sceneIndex]).toSet(), covered[sceneIndex])
        }
    }

    @Test
    fun emptyScenesAreSkipped() {
        val pages = ExportPaging.paginate(listOf(0, 2, 0))

        assertEquals(1, pages.size)
        assertEquals(
            listOf(
                ExportPaging.Row.SceneHeader(1),
                ExportPaging.Row.ShotRow(1, 0),
            ),
            pages.single(),
        )
    }

    @Test
    fun customRowsPerPageKeepsAllShots() {
        val pages = ExportPaging.paginate(listOf(10), rowsPerPage = 2)

        assertEquals(3, pages.size)
        pages.forEach { assertTrue(it.size <= 2) }
        assertEquals(
            ExportPaging.Row.SceneHeader(0),
            pages.first().first(),
        )
    }

    @Test
    fun rowsPerPageMustLeaveRoomForHeaderAndCard() {
        assertThrows(IllegalArgumentException::class.java) {
            ExportPaging.paginate(listOf(1), rowsPerPage = 1)
        }
    }

    @Test
    fun fileNameSanitationStripsIllegalCharacters() {
        assertEquals("A_B_C", ExportPaging.sanitizeFileNamePart("A/B:C*?\"<>|"))
        assertEquals("hello world", ExportPaging.sanitizeFileNamePart("  hello \n world  "))
        assertEquals(ExportPaging.FALLBACK_PROJECT_NAME, ExportPaging.sanitizeFileNamePart("   "))
        assertEquals(ExportPaging.FALLBACK_PROJECT_NAME, ExportPaging.sanitizeFileNamePart(".._"))
        assertEquals("30 秒城市短片", ExportPaging.sanitizeFileNamePart("30 秒城市短片"))
    }

    @Test
    fun fileNameIsBoundedAndKeepsTheSuffix() {
        val longName = "长".repeat(120)
        assertTrue(ExportPaging.sanitizeFileNamePart(longName).length <= 48)

        val fileName = ExportPaging.buildFileName(
            projectName = "30 秒城市短片",
            suffix = "分镜表",
            timestampMillis = 1_793_668_200_000L,
            extension = ".pdf",
        )
        assertTrue(fileName.endsWith(".pdf"))
        assertTrue(fileName.contains("30 秒城市短片_分镜表_"))
        assertFalse(fileName.contains('/'))
        assertFalse(fileName.contains(':'))
    }

    @Test
    fun clockAndShotDurationsUseTheDocumentFormat() {
        assertEquals("00:30.0", ExportFormats.clock(30))
        assertEquals("01:05.0", ExportFormats.clock(65))
        assertEquals("1:00:00.0", ExportFormats.clock(3600))
        assertEquals("0.0s", ExportFormats.shotSeconds(0))
        assertEquals("4.0s", ExportFormats.shotSeconds(4))
    }
}
