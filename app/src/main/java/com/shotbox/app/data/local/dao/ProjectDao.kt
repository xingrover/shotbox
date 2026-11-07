package com.shotbox.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.ProjectSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

    @Query(
        """
        SELECT p.*,
            (SELECT COUNT(*) FROM scenes s WHERE s.projectId = p.id) AS sceneCount,
            (SELECT COUNT(*) FROM shots sh
                INNER JOIN scenes s2 ON sh.sceneId = s2.id
                WHERE s2.projectId = p.id) AS shotCount,
            (SELECT COALESCE(SUM(sh.durationSec), 0) FROM shots sh
                INNER JOIN scenes s3 ON sh.sceneId = s3.id
                WHERE s3.projectId = p.id) AS totalDuration,
            (SELECT COUNT(*) FROM shots sh
                INNER JOIN scenes s4 ON sh.sceneId = s4.id
                WHERE s4.projectId = p.id AND sh.status = 'DONE') AS doneCount
        FROM projects p
        ORDER BY p.updatedAt DESC, p.id DESC
        """,
    )
    fun observeProjectSummaries(): Flow<List<ProjectSummary>>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    fun observeProject(projectId: Long): Flow<Project?>

    @Transaction
    @Query("SELECT * FROM projects WHERE id = :projectId")
    fun observeProjectDetail(projectId: Long): Flow<ProjectDetail?>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    suspend fun getProject(projectId: Long): Project?

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getAllProjects(): List<Project>

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun countProjects(): Int

    @Insert
    suspend fun insert(project: Project): Long

    @Update
    suspend fun update(project: Project)

    @Query("UPDATE projects SET updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun touch(projectId: Long, updatedAt: Long)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteById(projectId: Long)
}
