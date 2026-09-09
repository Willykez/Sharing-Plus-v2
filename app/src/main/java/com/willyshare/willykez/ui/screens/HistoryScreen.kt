@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.data.TransferEntity
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.EmptyState
import com.willyshare.willykez.ui.components.FileThumbnail
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.formatBytes
import com.willyshare.willykez.util.FileOpener
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(viewModel: PulseViewModel) {
    val transfers by viewModel.transfers.collectAsState()
    val context = LocalContext.current
    var selectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    fun exitSelectMode() {
        selectMode = false
        selectedIds = emptySet()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(if (selectMode) "${selectedIds.size} selected" else "History") },
            actions = {
                when {
                    selectMode -> {
                        TextButton(onClick = { exitSelectMode() }) { Text("Cancel") }
                        TextButton(
                            enabled = selectedIds.isNotEmpty(),
                            onClick = {
                                transfers.filter { it.id in selectedIds }.forEach { viewModel.deleteTransfer(it) }
                                exitSelectMode()
                            },
                        ) { Text("Delete") }
                    }
                    transfers.isNotEmpty() -> {
                        TextButton(onClick = { selectMode = true }) { Text("Select") }
                        TextButton(onClick = { viewModel.clearAllHistory() }) { Text("Clear all") }
                    }
                }
            },
        )

        if (transfers.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.History,
                title = "No transfers yet",
                body = "Everything you send or receive shows up here.",
                modifier = Modifier.fillMaxSize().padding(top = 64.dp),
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(transfers, key = { it.id }) { t ->
                    HistoryRow(
                        t = t,
                        selectMode = selectMode,
                        selected = t.id in selectedIds,
                        onOpen = {
                            val openable = t.savedPath ?: t.sourceUri
                            if (openable != null) FileOpener.open(context, openable, t.fileName)
                        },
                        onToggleSelect = {
                            selectedIds = if (t.id in selectedIds) selectedIds - t.id else selectedIds + t.id
                        },
                        onEnterSelectMode = {
                            selectMode = true
                            selectedIds = setOf(t.id)
                        },
                        onDelete = { viewModel.deleteTransfer(t) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(
    t: TransferEntity,
    selectMode: Boolean,
    selected: Boolean,
    onOpen: () -> Unit,
    onToggleSelect: () -> Unit,
    onEnterSelectMode: () -> Unit,
    onDelete: () -> Unit,
) {
    SparkCard(onClick = if (selectMode) onToggleSelect else onOpen) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selectMode) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(Modifier.size(12.dp))
            }
            FileThumbnail(
                source = t.savedPath ?: t.sourceUri,
                category = t.category,
                modifier = Modifier.size(48.dp),
                // Long-press to enter select mode from any row - a lighter-weight entry point
                // than requiring the top-bar "Select" tap first, same convention the file
                // picker already uses for its own multi-select.
                onLongClick = if (!selectMode) onEnterSelectMode else null,
            )
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(t.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (t.isSend) Icons.AutoMirrored.Filled.Send else Icons.Filled.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        "${t.deviceName} \u00b7 ${formatBytes(t.sizeBytes)} \u00b7 ${DateFormat.getDateInstance(DateFormat.SHORT).format(Date(t.timestamp))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (t.status == "FAILED") {
                    Text("Failed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
            if (!selectMode) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
