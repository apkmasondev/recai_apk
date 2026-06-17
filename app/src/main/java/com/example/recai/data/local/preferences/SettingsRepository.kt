package com.example.recai.data.local.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val sharedPreferences: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "secret_shared_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun saveOpenAiApiKey(apiKey: String) {
        sharedPreferences.edit().putString(KEY_OPENAI_API_KEY, apiKey).apply()
    }

    fun getOpenAiApiKey(): String? {
        return sharedPreferences.getString(KEY_OPENAI_API_KEY, null)
    }

    fun saveLanguage(language: String) {
        sharedPreferences.edit().putString(KEY_LANGUAGE, language).apply()
    }

    fun getLanguage(): String {
        return sharedPreferences.getString(KEY_LANGUAGE, "pl") ?: "pl"
    }

    fun saveAiModel(model: String) {
        sharedPreferences.edit().putString(KEY_AI_MODEL, model).apply()
    }

    fun getAiModel(): String {
        return sharedPreferences.getString(KEY_AI_MODEL, "gpt-3.5-turbo") ?: "gpt-3.5-turbo"
    }

    fun saveRequireBiometrics(require: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_REQUIRE_BIOMETRICS, require).apply()
    }

    fun getRequireBiometrics(): Boolean {
        return sharedPreferences.getBoolean(KEY_REQUIRE_BIOMETRICS, false)
    }

    companion object {
        private const val KEY_OPENAI_API_KEY = "openai_api_key"
        private const val KEY_LANGUAGE = "setting_language"
        private const val KEY_AI_MODEL = "setting_ai_model"
        private const val KEY_REQUIRE_BIOMETRICS = "setting_require_biometrics"
    }
}
