package com.example.recai.presentation.library

import android.content.ClipData
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.recai.R
import com.example.recai.presentation.common.parseTagColor
import com.example.recai.presentation.common.splitTags
import com.example.recai.presentation.common.tagColorFor
import androidx.compose.ui.platform.ClipEntry
import kotlinx.coroutines.launch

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
    val dbTags by viewModel.availableTags.collectAsState()

    val context = LocalContext.current
    // LocalClipboard zastapil LocalClipboardManager - nowe API jest suspend,
    // bo na Androidzie 13+ zapis do schowka moze wymagac odpytania systemu.
    val clipboard = LocalClipboard.current
    val clipboardScope = rememberCoroutineScope()

    fun copyToClipboard(label: String, text: String, toast: String) {
        clipboardScope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text)))
            Toast.makeText(context, toast, Toast.LENGTH_SHORT).show()
        }
    }

    var showEditDialog by remember { mutableStateOf(false) }
    var editTitleText by remember { mutableStateOf("") }
    var showTagDialog by remember { mutableStateOf(false) }

    LaunchedEffect(recordingId) {
        showEditDialog = false
        showTagDialog = false
        viewModel.loadRecording(recordingId)
    }

    val currentTags = splitTags(recording?.tags)

    if (showTagDialog) {
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text(stringResource(R.string.detail_add_tag)) },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(dbTags, key = { it.id }) { tagEntity ->
                        TextButton(
                            onClick = {
                                if (tagEntity.name !in currentTags) {
                                    viewModel.updateTags((currentTags + tagEntity.name).joinToString(","))
                                }
                                showTagDialog = false
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(
                                "#${tagEntity.name}",
                                color = parseTagColor(tagEntity.colorHex),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTagDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(stringResource(R.string.detail_rename_title)) },
            text = {
                OutlinedTextField(
                    value = editTitleText,
                    onValueChange = { editTitleText = it },
                    label = { Text(stringResource(R.string.detail_rename_label)) },
                    singleLine = true,
                    isError = editTitleText.isBlank()
                )
            },
            confirmButton = {
                TextButton(
                    // Zapis pustej nazwy dawal w bibliotece kafelek bez tytulu.
                    enabled = editTitleText.isNotBlank(),
                    onClick = {
                        viewModel.updateTitle(editTitleText)
                        showEditDialog = false
                    }
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        recording?.title ?: stringResource(R.string.detail_title),
                        // Dlugie nazwy rozpychaly wczesniej pasek i przykrywaly akcje.
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    if (resultText != null) {
                        IconButton(onClick = {
                            val shareText = buildString {
                                append(recording?.title.orEmpty())
                                append("\n\n")
                                summaryText?.let {
                                    append(it)
                                    append("\n\n---\n\n")
                                }
                                append(resultText)
                            }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    sendIntent,
                                    context.getString(R.string.detail_share_chooser)
                                )
                            )
                        }) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = stringResource(R.string.detail_share),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = {
                        editTitleText = recording?.title.orEmpty()
                        showEditDialog = true
                    }) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = stringResource(R.string.detail_rename),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(currentTags, key = { it }) { tag ->
                    val tagColor = tagColorFor(tag, dbTags)
                    FilterChip(
                        selected = true,
                        onClick = {
                            viewModel.updateTags(currentTags.filter { it != tag }.joinToString(","))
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
                        label = { Text(stringResource(R.string.detail_add_tag_button)) }
                    )
                }
            }

            // Komunikat o bledzie byl wczesniej pokazywany wylacznie wtedy, gdy
            // transkrypcja jeszcze nie istniala. Nieudane podsumowanie po udanej
            // transkrypcji nie dawalo zadnej informacji zwrotnej.
            status?.let { message ->
                if (!isTranscribing) {
                    StatusBanner(
                        message = message,
                        onRetry = if (resultText != null && summaryText == null) {
                            { viewModel.retrySummary() }
                        } else null,
                        onDismiss = viewModel::dismissStatus
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }

            when {
                isTranscribing -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(top = 32.dp)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            status ?: stringResource(R.string.detail_processing),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                resultText == null -> {
                    Button(
                        onClick = { viewModel.startTranscription() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(
                            stringResource(R.string.detail_generate),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.detail_generate_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
                    val tabs = listOf(
                        stringResource(R.string.detail_tab_summary),
                        stringResource(R.string.detail_tab_transcript)
                    )

                    PrimaryTabRow(
                        selectedTabIndex = selectedTabIndex,
                        containerColor = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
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
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    if (selectedTabIndex == 0) {
                        TextPanel(
                            header = stringResource(R.string.detail_summary_header),
                            headerColor = MaterialTheme.colorScheme.primary,
                            body = summaryText,
                            emptyMessage = stringResource(R.string.detail_no_summary),
                            copyDescription = stringResource(R.string.detail_copy_summary),
                            onCopy = {
                                copyToClipboard(
                                    label = context.getString(R.string.detail_tab_summary),
                                    text = summaryText.orEmpty(),
                                    toast = context.getString(R.string.detail_copied_summary)
                                )
                            }
                        )
                    } else {
                        TextPanel(
                            header = stringResource(R.string.detail_transcript_header),
                            headerColor = MaterialTheme.colorScheme.onBackground,
                            body = resultText,
                            emptyMessage = stringResource(R.string.detail_no_transcript),
                            copyDescription = stringResource(R.string.detail_copy_transcript),
                            onCopy = {
                                copyToClipboard(
                                    label = context.getString(R.string.detail_tab_transcript),
                                    text = resultText.orEmpty(),
                                    toast = context.getString(R.string.detail_copied_transcript)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBanner(message: String, onRetry: (() -> Unit)?, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                onRetry?.let {
                    TextButton(onClick = it) { Text(stringResource(R.string.biometric_retry)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
            }
        }
    }
}

@Composable
private fun TextPanel(
    header: String,
    headerColor: androidx.compose.ui.graphics.Color,
    body: String?,
    emptyMessage: String,
    copyDescription: String,
    onCopy: () -> Unit
) {
    if (body == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(emptyMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(header, style = MaterialTheme.typography.titleMedium, color = headerColor)
            IconButton(onClick = onCopy) {
                Icon(Icons.Default.ContentCopy, contentDescription = copyDescription, tint = headerColor)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            // Pojedynczy dlugi tekst w LazyColumn nie daje zadnej korzysci -
            // zwykly scroll jest tanszy i poprawnie mierzy wysokosc.
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
