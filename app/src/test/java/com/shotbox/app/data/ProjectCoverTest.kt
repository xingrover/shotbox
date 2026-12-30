package com.shotbox.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.shotbox.app.data.image.ImageStore
import com.shotbox.app.data.local.ShotBoxDatabase
import com.shotbox.app.data.repository.StoryboardRepository
import com.shotbox.app.domain.model.AspectRatio
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v1.6: creating a project with a cover photo keeps it, and duplicates copy it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectCoverTest {

    private lateinit var context: Context
    private lateinit var database: ShotBoxDatabase
    private lateinit var repository: StoryboardRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, ShotBoxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = StoryboardRepository(database, ImageStore(context), context)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun createProjectStoresCoverImageAndDuplicateCopiesIt() = runTest {
        val uri = "content://com.shotbox.app.fileprovider/images/cover_new.jpg"
        val id = repository.createProject(
            name = "有封面的项目",
            aspectRatio = AspectRatio.R9_16,
            coverColor = 0xFF3F66C9.toInt(),
            coverImageUri = uri,
        )
        val created = database.projectDao().getProject(id)
        assertEquals(uri, created?.coverImageUri)
        assertEquals(AspectRatio.R9_16.name, created?.aspectRatio)

        val copyId = repository.duplicateProject(id) ?: throw AssertionError("duplicate failed")
        val copy = database.projectDao().getProject(copyId)
        assertEquals(uri, copy?.coverImageUri)
        assertEquals(0xFF3F66C9.toInt(), copy?.coverColor)
    }

    @Test
    fun createProjectWithoutCoverLeavesUriEmpty() = runTest {
        val id = repository.createProject("纯色封面", AspectRatio.R16_9, 0xFFE8A33A.toInt())
        val created = database.projectDao().getProject(id)
        assertEquals(null, created?.coverImageUri)
        assertEquals(0xFFE8A33A.toInt(), created?.coverColor)
    }
}