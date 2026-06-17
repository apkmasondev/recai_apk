package com.example.recai.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.recai.data.local.dao.RecordingDao
import com.example.recai.data.local.entity.RecordingEntity
import com.example.recai.data.remote.OpenAiRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

import com.example.recai.data.local.dao.TagDao
import com.example.recai.data.local.entity.TagEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val recordingDao: RecordingDao,
    private val openAiRepository: OpenAiRepository,
    private val tagDao: TagDao
) : ViewModel() {

    val availableTags: StateFlow<List<TagEntity>> = tagDao.getAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _recording = MutableStateFlow<RecordingEntity?>(null)
    val recording: StateFlow<RecordingEntity?> = _recording.asStateFlow()

    private val _transcriptionStatus = MutableStateFlow<String?>(null)
    val transcriptionStatus: StateFlow<String?> = _transcriptionStatus.asStateFlow()

    private val _isTranscribing = MutableStateFlow(false)
    val isTranscribing: StateFlow<Boolean> = _isTranscribing.asStateFlow()

    private val _transcriptionResult = MutableStateFlow<String?>(null)
    val transcriptionResult: StateFlow<String?> = _transcriptionResult.asStateFlow()

    private val _summaryResult = MutableStateFlow<String?>(null)
    val summaryResult: StateFlow<String?> = _summaryResult.asStateFlow()

    fun loadRecording(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val rec = recordingDao.getRecordingById(id)
            _recording.value = rec
            if (rec?.transcription != null) {
                _transcriptionResult.value = rec.transcription
            }
            if (rec?.summary != null) {
                _summaryResult.value = rec.summary
            }
        }
    }

    fun updateTitle(newTitle: String) {
        val rec = _recording.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            recordingDao.updateTitle(rec.id, newTitle)
            val updatedRec = recordingDao.getRecordingById(rec.id)
            _recording.value = updatedRec
        }
    }

    fun updateTags(newTags: String) {
        val rec = _recording.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            recordingDao.updateTags(rec.id, newTags)
            val updatedRec = recordingDao.getRecordingById(rec.id)
            _recording.value = updatedRec
        }
    }

    fun startTranscription() {
        val rec = _recording.value ?: return
        viewModelScope.launch {
            _isTranscribing.value = true
            _transcriptionStatus.value = "Łączenie z serwerami OpenAI..."
            
            val file = File(rec.filePath)
            if (!file.exists()) {
                _transcriptionStatus.value = "Błąd: Plik nagrania nie istnieje."
                _isTranscribing.value = false
                return@launch
            }

            val result = openAiRepository.transcribeFile(file)
            
            result.onSuccess { text ->
                _transcriptionResult.value = text
                _transcriptionStatus.value = "Generowanie podsumowania..."
                
                val summaryRes = openAiRepository.generateSummary(text)
                summaryRes.onSuccess { summary ->
                    _summaryResult.value = summary
                    _transcriptionStatus.value = null
                    
                    // Zapis w bazie
                    withContext(Dispatchers.IO) {
                        recordingDao.updateTranscriptionAndSummary(rec.id, text, summary)
                    }
                }.onFailure { error ->
                    _transcriptionStatus.value = "Błąd podsumowania: ${error.message}"
                }
            }.onFailure { error ->
                _transcriptionStatus.value = "Błąd: ${error.message}"
            }
            
            if (_transcriptionStatus.value == null) {
                _isTranscribing.value = false
            } else if (_transcriptionStatus.value?.startsWith("Błąd") == true) {
                _isTranscribing.value = false
            }
        }
    }
}
