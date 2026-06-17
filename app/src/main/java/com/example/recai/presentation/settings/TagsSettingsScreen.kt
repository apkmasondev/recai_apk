package com.example.recai.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.recai.data.local.entity.TagEntity
import androidx.compose.foundation.lazy.grid.items as gridItems
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagsSettingsScreen(
    onBack: () -> Unit,
    viewModel: TagsSettingsViewModel = hiltViewModel()
) {
    val tags by viewModel.tags.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var selectedTagToEdit by remember { mutableStateOf<TagEntity?>(null) }
    var tagName by remember { mutableStateOf("") }
    var tagColorHex by remember { mutableStateOf("") }

    val presetColors = listOf(
        "#F44336", "#E91E63", "#9C27B0", "#673AB7", "#3F51B5",
        "#2196F3", "#03A9F4", "#00BCD4", "#009688", "#4CAF50",
        "#8BC34A", "#CDDC39", "#FFEB3B", "#FFC107", "#FF9800", "#FF5722"
    )

    if (showAddDialog || showEditDialog) {
        AlertDialog(
            onDismissRequest = { 
                showAddDialog = false
                showEditDialog = false 
            },
            title = { Text(if (showAddDialog) "Dodaj nowy tag" else "Edytuj tag") },
            text = {
                Column {
                    OutlinedTextField(
                        value = tagName,
                        onValueChange = { tagName = it },
                        label = { Text("Nazwa tagu") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Wybierz kolor:")
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Kolory predefiniowane
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(40.dp),
                        modifier = Modifier.heightIn(max = 150.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        gridItems(presetColors) { colorHex ->
                            val colorInt = android.graphics.Color.parseColor(colorHex)
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(color = Color(colorInt), shape = CircleShape)
                                    .clickable { tagColorHex = colorHex }
                                    .then(
                                        if (tagColorHex == colorHex) 
                                            Modifier.background(Color.White.copy(alpha = 0.3f), CircleShape) 
                                        else Modifier
                                    )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (showAddDialog) {
                        viewModel.addTag(tagName, tagColorHex)
                    } else if (showEditDialog && selectedTagToEdit != null) {
                        viewModel.updateTag(selectedTagToEdit!!, tagName, tagColorHex)
                    }
                    showAddDialog = false
                    showEditDialog = false
                    selectedTagToEdit = null
                }) {
                    Text("Zapisz")
                }
            },
            dismissButton = {
                TextButton(onClick = { 
                    showAddDialog = false
                    showEditDialog = false
                    selectedTagToEdit = null 
                }) {
                    Text("Anuluj")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Zarządzanie Tagami", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Wstecz", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1E1E1E))
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { 
                tagName = ""
                tagColorHex = presetColors.random()
                showAddDialog = true 
            }, containerColor = MaterialTheme.colorScheme.primary) {
                Icon(Icons.Default.Add, contentDescription = "Dodaj Tag", tint = Color.White)
            }
        },
        containerColor = Color(0xFF121212)
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(tags, key = { it.id }) { tag ->
                TagItemRow(
                    tag = tag, 
                    onDelete = { viewModel.removeTag(tag) },
                    onEdit = { 
                        tagName = tag.name
                        tagColorHex = tag.colorHex
                        selectedTagToEdit = tag
                        showEditDialog = true
                    }
                )
            }
        }
    }
}

@Composable
fun TagItemRow(tag: TagEntity, onDelete: () -> Unit, onEdit: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable { onEdit() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val colorInt = try {
                    android.graphics.Color.parseColor(tag.colorHex)
                } catch (e: Exception) {
                    android.graphics.Color.GRAY
                }
                Box(
                    modifier = Modifier.size(24.dp).background(color = Color(colorInt), shape = CircleShape)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(text = tag.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, "Usuń tag", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}
