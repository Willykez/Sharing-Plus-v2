@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.core.formatBytes
import com.willyshare.willykez.net.LocalFileNode
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.EmptyState
import com.willyshare.willykez.ui.components.FilePreviewOverlay
import com.willyshare.willykez.ui.components.FileThumbnail
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.util.FileOpener
import java.io.File

@Composable
fun BrowseScreen(
    viewModel: PulseViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val pathStack by viewModel.browsePathStack.collectAsState()
    val entries by viewModel.browseEntries.collectAsState()
    val loading by viewModel.browseLoading.collectAsState()
    val selectedFiles by viewModel.browseSelectedFiles.collectAsState()
    val selectedFolders by viewModel.browseSelectedFolders.collectAsState()
    val selectionSummary by viewModel.browseSelectionSummary.collectAsState()

    var previewNode by remember { mutableStateOf<LocalFileNode?>(null) }

    BackHandler { onBack() }

    previewNode?.let { node ->
        val category = inferCategory(node.name)
        FilePreviewOverlay(
            source = "file://${node.path}",
            category = category,
            name = node.name,
            onDismiss = { previewNode = null },
            onOpenWith = { FileOpener.open(context, node.path, node.name) },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            title = {
                Text(
                    if (pathStack.isEmpty()) "Storage explorer" else File(pathStack.last()).name.ifBlank { "Storage" },
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("browse_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                if (pathStack.isNotEmpty() && entries.isNotEmpty()) {
                    val allSelected = entries.all { it.path in selectedFiles || it.path in selectedFolders }
                    TextButton(
                        onClick = { viewModel.setBrowseSelectionForCurrentFolder(!allSelected) },
                        modifier = Modifier.testTag("browse_select_all_button"),
                    ) {
                        Text(if (allSelected) "None" else "All")
                    }
                }
            },
        )

        // Breadcrumbs
        if (pathStack.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                pathStack.forEachIndexed { idx, path ->
                    FilterChip(
                        selected = idx == pathStack.lastIndex,
                        onClick = { viewModel.browseJumpTo(idx) },
                        label = { Text(if (idx == 0) "Root" else File(path).name.ifBlank { "Folder" }) },
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                pathStack.isEmpty() -> {
                    LazyColumn(
                        contentPadding = PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(viewModel.storageRoots, key = { it.path }) { root ->
                            SparkCard(onClick = { viewModel.browseIntoRoot(root) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .background(BeaconColors.peerDevice.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            if (root.label.contains("SD", true)) Icons.Filled.SdCard else Icons.Filled.Storage,
                                            contentDescription = null,
                                            tint = BeaconColors.peerDevice,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(root.label, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            root.path,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                loading -> {
                    CircularProgressIndicator(
                        color = BeaconColors.thisDevice,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                entries.isEmpty() -> {
                    EmptyState(
                        title = "Folder is empty",
                        body = "Go back to pick another folder or file.",
                        icon = Icons.Filled.Folder,
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(entries, key = { it.path }) { node ->
                            val isSelected = if (node.isDirectory) node.path in selectedFolders else node.path in selectedFiles
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .combinedClickable(
                                        onClick = {
                                            if (node.isDirectory) viewModel.browseInto(node)
                                            else viewModel.toggleBrowseFile(node.path)
                                        },
                                        onLongClick = {
                                            if (node.isDirectory) viewModel.toggleBrowseFolder(node.path)
                                            else previewNode = node
                                        },
                                    ),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) BeaconColors.thisDevice.copy(alpha = 0.12f)
                                else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) BeaconColors.thisDevice.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (node.isDirectory) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .background(BeaconColors.peerDevice.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Filled.Folder, contentDescription = null, tint = BeaconColors.peerDevice, modifier = Modifier.size(24.dp))
                                        }
                                    } else {
                                        FileThumbnail(
                                            source = "file://${node.path}",
                                            category = inferCategory(node.name),
                                            selected = isSelected,
                                            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(11.dp)),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(node.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (node.isDirectory) "Tap to open · hold to select folder" else formatBytes(node.sizeBytes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (node.isDirectory) viewModel.toggleBrowseFolder(node.path)
                                            else viewModel.toggleBrowseFile(node.path)
                                        },
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .background(
                                                    if (isSelected) BeaconColors.thisDevice else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    CircleShape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isSelected) {
                                                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color(0xFF06201D), modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = selectionSummary.first > 0) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, BeaconColors.thisDevice.copy(alpha = 0.32f)),
                tonalElevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${selectionSummary.first} selected", style = MaterialTheme.typography.titleMedium)
                        Text(formatBytes(selectionSummary.second), style = MaterialTheme.typography.bodySmall, color = BeaconColors.thisDevice)
                    }
                    TextButton(onClick = { viewModel.clearBrowseSelection() }, modifier = Modifier.testTag("browse_clear_button")) {
                        Text("Clear")
                    }
                    Button(
                        onClick = onDone,
                        colors = ButtonDefaults.buttonColors(containerColor = BeaconColors.thisDevice, contentColor = Color(0xFF06201D)),
                        modifier = Modifier.height(48.dp).testTag("browse_done_button"),
                    ) {
                        Text("Use selected")
                    }
                }
            }
        }
    }
}

private fun inferCategory(name: String): String = when {
    name.endsWith(".jpg", true) || name.endsWith(".jpeg", true) || name.endsWith(".png", true) || name.endsWith(".webp", true) -> "photo"
    name.endsWith(".mp4", true) || name.endsWith(".mov", true) || name.endsWith(".mkv", true) -> "video"
    name.endsWith(".mp3", true) || name.endsWith(".m4a", true) || name.endsWith(".wav", true) || name.endsWith(".flac", true) -> "audio"
    name.endsWith(".apk", true) -> "app"
    name.endsWith(".zip", true) || name.endsWith(".rar", true) || name.endsWith(".7z", true) -> "archive"
    else -> "doc"
}
