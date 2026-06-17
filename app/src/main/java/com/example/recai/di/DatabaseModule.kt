package com.example.recai.di

import android.app.Application
import androidx.room.Room
import com.example.recai.data.local.RecAIDatabase
import com.example.recai.data.local.dao.RecordingDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE recordings ADD COLUMN transcription TEXT")
            db.execSQL("ALTER TABLE recordings ADD COLUMN summary TEXT")
        }
    }

    val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE recordings ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
        }
    }

    val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `tags` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `colorHex` TEXT NOT NULL)")
            
            val defaultTags = listOf(
                "Praca" to "#FFE57373",
                "Dom" to "#FF81C784",
                "Zakupy" to "#FF64B5F6",
                "Zdrowie" to "#FFFFB74D",
                "Spotkanie" to "#FFBA68C8",
                "Wykład" to "#FF4DB6AC",
                "Notatka" to "#FFFFD54F",
                "Zadanie" to "#FFF06292",
                "Inspiracja" to "#FFAED581",
                "Rozmowa" to "#FF4DD0E1",
                "Inne" to "#FF90A4AE"
            )
            
            defaultTags.forEach { (name, color) ->
                db.execSQL("INSERT INTO `tags` (`name`, `colorHex`) VALUES ('$name', '$color')")
            }
        }
    }

    @Provides
    @Singleton
    fun provideRecAIDatabase(app: Application): RecAIDatabase {
        return Room.databaseBuilder(
            app,
            RecAIDatabase::class.java,
            RecAIDatabase.DATABASE_NAME
        ).addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
         .fallbackToDestructiveMigration()
         .build()
    }

    @Provides
    @Singleton
    fun provideRecordingDao(db: RecAIDatabase): RecordingDao {
        return db.recordingDao()
    }

    @Provides
    @Singleton
    fun provideTagDao(db: RecAIDatabase): com.example.recai.data.local.dao.TagDao {
        return db.tagDao()
    }
}
