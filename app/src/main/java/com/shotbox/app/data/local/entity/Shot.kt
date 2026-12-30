package com.shotbox.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "shots",
    foreignKeys = [
        ForeignKey(
            entity = Scene::class,
            parentColumns = ["id"],
            childColumns = ["sceneId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sceneId")],
)
data class Shot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sceneId: Long,
    /** Position of the shot inside its scene ("按场次" view). */
    val orderIndex: Int,
    /**
     * Project-wide position in the edit / final-cut timeline ("剪辑顺序" view).
     * Independent from [orderIndex], so shots from different scenes can be
     * interleaved without moving them between scenes.
     */
    val editOrder: Int = 0,
    val shotNumber: String,
    val shotSize: String,
    val cameraMove: String,
    val durationSec: Int,
    val lens: String,
    val equipment: String,
    val description: String,
    val dialogue: String,
    val notes: String,
    val imageUri: String? = null,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
)
