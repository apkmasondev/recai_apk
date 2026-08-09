package com.example.recai.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.recai.R
import com.example.recai.data.local.entity.TagEntity
import com.example.recai.presentation.common.parseTagColor

private val PRESET_COLORS = listOf(
    "#FFF44336", "#FFE91E63", "#FF9C27B0", "#FF673AB7", "#FF3F51B5",
    "#FF2196F3", "#FF03A9F4", "#FF00BCD4", "#FF009688", "#FF4CAF50",
    "#FF8BC34A", "#FFCDDC39", "#FFFFEB3B", "#FFFFC107", "#FFFF9800", "#FFFF5722"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagsSettingsScreen(
    onBack: () -> Unit,
    viewModel: TagsSettingsViewModel = hiltViewModel()
) {
    val tags by viewModel.tags.collectAsState()
    val error by viewModel.error.collectAsState()

    var editorTarget by remember { mutableStateOf<TagEntity?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var tagName by remember { mutableStateOf("") }
    var tagColorHex by remember { mutableStateOf(PRESET_COLORS.first()) }
    var pendingDeletion by remember { mutableStateOf<TagEntity?>(null) }

    if (editorOpen) {
        AlertDialog(
            onDismissRequest = { editorOpen = false; editorTarget = null },
            title = {
                Text(
                    stringResource(
                        if (editorTarget == null) R.string.tags_add_title else R.string.tags_edit_title
                    )
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = tagName,
                        onValueChange = { tagName = it; viewModel.clearError() },
                        label = { Text(stringResource(R.string.tags_name_label)) },
                        singleLine = true,
                        isError = error != null,
                        supportingText = error?.let { { Text(stringResource(it)) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(stringResource(R.string.tags_pick_color))
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(48.dp),
                        modifier = Modifier.heightIn(max = 180.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(PRESET_COLORS) { colorHex ->
                            val isSelected = tagColorHex == colorHex
                            val selectedLabel = stringResource(R.string.tags_color_selected)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    // 48dp zamiast 40dp - minimalny cel dotyku.
                                    .size(48.dp)
                                    .background(parseTagColor(colorHex), CircleShape)
                                    .then(
                                        // Zaznaczenie bylo wczesniej robione przez
                                        // nalozenie polprzezroczystej bieli, co przy
                                        // jasnych kolorach bylo niewidoczne.
                                        if (isSelected) {
                                            Modifier.border(
                                                3.dp,
                                                MaterialTheme.colorScheme.onSurface,
                                                CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { tagColorHex = colorHex }
                                    .semantics { if (isSelected) contentDescription = selectedLabel }
                            ) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = tagName.isNotBlank(),
                    onClick = {
                        val target = editorTarget
                        if (target == null) {
                            viewModel.addTag(tagName, tagColorHex) { editorOpen = false }
                        } else {
                            viewModel.updateTag(target, tagName, tagColorHex) { editorOpen = false }
                        }
                    }
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { editorOpen = false; editorTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    pendingDeletion?.let { target ->
        // Kasowanie tagu bylo wczesniej natychmiastowe po dotknieciu kosza.
        AlertDialog(
            onDismissRequest = { pendingDeletion = null },
            title = { Text(stringResource(R.string.tags_delete_dialog_title)) },
            text = { Text(stringResource(R.string.tags_delete_dialog_text, target.name)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.removeTag(target)
                    pendingDeletion = null
                }) {
                    Text(
                        stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletion = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tags_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editorTarget = null
                    tagName = ""
                    tagColorHex = PRESET_COLORS.random()
                    viewModel.clearError()
                    editorOpen = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.tags_add))
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(tags, key = { it.id }) { tag ->
                TagItemRow(
                    tag = tag,
                    onDelete = { pendingDeletion = tag },
                    onEdit = {
                        editorTarget = tag
                        tagName = tag.name
                        tagColorHex = tag.colorHex
                        viewModel.clearError()
                        editorOpen = true
                    }
                )
            }
        }
    }
}

@Composable
private fun TagItemRow(tag: TagEntity, onDelete: () -> Unit, onEdit: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable { onEdit() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(parseTagColor(tag.colorHex), CircleShape)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = tag.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.tags_delete, tag.name),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
