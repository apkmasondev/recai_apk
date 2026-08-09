package com.example.recai.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Dozwolone wartosci kolumny [RecordingEntity.status].
 * Wczesniej te napisy byly rozsiane po serwisie jako literaly.
 */
object RecordingStatus {
    const val RECORDING = "RECORDING"
    const val DONE = "DONE"
    const val ERROR = "ERROR"
}

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val createdAt: Long,
    val status: String, // patrz RecordingStatus
    val transcription: String? = null,
    val summary: String? = null,
    val tags: String = ""
)
