package com.shotbox.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.shotbox.app.data.local.entity.Scene
import kotlinx.coroutines.flow.Flow

@Dao
interface SceneDao {

    @Query("SELECT * FROM scenes WHERE projectId = :projectId ORDER BY orderIndex ASC, id ASC")
    fun observeScenes(projectId: Long): Flow<List<Scene>>

    @Query("SELECT * FROM scenes WHERE projectId = :projectId ORDER BY orderIndex ASC, id ASC")
    suspend fun getScenesForProject(projectId: Long): List<Scene>

    @Query("SELECT * FROM scenes WHERE id = :sceneId")
    suspend fun getScene(sceneId: Long): Scene?

    @Query("SELECT * FROM scenes WHERE id = :sceneId")
    fun observeScene(sceneId: Long): Flow<Scene?>

    @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM scenes WHERE projectId = :projectId")
    suspend fun maxOrderIndex(projectId: Long): Int

    @Insert
    suspend fun insert(scene: Scene): Long

    @Update
    suspend fun update(scene: Scene)

    @Query("DELETE FROM scenes WHERE id = :sceneId")
    suspend fun deleteById(sceneId: Long)
}
