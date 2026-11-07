package com.shotbox.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val aspectRatio: String,
    val coverColor: Int,
    /**
     * Optional custom cover picture as a FileProvider `content://` URI string.
     * Null means the project falls back to the generated colour/pattern cover.
     * Never store an absolute file path here.
     */
    val coverImageUri: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isSample: Boolean = false,
)
