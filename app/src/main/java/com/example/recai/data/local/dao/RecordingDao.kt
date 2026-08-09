package com.example.recai.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.OnConflictStrategy
import com.example.recai.data.local.entity.RecordingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
    @Insert
    fun insertRecording(recording: RecordingEntity): Long

    @Update
    fun updateRecording(recording: RecordingEntity)

    @Query("SELECT * FROM recordings ORDER BY createdAt DESC")
    fun getAllRecordings(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id LIMIT 1")
    fun getRecordingById(id: Long): RecordingEntity?

    @Query("UPDATE recordings SET status = :status WHERE id = :id")
    fun updateStatus(id: Long, status: String)
    
    @Query("UPDATE recordings SET durationMs = :durationMs WHERE id = :id")
    fun updateDuration(id: Long, durationMs: Long)

    @Query("UPDATE recordings SET transcription = :transcription, summary = :summary WHERE id = :id")
    fun updateTranscriptionAndSummary(id: Long, transcription: String, summary: String)

    /**
     * Zapis samej transkrypcji. Pozwala utrwalic (platny) wynik Whisper
     * niezaleznie od tego, czy pozniejsze podsumowanie GPT sie powiedzie.
     */
    @Query("UPDATE recordings SET transcription = :transcription WHERE id = :id")
    fun updateTranscription(id: Long, transcription: String)

    @Query("UPDATE recordings SET summary = :summary WHERE id = :id")
    fun updateSummary(id: Long, summary: String)
    
    @androidx.room.Delete
    fun deleteRecording(recording: RecordingEntity)

    @Query("UPDATE recordings SET title = :newTitle WHERE id = :id")
    fun updateTitle(id: Long, newTitle: String)

    @Query("UPDATE recordings SET tags = :tags WHERE id = :id")
    fun updateTags(id: Long, tags: String)

    /** Nagrania majace przypisany jakikolwiek tag - uzywane przy zmianie nazwy tagu. */
    @Query("SELECT * FROM recordings WHERE tags != ''")
    fun getRecordingsWithTags(): List<RecordingEntity>
}
