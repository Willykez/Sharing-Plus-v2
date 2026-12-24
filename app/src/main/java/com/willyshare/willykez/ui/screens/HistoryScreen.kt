@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.R
import com.willyshare.willykez.core.dateBucketLabel
import com.willyshare.willykez.core.formatBytes
import com.willyshare.willykez.core.formatTimeShort
import com.willyshare.willykez.data.TransferEntity
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.EmptyState
import com.willyshare.willykez.ui.components.FileThumbnail
import com.willyshare.willykez.ui.components.MetricChip
import com.willyshare.willykez.ui.components.SectionLabel
import com.willyshare.willykez.ui.components.StatusPill
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.util.FileOpener

private enum class HistoryFilter(val label: String) {
    ALL("All"),
    SENT("Sent"),
    RECEIVED("Received"),
    FAILED("Failed"),
}

@Composable
fun HistoryScreen(viewModel: PulseViewModel) {
    val context = LocalContext.current
    val transfers by viewModel.transfers.collectAsState()

    var filter by remember { mutableStateOf(HistoryFilter.ALL) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showClearDialog by remember { mutableStateOf(false) }

    val selectionMode = selectedIds.isNotEmpty()

    val filtered by remember(transfers, filter, query) {
        derivedStateOf {
            transfers.filter { item ->
                val matchesFilter = when (filter) {
                    HistoryFilter.ALL -> true
                    HistoryFilter.SENT -> item.isSend
                    HistoryFilter.RECEIVED -> !item.isSend
                    HistoryFilter.FAILED -> !item.status.equals("COMPLETED", true)
                }
                val matchesQuery = query.isBlank() ||
                    item.fileName.contains(query.trim(), true) ||
                    item.deviceName.contains(query.trim(), true)
                matchesFilter && matchesQuery
            }
        }
    }

    val grouped by remember(filtered) {
        derivedStateOf {
            filtered.groupBy { dateBucketLabel(it.timestamp) }
        }
    }

    val totalSentBytes by remember(transfers) {
        derivedStateOf { transfers.filter { it.isSend }.sumOf { it.sizeBytes } }
    }
    val totalRecvBytes by remember(transfers) {
        derivedStateOf { transfers.filter { !it.isSend }.sumOf { it.sizeBytes } }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear history?") },
            text = { Text("This removes your transfer log only. Saved files on your device will not be deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllHistory()
                        selectedIds = emptySet()
                        showClearDialog = false
                    },
                    modifier = Modifier.testTag("history_confirm_clear_button"),
                ) {
                    Text("Clear", color = BeaconColors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            title = {
                Text(
                    if (selectionMode) "${selectedIds.size} selected" else "History",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            navigationIcon = {
                if (selectionMode) {
                    IconButton(onClick = { selectedIds = emptySet() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel selection")
                    }
                }
            },
            actions = {
                if (selectionMode) {
                    IconButton(
                        onClick = {
                            transfers.filter { it.id in selectedIds }.forEach { viewModel.deleteTransfer(it) }
                            selectedIds = emptySet()
                        },
                        modifier = Modifier.testTag("history_delete_selected_button"),
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete selected", tint = BeaconColors.danger)
                    }
                } else {
                    IconButton(
                        onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) query = ""
                        },
                        modifier = Modifier.testTag("history_search_toggle"),
                    ) {
                        Icon(if (searchOpen) Icons.Filled.Close else Icons.Filled.Search, contentDescription = "Search history")
                    }
                    if (transfers.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("history_clear_all_button"),
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear all history")
                        }
                    }
                }
            },
        )

        AnimatedVisibility(visible = searchOpen) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search by file or device…") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).testTag("history_search_input"),
            )
        }

        if (transfers.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricChip(
                    label = "Sent",
                    value = formatBytes(totalSentBytes),
                    accent = BeaconColors.thisDevice,
                    modifier = Modifier.weight(1f),
                )
                MetricChip(
                    label = "Received",
                    value = formatBytes(totalRecvBytes),
                    accent = BeaconColors.peerDevice,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HistoryFilter.entries.forEach { entry ->
                FilterChip(
                    selected = filter == entry,
                    onClick = { filter = entry },
                    label = { Text(entry.label) },
                    modifier = Modifier.testTag("history_filter_${entry.name.lowercase()}"),
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyState(
                title = if (transfers.isEmpty()) "No transfers yet" else "No matching records",
                body = if (transfers.isEmpty()) "Files you send or receive will appear here with quick one-tap opening."
                else "Try adjusting your filter or search query.",
                illustrationRes = R.drawable.img_empty_history_1798146475526,
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                grouped.forEach { (bucket, rows) ->
                    item(key = "hdr_$bucket") {
                        SectionLabel(bucket, modifier = Modifier.padding(top = 4.dp))
                    }
                    items(rows, key = { it.id }) { item ->
                        val isSelected = item.id in selectedIds
                        HistoryRow(
                            item = item,
                            isSelected = isSelected,
                            onClick = {
                                if (selectionMode) {
                                    selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                } else {
                                    val path = item.savedPath ?: item.sourceUri
                                    if (!path.isNullOrBlank()) FileOpener.open(context, path, item.fileName)
                                }
                            },
                            onLongClick = {
                                selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                            },
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun HistoryRow(
    item: TransferEntity,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val accent = when {
        !item.status.equals("COMPLETED", true) -> BeaconColors.danger
        item.isSend -> BeaconColors.thisDevice
        else -> BeaconColors.peerDevice
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) BeaconColors.thisDevice.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (isSelected) BeaconColors.thisDevice.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f),
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FileThumbnail(
                source = item.savedPath ?: item.sourceUri,
                category = item.category,
                selected = isSelected,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    item.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${if (item.isSend) "To" else "From"} ${item.deviceName} · ${formatBytes(item.sizeBytes)} · ${formatTimeShort(item.timestamp)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier.size(26.dp).background(BeaconColors.thisDevice, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color(0xFF06201D), modifier = Modifier.size(16.dp))
                }
            } else {
                StatusPill(
                    label = if (!item.status.equals("COMPLETED", true)) "Failed" else if (item.isSend) "Sent" else "In",
                    color = accent,
                    icon = if (item.isSend) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                )
            }
        }
    }
}
