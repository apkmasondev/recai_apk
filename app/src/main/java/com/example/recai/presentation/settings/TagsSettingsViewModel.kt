package com.example.recai.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.recai.data.local.dao.TagDao
import com.example.recai.data.local.entity.TagEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TagsSettingsViewModel @Inject constructor(
    private val tagDao: TagDao
) : ViewModel() {

    val tags: StateFlow<List<TagEntity>> = tagDao.getAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addTag(name: String, colorHex: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = tagDao.getTagByName(name.trim())
            if (existing == null && name.isNotBlank()) {
                tagDao.insertTag(TagEntity(name = name.trim(), colorHex = colorHex))
            }
        }
    }

    fun removeTag(tag: TagEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            tagDao.deleteTag(tag)
        }
    }

    fun updateTag(tag: TagEntity, newName: String, newColorHex: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (newName.isNotBlank()) {
                val updatedTag = tag.copy(name = newName.trim(), colorHex = newColorHex)
                tagDao.updateTag(updatedTag)
            }
        }
    }
}
