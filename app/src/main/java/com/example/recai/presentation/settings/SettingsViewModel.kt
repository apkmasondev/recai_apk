package com.example.recai.presentation.settings

import androidx.lifecycle.ViewModel
import com.example.recai.data.local.preferences.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _apiKey = MutableStateFlow(settingsRepository.getOpenAiApiKey() ?: "")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    private val _language = MutableStateFlow(settingsRepository.getLanguage())
    val language: StateFlow<String> = _language.asStateFlow()

    private val _aiModel = MutableStateFlow(settingsRepository.getAiModel())
    val aiModel: StateFlow<String> = _aiModel.asStateFlow()

    private val _requireBiometrics = MutableStateFlow(settingsRepository.getRequireBiometrics())
    val requireBiometrics: StateFlow<Boolean> = _requireBiometrics.asStateFlow()

    private val _isSaved = MutableStateFlow(false)
    val isSaved: StateFlow<Boolean> = _isSaved.asStateFlow()

    fun updateApiKey(newKey: String) {
        _apiKey.value = newKey
        _isSaved.value = false
    }

    fun saveApiKey() {
        val key = _apiKey.value.trim()
        if (key.startsWith("sk-") && key.isNotEmpty()) {
            settingsRepository.saveOpenAiApiKey(key)
            _isSaved.value = true
        } else {
            _isSaved.value = false
        }
    }

    fun removeApiKey() {
        _apiKey.value = ""
        settingsRepository.saveOpenAiApiKey("")
        _isSaved.value = false
    }

    fun updateLanguage(newLang: String) {
        _language.value = newLang
        settingsRepository.saveLanguage(newLang)
    }

    fun updateAiModel(newModel: String) {
        _aiModel.value = newModel
        settingsRepository.saveAiModel(newModel)
    }

    fun updateRequireBiometrics(require: Boolean) {
        _requireBiometrics.value = require
        settingsRepository.saveRequireBiometrics(require)
    }
}
