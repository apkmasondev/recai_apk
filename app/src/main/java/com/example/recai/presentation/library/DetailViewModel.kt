package com.example.recai.presentation.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.recai.R
import com.example.recai.data.local.dao.RecordingDao
import com.example.recai.data.local.dao.TagDao
import com.example.recai.data.local.entity.RecordingEntity
import com.example.recai.data.local.entity.TagEntity
import com.example.recai.data.remote.OpenAiRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
class DetailViewModel @Inject constructor(
    application: Application,
    private val recordingDao: RecordingDao,
    private val openAiRepository: OpenAiRepository,
    private val tagDao: TagDao
) : AndroidViewModel(application) {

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

    private var loadedId: Long? = null

    fun loadRecording(id: Long) {
        // Chroni przed ponownym ladowaniem przy kazdej rekompozycji.
        if (loadedId == id) return
        loadedId = id
        viewModelScope.launch(Dispatchers.IO) {
            val rec = recordingDao.getRecordingById(id)
            _recording.value = rec
            _transcriptionResult.value = rec?.transcription
            _summaryResult.value = rec?.summary
        }
    }

    fun updateTitle(newTitle: String) {
        val rec = _recording.value ?: return
        val trimmed = newTitle.trim()
        // Pusta nazwa dawala w bibliotece kafelek bez tytulu.
        if (trimmed.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            recordingDao.updateTitle(rec.id, trimmed)
            _recording.value = recordingDao.getRecordingById(rec.id)
        }
    }

    fun updateTags(newTags: String) {
        val rec = _recording.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            recordingDao.updateTags(rec.id, newTags)
            _recording.value = recordingDao.getRecordingById(rec.id)
        }
    }

    fun dismissStatus() {
        _transcriptionStatus.value = null
    }

    fun startTranscription() {
        val rec = _recording.value ?: return
        if (_isTranscribing.value) return

        viewModelScope.launch {
            val res = getApplication<Application>().resources
            try {
                _isTranscribing.value = true
                _transcriptionStatus.value = res.getString(R.string.status_connecting)

                val file = File(rec.filePath)
                if (!file.exists()) {
                    _transcriptionStatus.value = res.getString(R.string.error_file_missing)
                    return@launch
                }

                val transcription = openAiRepository.transcribeFile(file).getOrElse { error ->
                    _transcriptionStatus.value = error.message ?: res.getString(R.string.error_unknown)
                    return@launch
                }

                // Transkrypcja jest zapisywana NATYCHMIAST. Wczesniej trafiala do
                // bazy dopiero razem z podsumowaniem, wiec blad drugiego zapytania
                // kasowal wynik pierwszego - uzytkownik placil za Whisper dwa razy.
                _transcriptionResult.value = transcription
                withContext(Dispatchers.IO) {
                    recordingDao.updateTranscription(rec.id, transcription)
                }

                _transcriptionStatus.value = res.getString(R.string.status_summarizing)
                openAiRepository.generateSummary(transcription)
                    .onSuccess { summary ->
                        _summaryResult.value = summary
                        _transcriptionStatus.value = null
                        withContext(Dispatchers.IO) {
                            recordingDao.updateSummary(rec.id, summary)
                        }
                    }
                    .onFailure { error ->
                        _transcriptionStatus.value = res.getString(
                            R.string.status_transcript_saved,
                            error.message ?: res.getString(R.string.error_unknown)
                        )
                    }

                _recording.value = withContext(Dispatchers.IO) { recordingDao.getRecordingById(rec.id) }
            } finally {
                _isTranscribing.value = false
            }
        }
    }

    /** Ponawia wylacznie podsumowanie, gdy transkrypcja juz istnieje. */
    fun retrySummary() {
        val rec = _recording.value ?: return
        val transcription = _transcriptionResult.value ?: return
        if (_isTranscribing.value) return

        viewModelScope.launch {
            val res = getApplication<Application>().resources
            try {
                _isTranscribing.value = true
                _transcriptionStatus.value = res.getString(R.string.status_summarizing)
                openAiRepository.generateSummary(transcription)
                    .onSuccess { summary ->
                        _summaryResult.value = summary
                        _transcriptionStatus.value = null
                        withContext(Dispatchers.IO) { recordingDao.updateSummary(rec.id, summary) }
                    }
                    .onFailure { error ->
                        _transcriptionStatus.value = error.message ?: res.getString(R.string.error_unknown)
                    }
            } finally {
                _isTranscribing.value = false
            }
        }
    }
}
