package com.example.recai.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.OnConflictStrategy
import com.example.recai.data.local.entity.RecordingEntity
import kotlinx.coroutines.flow.Flow

/**
 * Wszystkie metody poza [getAllRecordings] sa suspend.
 *
 * Wczesniej byly zwyklymi funkcjami blokujacymi - Room rzuca wtedy
 * IllegalStateException przy wywolaniu z watku glownego, a poprawnosc zalezala
 * od tego, czy kazde miejsce wywolania pamietalo o withContext(Dispatchers.IO).
 * Wersje suspend Room sam wykonuje na wlasnym executorze zapytan.
 */
@Dao
interface RecordingDao {
    @Insert
    suspend fun insertRecording(recording: RecordingEntity): Long

    @Update
    suspend fun updateRecording(recording: RecordingEntity)

    @Query("SELECT * FROM recordings ORDER BY createdAt DESC")
    fun getAllRecordings(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id LIMIT 1")
    suspend fun getRecordingById(id: Long): RecordingEntity?

    @Query("UPDATE recordings SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)
    
    @Query("UPDATE recordings SET durationMs = :durationMs WHERE id = :id")
    suspend fun updateDuration(id: Long, durationMs: Long)

    @Query("UPDATE recordings SET transcription = :transcription, summary = :summary WHERE id = :id")
    suspend fun updateTranscriptionAndSummary(id: Long, transcription: String, summary: String)

    /**
     * Zapis samej transkrypcji. Pozwala utrwalic (platny) wynik Whisper
     * niezaleznie od tego, czy pozniejsze podsumowanie GPT sie powiedzie.
     */
    @Query("UPDATE recordings SET transcription = :transcription WHERE id = :id")
    suspend fun updateTranscription(id: Long, transcription: String)

    @Query("UPDATE recordings SET summary = :summary WHERE id = :id")
    suspend fun updateSummary(id: Long, summary: String)
    
    @androidx.room.Delete
    suspend fun deleteRecording(recording: RecordingEntity)

    @Query("UPDATE recordings SET title = :newTitle WHERE id = :id")
    suspend fun updateTitle(id: Long, newTitle: String)

    @Query("UPDATE recordings SET tags = :tags WHERE id = :id")
    suspend fun updateTags(id: Long, tags: String)

    /** Nagrania majace przypisany jakikolwiek tag - uzywane przy zmianie nazwy tagu. */
    @Query("SELECT * FROM recordings WHERE tags != ''")
    suspend fun getRecordingsWithTags(): List<RecordingEntity>
}
