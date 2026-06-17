package com.example.recai.presentation.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.recai.data.local.entity.RecordingEntity
import com.example.recai.domain.usecase.DeleteRecordingUseCase
import com.example.recai.domain.usecase.GetAllRecordingsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

import kotlinx.coroutines.flow.combine

import com.example.recai.data.local.dao.TagDao
import com.example.recai.data.local.entity.TagEntity

@HiltViewModel
class LibraryViewModel @Inject constructor(
    getAllRecordingsUseCase: GetAllRecordingsUseCase,
    private val deleteRecordingUseCase: DeleteRecordingUseCase,
    private val tagDao: TagDao,
    @ApplicationContext context: Context
) : ViewModel() {

    val availableTags: StateFlow<List<TagEntity>> = tagDao.getAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTagFilter = MutableStateFlow<String?>(null)
    val selectedTagFilter: StateFlow<String?> = _selectedTagFilter.asStateFlow()

    val recordings: StateFlow<List<RecordingEntity>> = combine(
        getAllRecordingsUseCase(),
        _selectedTagFilter
    ) { allRecordings, filterTag ->
        if (filterTag == null || filterTag == "Wszystkie") {
            allRecordings
        } else {
            allRecordings.filter { it.tags.split(",").map { t -> t.trim() }.contains(filterTag) }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun setTagFilter(tag: String?) {
        _selectedTagFilter.value = tag
    }

    private val player = ExoPlayer.Builder(context).build()

    private val _currentlyPlayingId = MutableStateFlow<Long?>(null)
    val currentlyPlayingId: StateFlow<Long?> = _currentlyPlayingId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private var progressJob: Job? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    _isPlaying.value = false
                    _currentPosition.value = 0L
                    stopProgressTracking()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
                if (isPlaying) {
                    startProgressTracking()
                } else {
                    stopProgressTracking()
                }
            }
        })
    }

    fun playRecording(recording: RecordingEntity) {
        // Jeśli kliknięto w ten sam utwór
        if (_currentlyPlayingId.value == recording.id) {
            if (player.isPlaying) {
                player.pause()
            } else {
                player.play()
            }
            return
        }

        // Jeśli kliknięto w inny utwór
        _currentlyPlayingId.value = recording.id
        val mediaItem = MediaItem.fromUri(recording.filePath)
        player.setMediaItem(mediaItem)
        player.prepare()
        player.play()
    }

    fun seekTo(positionMs: Long) {
        player.seekTo(positionMs)
        _currentPosition.value = positionMs
    }

    fun deleteRecording(recording: RecordingEntity) {
        viewModelScope.launch {
            if (_currentlyPlayingId.value == recording.id) {
                player.stop()
                _currentlyPlayingId.value = null
            }
            deleteRecordingUseCase(recording)
        }
    }

    private fun startProgressTracking() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (true) {
                _currentPosition.value = player.currentPosition
                delay(100) // Odświeżaj co 100ms
            }
        }
    }

    private fun stopProgressTracking() {
        progressJob?.cancel()
        progressJob = null
    }

    override fun onCleared() {
        super.onCleared()
        player.release()
    }
}
