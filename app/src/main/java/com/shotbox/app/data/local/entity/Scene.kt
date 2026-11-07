package com.shotbox.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "scenes",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId")],
)
data class Scene(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val orderIndex: Int,
    val number: String,
    val title: String,
    val location: String,
    val timeOfDay: String,
    val notes: String,
)
