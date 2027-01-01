package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shorts_projects")
data class ShortsEntity(
    @PrimaryKey val id: String,
    val title: String,
    val topic: String,
    val nicheName: String,
    val captionStyleName: String,
    val captionModeName: String,
    val speechRate: Float,
    val speechPitch: Float,
    val captionYFraction: Float,
    val scenesJson: String,
    val isTemplateGenerated: Boolean,
    val lastExportPath: String?,
    val updatedAt: Long
)
