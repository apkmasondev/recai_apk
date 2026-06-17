package com.example.recai.presentation.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import android.content.Intent
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.graphics.Color
import java.io.File

import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ContentCopy
import android.widget.Toast

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    recordingId: Long,
    onBack: () -> Unit,
    viewModel: DetailViewModel = hiltViewModel()
) {
    val recording by viewModel.recording.collectAsState()
    val isTranscribing by viewModel.isTranscribing.collectAsState()
    val status by viewModel.transcriptionStatus.collectAsState()
    val resultText by viewModel.transcriptionResult.collectAsState()
    val summaryText by viewModel.summaryResult.collectAsState()

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var showEditDialog by remember { mutableStateOf(false) }
    var editTitleText by remember { mutableStateOf("") }
    var showTagDialog by remember { mutableStateOf(false) }

    LaunchedEffect(recordingId) {
        showEditDialog = false
        showTagDialog = false
        viewModel.loadRecording(recordingId)
    }

    val dbTags by viewModel.availableTags.collectAsState()

    if (showTagDialog) {
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text("Dodaj tag") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                    items(dbTags) { tagEntity ->
                        val tag = tagEntity.name
                        val colorInt = android.graphics.Color.parseColor(tagEntity.colorHex)
                        val tagColor = Color(colorInt)
                        TextButton(
                            onClick = {
                                val currentTags = recording?.tags?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
                                if (!currentTags.contains(tag)) {
                                    val newTags = (currentTags + listOf(tag)).joinToString(",")
                                    viewModel.updateTags(newTags)
                                }
                                showTagDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("#$tag", color = tagColor, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTagDialog = false }) {
                    Text("Zamknij")
                }
            }
        )
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Zmień nazwę nagrania") },
            text = {
                OutlinedTextField(
                    value = editTitleText,
                    onValueChange = { editTitleText = it },
                    label = { Text("Nowa nazwa") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateTitle(editTitleText)
                    showEditDialog = false
                }) {
                    Text("Zapisz")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Anuluj")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(recording?.title ?: "Szczegóły nagrania", color = MaterialTheme.colorScheme.onBackground) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Wstecz", tint = MaterialTheme.colorScheme.onBackground)
                    }
                },
                actions = {
                    if (resultText != null) {
                        IconButton(onClick = {
                            val shareText = buildString {
                                append("Z nagrania: ${recording?.title ?: ""}\n\n")
                                if (summaryText != null) {
                                    append(summaryText)
                                    append("\n\n---\n\n")
                                }
                                append(resultText)
                            }
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            val shareIntent = Intent.createChooser(sendIntent, "Udostępnij notatkę")
                            context.startActivity(shareIntent)
                        }) {
                            Icon(Icons.Default.Share, "Udostępnij", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    IconButton(onClick = {
                        editTitleText = recording?.title ?: ""
                        showEditDialog = true
                    }) {
                        Icon(Icons.Default.Edit, "Edytuj nazwę", tint = MaterialTheme.colorScheme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            val currentTags = recording?.tags?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(currentTags) { tag ->
                    val matchedTag = dbTags.find { it.name == tag }
                    val colorInt = matchedTag?.colorHex?.let { android.graphics.Color.parseColor(it) }
                    val tagColor = if (colorInt != null) Color(colorInt) else Color(0xFF90A4AE)
                    FilterChip(
                        selected = true,
                        onClick = { 
                            val newTags = currentTags.filter { it != tag }.joinToString(",")
                            viewModel.updateTags(newTags)
                        },
                        label = { Text("#$tag") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tagColor.copy(alpha = 0.2f),
                            selectedLabelColor = tagColor
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { showTagDialog = true },
                        label = { Text("+ Dodaj") }
                    )
                }
            }

            if (resultText == null && !isTranscribing) {
                Button(
                    onClick = { viewModel.startTranscription() },
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Generuj transkrypcję (OpenAI)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary)
                }

                Spacer(modifier = Modifier.height(16.dp))
                if (status != null) {
                    Text(
                        text = status ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text(
                        text = "Wymaga wprowadzonego klucza w Ustawieniach. Zapewnia błyskawiczną i precyzyjną transkrypcję z użyciem bezpiecznego protokołu TLS na potężnych serwerach OpenAI.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            } else if (isTranscribing) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(status ?: "Przetwarzanie...", color = MaterialTheme.colorScheme.onBackground)
                }
            } else {
                var selectedTabIndex by remember { mutableIntStateOf(0) }
                val tabs = listOf("Podsumowanie", "Transkrypcja")

                TabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            text = { 
                                Text(
                                    text = title, 
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                ) 
                            }
                        )
                    }
                }

                if (selectedTabIndex == 0) {
                    if (summaryText != null) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Analiza i Podsumowanie:", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                IconButton(onClick = {
                                    clipboardManager.setText(AnnotatedString(summaryText ?: ""))
                                    Toast.makeText(context, "Skopiowano podsumowanie", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Default.ContentCopy, "Kopiuj podsumowanie", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            ) {
                                LazyColumn(modifier = Modifier.padding(16.dp)) {
                                    item {
                                        Text(
                                            text = summaryText ?: "",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Brak podsumowania. Użyj przycisku generowania powyżej.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                        }
                    }
                } else {
                    if (resultText != null) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Pełna Transkrypcja:", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                                IconButton(onClick = {
                                    clipboardManager.setText(AnnotatedString(resultText ?: ""))
                                    Toast.makeText(context, "Skopiowano transkrypcję", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Default.ContentCopy, "Kopiuj transkrypcję", tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            ) {
                                LazyColumn(modifier = Modifier.padding(16.dp)) {
                                    item {
                                        Text(
                                            text = resultText ?: "",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Brak transkrypcji.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}
