package com.example.recai.presentation.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.recai.data.local.entity.RecordingEntity
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onRecordingClick: (Long) -> Unit,
    onBackToRecord: () -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val recordings by viewModel.recordings.collectAsState()
    val currentlyPlayingId by viewModel.currentlyPlayingId.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val currentPosition by viewModel.currentPosition.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Moje nagrania", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBackToRecord) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wstecz", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Default.Settings, contentDescription = "Ustawienia", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1E1E1E))
            )
        },
        containerColor = Color(0xFF121212)
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            val selectedTagFilter by viewModel.selectedTagFilter.collectAsState()
            val dbTags by viewModel.availableTags.collectAsState()
            
            val allTag = com.example.recai.data.local.entity.TagEntity(-1, "Wszystkie", "#FF6200EE") // primary color fallback
            val tagsForFilter = listOf(allTag) + dbTags

            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tagsForFilter) { tagEntity ->
                    val tag = tagEntity.name
                    val isSelected = (selectedTagFilter ?: "Wszystkie") == tag
                    val colorInt = android.graphics.Color.parseColor(tagEntity.colorHex)
                    val tagColor = if (tag == "Wszystkie") MaterialTheme.colorScheme.primary else Color(colorInt)
                    
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.setTagFilter(if (tag == "Wszystkie") null else tag) },
                        label = { Text(if (tag == "Wszystkie") tag else "#$tag") },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            selectedContainerColor = tagColor.copy(alpha = 0.8f),
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            if (recordings.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Brak nagrań.", color = Color.Gray)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { Spacer(modifier = Modifier.height(8.dp)) }
                    
                    items(recordings, key = { it.id }) { recording ->
                        val isThisPlaying = currentlyPlayingId == recording.id
                        RecordingItem(
                            recording = recording,
                            dbTags = dbTags,
                            isThisPlaying = isThisPlaying,
                            isPlaying = isPlaying && isThisPlaying,
                            currentPosition = if (isThisPlaying) currentPosition else 0L,
                            onPlayPauseClick = { viewModel.playRecording(recording) },
                            onDeleteClick = { viewModel.deleteRecording(recording) },
                            onSeek = { position -> viewModel.seekTo(position) },
                            onClick = { onRecordingClick(recording.id) }
                        )
                    }
                    
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
fun RecordingItem(
    recording: RecordingEntity,
    dbTags: List<com.example.recai.data.local.entity.TagEntity>,
    isThisPlaying: Boolean,
    isPlaying: Boolean,
    currentPosition: Long,
    onPlayPauseClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onSeek: (Long) -> Unit,
    onClick: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    
    val dateString = dateFormat.format(Date(recording.createdAt))
    
    val durationSec = recording.durationMs / 1000
    val durationString = String.format(Locale.getDefault(), "%02d:%02d", durationSec / 60, durationSec % 60)

    val currentSec = currentPosition / 1000
    val currentString = String.format(Locale.getDefault(), "%02d:%02d", currentSec / 60, currentSec % 60)

    val displayTitle = if (recording.title.startsWith("REC_") && recording.title.endsWith(".wav")) {
        "Nagranie z ${timeFormat.format(Date(recording.createdAt))}"
    } else {
        recording.title.ifBlank { "Nagranie ${recording.id}" }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = dateString,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                    if (recording.tags.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            recording.tags.split(",").forEach { tag ->
                                val trimmed = tag.trim()
                                if (trimmed.isNotBlank()) {
                                    val matchedTag = dbTags.find { it.name == trimmed }
                                    val colorInt = matchedTag?.colorHex?.let { android.graphics.Color.parseColor(it) }
                                    val tagColor = if (colorInt != null) Color(colorInt) else Color(0xFF90A4AE)
                                    Text(
                                        text = "#$trimmed",
                                        color = tagColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
                
                IconButton(onClick = onDeleteClick) {
                    Icon(Icons.Default.Delete, contentDescription = "Usuń", tint = MaterialTheme.colorScheme.error)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Play / Pause Button
                IconButton(
                    onClick = onPlayPauseClick,
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.primary, shape = androidx.compose.foundation.shape.CircleShape)
                ) {
                    if (isPlaying) {
                        Text("||", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Slider(
                        value = if (isThisPlaying) currentPosition.toFloat() else 0f,
                        onValueChange = { onSeek(it.toLong()) },
                        valueRange = 0f..recording.durationMs.toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(if (isThisPlaying) currentString else "00:00", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), fontSize = 12.sp)
                        Text(durationString, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            TextButton(onClick = onClick) {
                Text("Otwórz notatkę", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}
