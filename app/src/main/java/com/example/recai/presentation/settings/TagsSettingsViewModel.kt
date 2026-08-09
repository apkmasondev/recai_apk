package com.example.recai.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.recai.R
import com.example.recai.data.local.dao.RecordingDao
import com.example.recai.data.local.dao.TagDao
import com.example.recai.data.local.entity.TagEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class TagsSettingsViewModel @Inject constructor(
    private val tagDao: TagDao,
    private val recordingDao: RecordingDao
) : ViewModel() {

    val tags: StateFlow<List<TagEntity>> = tagDao.getAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Komunikat bledu walidacji. Wczesniej proba dodania duplikatu po prostu
     * nic nie robila - dialog sie zamykal, a tag sie nie pojawial.
     */
    private val _error = MutableStateFlow<Int?>(null)
    val error: StateFlow<Int?> = _error.asStateFlow()

    fun clearError() {
        _error.value = null
    }

    fun addTag(name: String, colorHex: String, onDone: () -> Unit) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val exists = withContext(Dispatchers.IO) { tagDao.getTagByName(trimmed) != null }
            if (exists) {
                _error.value = R.string.tags_duplicate
                return@launch
            }
            withContext(Dispatchers.IO) {
                tagDao.insertTag(TagEntity(name = trimmed, colorHex = colorHex))
            }
            onDone()
        }
    }

    fun removeTag(tag: TagEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            tagDao.deleteTag(tag)
        }
    }

    fun updateTag(tag: TagEntity, newName: String, newColorHex: String, onDone: () -> Unit) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val clash = withContext(Dispatchers.IO) { tagDao.getTagByName(trimmed) }
            if (clash != null && clash.id != tag.id) {
                _error.value = R.string.tags_duplicate
                return@launch
            }
            withContext(Dispatchers.IO) {
                tagDao.updateTag(tag.copy(name = trimmed, colorHex = newColorHex))
                if (trimmed != tag.name) {
                    renameTagInRecordings(tag.name, trimmed)
                }
            }
            onDone()
        }
    }

    /**
     * Przepisuje nazwe tagu we wszystkich nagraniach.
     *
     * Zmiana nazwy aktualizowala wczesniej wylacznie tabele tags, a nagrania
     * zostawaly ze stara etykieta - traciły przypisanie do tagu i jego kolor.
     *
     * Podmiana idzie po rozbitej liscie, a nie przez SQL REPLACE, bo ten drugi
     * trafialby takze w podciagi (zmiana "Dom" psulaby tag "Domowe").
     */
    private suspend fun renameTagInRecordings(oldName: String, newName: String) {
        recordingDao.getRecordingsWithTags().forEach { recording ->
            val current = recording.tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            if (oldName !in current) return@forEach
            val updated = current.map { if (it == oldName) newName else it }.distinct()
            recordingDao.updateTags(recording.id, updated.joinToString(","))
        }
    }
}
