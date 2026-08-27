@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("History") },
            actions = {
                if (transfers.isNotEmpty()) {
                    TextButton(onClick = { viewModel.clearAllHistory() }) { Text("Clear all") }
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
                    SparkCard(onClick = {
                        val openable = t.savedPath ?: t.sourceUri
                        if (openable != null) FileOpener.open(context, openable, t.fileName)
                    }) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            FileThumbnail(source = t.savedPath ?: t.sourceUri, category = t.category, modifier = Modifier.size(48.dp))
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
                            IconButton(onClick = { viewModel.deleteTransfer(t) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
