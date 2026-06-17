package com.example.recai.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.recai.data.local.dao.RecordingDao
import com.example.recai.data.local.dao.TagDao
import com.example.recai.data.local.entity.RecordingEntity
import com.example.recai.data.local.entity.TagEntity
@Database(
    entities = [RecordingEntity::class, TagEntity::class],
    version = 6,
    exportSchema = false
)
abstract class RecAIDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun tagDao(): TagDao
    
    companion object {
        const val DATABASE_NAME = "recai_db"
    }
}
