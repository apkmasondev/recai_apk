package com.example.recai.presentation.settings

import android.app.Application
import androidx.biometric.BiometricManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.recai.data.local.preferences.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Wynik ostatniej proby zapisu klucza API. */
enum class SaveState { IDLE, SAVED, INVALID, REMOVED }

@HiltViewModel
class SettingsViewModel @Inject constructor(
    application: Application,
    private val settingsRepository: SettingsRepository
) : AndroidViewModel(application) {

    private val _apiKey = MutableStateFlow("")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    private val _language = MutableStateFlow(SettingsRepository.DEFAULT_LANGUAGE)
    val language: StateFlow<String> = _language.asStateFlow()

    private val _aiModel = MutableStateFlow(SettingsRepository.DEFAULT_MODEL)
    val aiModel: StateFlow<String> = _aiModel.asStateFlow()

    private val _requireBiometrics = MutableStateFlow(false)
    val requireBiometrics: StateFlow<Boolean> = _requireBiometrics.asStateFlow()

    private val _saveState = MutableStateFlow(SaveState.IDLE)
    val saveState: StateFlow<SaveState> = _saveState.asStateFlow()

    private val _biometricsAvailable = MutableStateFlow(false)
    val biometricsAvailable: StateFlow<Boolean> = _biometricsAvailable.asStateFlow()

    init {
        // Wczesniej te odczyty byly inicjalizatorami pol, wiec deszyfrowanie
        // przez Keystore odbywalo sie na watku glownym przy tworzeniu ViewModelu.
        viewModelScope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                Snapshot(
                    apiKey = settingsRepository.getOpenAiApiKey().orEmpty(),
                    language = settingsRepository.getLanguage(),
                    model = settingsRepository.getAiModel(),
                    biometrics = settingsRepository.getRequireBiometrics()
                )
            }
            _apiKey.value = snapshot.apiKey
            _language.value = snapshot.language
            _aiModel.value = snapshot.model
            _requireBiometrics.value = snapshot.biometrics

            _biometricsAvailable.value = withContext(Dispatchers.IO) {
                BiometricManager.from(getApplication()).canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                ) == BiometricManager.BIOMETRIC_SUCCESS
            }
        }
    }

    fun updateApiKey(newKey: String) {
        _apiKey.value = newKey
        _saveState.value = SaveState.IDLE
    }

    fun saveApiKey() {
        val key = _apiKey.value.trim()
        if (!key.startsWith(API_KEY_PREFIX)) {
            _saveState.value = SaveState.INVALID
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { settingsRepository.saveOpenAiApiKey(key) }
            _saveState.value = SaveState.SAVED
        }
    }

    fun removeApiKey() {
        _apiKey.value = ""
        viewModelScope.launch {
            withContext(Dispatchers.IO) { settingsRepository.clearOpenAiApiKey() }
            _saveState.value = SaveState.REMOVED
        }
    }

    fun updateLanguage(newLang: String) {
        _language.value = newLang
        viewModelScope.launch {
            withContext(Dispatchers.IO) { settingsRepository.saveLanguage(newLang) }
        }
    }

    fun updateAiModel(newModel: String) {
        _aiModel.value = newModel
        viewModelScope.launch {
            withContext(Dispatchers.IO) { settingsRepository.saveAiModel(newModel) }
        }
    }

    fun updateRequireBiometrics(require: Boolean) {
        _requireBiometrics.value = require
        viewModelScope.launch {
            withContext(Dispatchers.IO) { settingsRepository.saveRequireBiometrics(require) }
        }
    }

    private data class Snapshot(
        val apiKey: String,
        val language: String,
        val model: String,
        val biometrics: Boolean
    )

    private companion object {
        const val API_KEY_PREFIX = "sk-"
    }
}
