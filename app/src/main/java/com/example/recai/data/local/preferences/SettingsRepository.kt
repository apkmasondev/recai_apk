package com.example.recai.data.local.preferences

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    /**
     * Inicjalizacja jest leniwa, bo utworzenie MasterKey siega do sprzetowego
     * Keystore i potrafi zajac kilkadziesiat ms. Wczesniej dzialo sie to
     * w konstruktorze @Singleton, czyli na watku glownym przy pierwszym
     * wstrzyknieciu zaleznosci.
     */
    private val sharedPreferences: SharedPreferences by lazy { createPreferences() }

    private fun createPreferences(): SharedPreferences = try {
        buildEncryptedPreferences()
    } catch (e: Exception) {
        // Typowy scenariusz: przywrocenie kopii zapasowej na nowe urzadzenie.
        // Zaszyfrowany plik przyjezdza z backupu, ale klucz z Keystore juz nie -
        // kazdy odczyt konczy sie wtedy AEADBadTagException / InvalidProtocolBufferException
        // i aplikacja wpada w petle crashy przy starcie.
        Log.e(TAG, "Nie udalo sie otworzyc zaszyfrowanych preferencji - odtwarzam od zera", e)
        deleteCorruptedPreferences()
        try {
            buildEncryptedPreferences()
        } catch (fatal: Exception) {
            // Ostatnia deska ratunku - aplikacja dziala, uzytkownik musi ponownie
            // wpisac klucz API. Lepsze niz crash przy kazdym uruchomieniu.
            Log.e(TAG, "Szyfrowane preferencje niedostepne, uzywam pamieci ulotnej", fatal)
            context.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    private fun buildEncryptedPreferences(): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun deleteCorruptedPreferences() {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
            File(context.applicationInfo.dataDir, "shared_prefs/$PREFS_NAME.xml").delete()
        }.onFailure { Log.w(TAG, "Nie udalo sie usunac uszkodzonych preferencji", it) }
    }

    fun saveOpenAiApiKey(apiKey: String) {
        sharedPreferences.edit().putString(KEY_OPENAI_API_KEY, apiKey).apply()
    }

    fun getOpenAiApiKey(): String? = sharedPreferences.getString(KEY_OPENAI_API_KEY, null)

    /** Usuwa wpis zamiast zapisywac pusty napis. */
    fun clearOpenAiApiKey() {
        sharedPreferences.edit().remove(KEY_OPENAI_API_KEY).apply()
    }

    fun saveLanguage(language: String) {
        sharedPreferences.edit().putString(KEY_LANGUAGE, language).apply()
    }

    fun getLanguage(): String = sharedPreferences.getString(KEY_LANGUAGE, DEFAULT_LANGUAGE) ?: DEFAULT_LANGUAGE

    fun saveAiModel(model: String) {
        sharedPreferences.edit().putString(KEY_AI_MODEL, model).apply()
    }

    fun getAiModel(): String = sharedPreferences.getString(KEY_AI_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL

    fun saveRequireBiometrics(require: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_REQUIRE_BIOMETRICS, require).apply()
    }

    fun getRequireBiometrics(): Boolean = sharedPreferences.getBoolean(KEY_REQUIRE_BIOMETRICS, false)

    companion object {
        private const val TAG = "SettingsRepository"
        private const val PREFS_NAME = "secret_shared_prefs"
        private const val FALLBACK_PREFS_NAME = "settings_fallback"
        const val DEFAULT_LANGUAGE = "pl"
        const val DEFAULT_MODEL = "gpt-3.5-turbo"

        private const val KEY_OPENAI_API_KEY = "openai_api_key"
        private const val KEY_LANGUAGE = "setting_language"
        private const val KEY_AI_MODEL = "setting_ai_model"
        private const val KEY_REQUIRE_BIOMETRICS = "setting_require_biometrics"
    }
}
