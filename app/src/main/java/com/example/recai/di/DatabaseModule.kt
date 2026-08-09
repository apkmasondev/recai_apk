package com.example.recai.di

import android.app.Application
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.recai.data.local.RecAIDatabase
import com.example.recai.data.local.dao.RecordingDao
import com.example.recai.data.local.dao.TagDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    /**
     * Domyslna paleta tagow zakladana przy tworzeniu bazy.
     *
     * Wczesniej te wpisy byly wstawiane w migracji 5->6, czyli uzytkownik
     * dostawal je wylacznie przy aktualizacji z konkretnej starszej wersji.
     * Przy czystej instalacji tabela tags byla pusta, mimo ze interfejs
     * zakladal istnienie predefiniowanych kategorii.
     */
    private val DEFAULT_TAGS = listOf(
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

    @Provides
    @Singleton
    fun provideRecAIDatabase(app: Application): RecAIDatabase {
        return Room.databaseBuilder(
            app,
            RecAIDatabase::class.java,
            RecAIDatabase.DATABASE_NAME
        )
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    DEFAULT_TAGS.forEach { (name, color) ->
                        db.execSQL(
                            "INSERT INTO `tags` (`name`, `colorHex`) VALUES (?, ?)",
                            arrayOf(name, color)
                        )
                    }
                }
            })
            // Zabezpieczenie dla urzadzen deweloperskich, na ktorych zostala
            // baza w starym schemacie (wersja 6). Aplikacja nie byla wydana,
            // wiec nie ma danych uzytkownikow do ocalenia. Kazda przyszla
            // zmiana schematu wymaga juz prawdziwej migracji.
            //
            // dropAllTables = true: przy niezgodnosci schematu kasujemy takze
            // tabele spoza obecnej definicji, zeby nie zostawiac sierot
            // po starych wersjach.
            .fallbackToDestructiveMigration(dropAllTables = true)
            .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
            .build()
    }

    @Provides
    @Singleton
    fun provideRecordingDao(db: RecAIDatabase): RecordingDao = db.recordingDao()

    @Provides
    @Singleton
    fun provideTagDao(db: RecAIDatabase): TagDao = db.tagDao()
}
