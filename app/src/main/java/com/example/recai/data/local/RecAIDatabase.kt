package com.example.recai.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.recai.data.local.dao.RecordingDao
import com.example.recai.data.local.dao.TagDao
import com.example.recai.data.local.entity.RecordingEntity
import com.example.recai.data.local.entity.TagEntity

/**
 * Lokalna baza aplikacji.
 *
 * Wersja zostala zresetowana do 1 podczas audytu z 2026-08-09. Wczesniej baza
 * byla w wersji 6, ale migracje istnialy dopiero od 3 w gore - upgrade
 * z wersji 1 lub 2 konczyl sie IllegalStateException i awaria przy starcie.
 * Poniewaz aplikacja nie byla jeszcze dystrybuowana (jedyne pliki w releases/
 * byly niesprawne), nie ma zadnych instalacji, ktorych dane trzeba by
 * zachowac. Zamiast dopisywac migracje do schematu, ktorego nikt nie uzywa,
 * historia zostala zwinieta do czystego stanu poczatkowego.
 *
 * Schemat jest eksportowany do app/schemas - kolejne zmiany MUSZA juz miec
 * normalna migracje.
 */
@Database(
    entities = [RecordingEntity::class, TagEntity::class],
    version = 1,
    exportSchema = true
)
abstract class RecAIDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun tagDao(): TagDao

    companion object {
        const val DATABASE_NAME = "recai_db"
    }
}
