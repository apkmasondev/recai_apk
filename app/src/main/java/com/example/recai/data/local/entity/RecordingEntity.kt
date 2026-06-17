package com.example.recai.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val createdAt: Long,
    val status: String, // np. "RECORDING", "PROCESSING", "DONE", "ERROR"
    val transcription: String? = null,
    val summary: String? = null,
    val tags: String = ""
)
