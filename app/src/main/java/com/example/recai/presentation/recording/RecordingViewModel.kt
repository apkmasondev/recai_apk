package com.example.recai.presentation.recording

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.recai.domain.usecase.StartRecordingUseCase
import com.example.recai.domain.usecase.StopRecordingUseCase
import com.example.recai.service.AudioRecorder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RecordingViewModel @Inject constructor(
    private val startRecordingUseCase: StartRecordingUseCase,
    private val stopRecordingUseCase: StopRecordingUseCase,
    audioRecorder: AudioRecorder
) : ViewModel() {

    val isRecording: StateFlow<Boolean> = audioRecorder.isRecordingFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val amplitude: StateFlow<Int> = audioRecorder.amplitudeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    private val _recordingDurationSeconds = MutableStateFlow(0L)
    val recordingDurationSeconds: StateFlow<Long> = _recordingDurationSeconds.asStateFlow()

    private var timerJob: Job? = null

    init {
        // Obserwacja stanu nagrywania by uruchomić/zatrzymać timer
        viewModelScope.launch {
            isRecording.collect { recording ->
                if (recording) {
                    startTimer()
                } else {
                    stopTimer()
                }
            }
        }
    }

    fun toggleRecording() {
        if (isRecording.value) {
            stopRecordingUseCase()
        } else {
            _recordingDurationSeconds.value = 0L
            startRecordingUseCase()
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _recordingDurationSeconds.value += 1
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
        _recordingDurationSeconds.value = 0L
    }
}
