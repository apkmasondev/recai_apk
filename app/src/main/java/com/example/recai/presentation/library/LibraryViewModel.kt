package com.example.recai.presentation.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.recai.data.local.dao.TagDao
import com.example.recai.data.local.entity.RecordingEntity
import com.example.recai.data.local.entity.TagEntity
import com.example.recai.domain.usecase.DeleteRecordingUseCase
import com.example.recai.domain.usecase.GetAllRecordingsUseCase
import com.example.recai.presentation.common.splitTags
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    getAllRecordingsUseCase: GetAllRecordingsUseCase,
    private val deleteRecordingUseCase: DeleteRecordingUseCase,
    tagDao: TagDao,
    @ApplicationContext context: Context
) : ViewModel() {

    val availableTags: StateFlow<List<TagEntity>> = tagDao.getAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** null = brak filtra (wszystkie nagrania). */
    private val _selectedTagFilter = MutableStateFlow<String?>(null)
    val selectedTagFilter: StateFlow<String?> = _selectedTagFilter.asStateFlow()

    val recordings: StateFlow<List<RecordingEntity>> = combine(
        getAllRecordingsUseCase(),
        _selectedTagFilter
    ) { allRecordings, filterTag ->
        // Wczesniej filtr porownywal sie z zaszytym napisem "Wszystkie", co
        // psulo sie przy tagu o takiej samej nazwie. Teraz brak filtra to null.
        if (filterTag == null) {
            allRecordings
        } else {
            allRecordings.filter { filterTag in splitTags(it.tags) }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun setTagFilter(tag: String?) {
        _selectedTagFilter.value = tag
    }

    private val player = ExoPlayer.Builder(context).build().apply {
        // Odtwarzanie przerywa sie po odlaczeniu sluchawek zamiast lecec z glosnika.
        setHandleAudioBecomingNoisy(true)
    }

    private val _currentlyPlayingId = MutableStateFlow<Long?>(null)
    val currentlyPlayingId: StateFlow<Long?> = _currentlyPlayingId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private var progressJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                _isPlaying.value = false
                _currentPosition.value = 0L
                stopProgressTracking()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
            if (isPlaying) startProgressTracking() else stopProgressTracking()
        }
    }

    init {
        player.addListener(playerListener)
    }

    fun playRecording(recording: RecordingEntity) {
        if (_currentlyPlayingId.value == recording.id) {
            if (player.isPlaying) player.pause() else player.play()
            return
        }

        // Przelaczenie na inny plik resetuje pozycje - wczesniej suwak
        // krotko pokazywal pozycje poprzedniego nagrania.
        _currentPosition.value = 0L
        _currentlyPlayingId.value = recording.id
        player.setMediaItem(MediaItem.fromUri(recording.filePath))
        player.prepare()
        player.play()
    }

    /**
     * Przewija odtwarzanie. Ignoruje zadania dotyczace nagrania, ktore nie jest
     * aktualnie zaladowane - wczesniej suwak dowolnego kafelka na liscie
     * przewijal aktualnie grajacy, inny utwor.
     */
    fun seekTo(recordingId: Long, positionMs: Long) {
        if (_currentlyPlayingId.value != recordingId) return
        player.seekTo(positionMs)
        _currentPosition.value = positionMs
    }

    /** Wstrzymuje odtwarzanie, gdy ekran przechodzi w tlo. */
    fun pausePlayback() {
        if (player.isPlaying) player.pause()
    }

    fun deleteRecording(recording: RecordingEntity) {
        viewModelScope.launch {
            if (_currentlyPlayingId.value == recording.id) {
                player.stop()
                player.clearMediaItems()
                _currentlyPlayingId.value = null
                _currentPosition.value = 0L
            }
            deleteRecordingUseCase(recording)
        }
    }

    private fun startProgressTracking() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (true) {
                _currentPosition.value = player.currentPosition
                delay(PROGRESS_INTERVAL_MS)
            }
        }
    }

    private fun stopProgressTracking() {
        progressJob?.cancel()
        progressJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopProgressTracking()
        player.removeListener(playerListener)
        player.release()
    }

    private companion object {
        const val PROGRESS_INTERVAL_MS = 100L
    }
}
