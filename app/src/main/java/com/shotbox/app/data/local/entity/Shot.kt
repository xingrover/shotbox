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
    val orderIndex: Int,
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
