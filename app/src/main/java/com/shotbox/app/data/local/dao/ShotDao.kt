package com.shotbox.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.shotbox.app.data.local.entity.Shot
import kotlinx.coroutines.flow.Flow

@Dao
interface ShotDao {

    @Query("SELECT * FROM shots WHERE sceneId = :sceneId ORDER BY orderIndex ASC, id ASC")
    fun observeShotsForScene(sceneId: Long): Flow<List<Shot>>

    @Query("SELECT * FROM shots WHERE sceneId = :sceneId ORDER BY orderIndex ASC, id ASC")
    suspend fun getShotsForScene(sceneId: Long): List<Shot>

    @Query(
        """
        SELECT shots.* FROM shots
        INNER JOIN scenes ON shots.sceneId = scenes.id
        WHERE scenes.projectId = :projectId
        ORDER BY scenes.orderIndex ASC, shots.orderIndex ASC, shots.id ASC
        """,
    )
    fun observeShotsForProject(projectId: Long): Flow<List<Shot>>

    /**
     * Project-level shots in edit / final-cut order ("剪辑顺序"). Ties are
     * broken by id so equal editOrder values (e.g. freshly migrated rows) keep
     * their creation order.
     */
    @Query(
        """
        SELECT shots.* FROM shots
        INNER JOIN scenes ON shots.sceneId = scenes.id
        WHERE scenes.projectId = :projectId
        ORDER BY shots.editOrder ASC, shots.id ASC
        """,
    )
    fun observeShotsForProjectByEditOrder(projectId: Long): Flow<List<Shot>>

    @Query(
        """
        SELECT shots.* FROM shots
        INNER JOIN scenes ON shots.sceneId = scenes.id
        WHERE scenes.projectId = :projectId
        ORDER BY shots.editOrder ASC, shots.id ASC
        """,
    )
    suspend fun getShotsForProjectByEditOrder(projectId: Long): List<Shot>

    @Query(
        """
        SELECT COALESCE(MAX(shots.editOrder), -1) FROM shots
        INNER JOIN scenes ON shots.sceneId = scenes.id
        WHERE scenes.projectId = :projectId
        """,
    )
    suspend fun maxEditOrder(projectId: Long): Int

    @Query("UPDATE shots SET editOrder = :editOrder, updatedAt = :updatedAt WHERE id = :shotId")
    suspend fun updateEditOrder(shotId: Long, editOrder: Int, updatedAt: Long)

    @Query("SELECT * FROM shots WHERE id = :shotId")
    fun observeShot(shotId: Long): Flow<Shot?>

    @Query("SELECT * FROM shots WHERE id = :shotId")
    suspend fun getShot(shotId: Long): Shot?

    @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM shots WHERE sceneId = :sceneId")
    suspend fun maxOrderIndex(sceneId: Long): Int

    @Insert
    suspend fun insert(shot: Shot): Long

    @Update
    suspend fun update(shot: Shot)

    @Query("UPDATE shots SET status = :status, updatedAt = :updatedAt WHERE id = :shotId")
    suspend fun updateStatus(shotId: Long, status: String, updatedAt: Long)

    @Query("DELETE FROM shots WHERE id = :shotId")
    suspend fun deleteById(shotId: Long)
}
