package com.example.recai.data.local.preferences

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ustawienia aplikacji.
 *
 * Klucz API jest jedyna wartoscia wrazliwa i tylko on jest szyfrowany
 * ([CryptoManager], AES-256-GCM na kluczu z AndroidKeyStore). Jezyk, model AI
 * i flaga biometrii to zwykle preferencje - szyfrowanie ich nic nie wnosilo,
 * a wymuszalo trzymanie calego pliku w EncryptedSharedPreferences.
 *
 * Poprzednia implementacja opierala sie na androidx.security:security-crypto
 * w wersji 1.1.0-alpha06 - bibliotece wycofywanej przez Google, ktora przy
 * uszkodzeniu pliku rzucala wyjatkiem przy kazdym odczycie. Teraz uszkodzony
 * szyfrogram po prostu zwraca null i jest kasowany.
 */
@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val cryptoManager: CryptoManager
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveOpenAiApiKey(apiKey: String) {
        val encrypted = cryptoManager.encrypt(apiKey)
        if (encrypted == null) {
            // Nie zapisujemy klucza otwartym tekstem, gdy Keystore zawiedzie.
            clearOpenAiApiKey()
            return
        }
        prefs.edit().putString(KEY_OPENAI_API_KEY, encrypted).apply()
    }

    fun getOpenAiApiKey(): String? {
        val stored = prefs.getString(KEY_OPENAI_API_KEY, null) ?: return null
        val decrypted = cryptoManager.decrypt(stored)
        if (decrypted == null) {
            // Szyfrogram jest nieodzyskiwalny (uszkodzony plik, uniewazniony
            // klucz Keystore). Kasujemy wpis, zeby uzytkownik dostal czyste
            // pole zamiast bledu przy kazdej probie transkrypcji.
            clearOpenAiApiKey()
            return null
        }
        return decrypted.ifBlank { null }
    }

    fun clearOpenAiApiKey() {
        prefs.edit().remove(KEY_OPENAI_API_KEY).apply()
    }

    fun saveLanguage(language: String) {
        prefs.edit().putString(KEY_LANGUAGE, language).apply()
    }

    fun getLanguage(): String = prefs.getString(KEY_LANGUAGE, DEFAULT_LANGUAGE) ?: DEFAULT_LANGUAGE

    fun saveAiModel(model: String) {
        prefs.edit().putString(KEY_AI_MODEL, model).apply()
    }

    fun getAiModel(): String = prefs.getString(KEY_AI_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL

    fun saveRequireBiometrics(require: Boolean) {
        prefs.edit().putBoolean(KEY_REQUIRE_BIOMETRICS, require).apply()
    }

    fun getRequireBiometrics(): Boolean = prefs.getBoolean(KEY_REQUIRE_BIOMETRICS, false)

    companion object {
        private const val PREFS_NAME = "recai_settings"
        const val DEFAULT_LANGUAGE = "pl"
        const val DEFAULT_MODEL = "gpt-3.5-turbo"

        private const val KEY_OPENAI_API_KEY = "openai_api_key"
        private const val KEY_LANGUAGE = "setting_language"
        private const val KEY_AI_MODEL = "setting_ai_model"
        private const val KEY_REQUIRE_BIOMETRICS = "setting_require_biometrics"
    }
}
