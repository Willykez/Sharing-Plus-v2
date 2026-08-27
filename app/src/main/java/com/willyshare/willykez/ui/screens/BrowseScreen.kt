@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.net.LocalFileNode
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.EmptyState
import com.willyshare.willykez.ui.components.FilePreviewOverlay
import com.willyshare.willykez.ui.components.FileThumbnail
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.formatBytes
import java.io.File

private enum class BrowseSortOption(val label: String) {
    NAME_ASC("Name"),
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    LARGEST("Largest first"),
    SMALLEST("Smallest first"),
}

private enum class BrowseViewMode { LIST, GRID }

/** Folders always come first (and stay name-sorted, since "newest/largest folder" isn't a
 *  meaningful concept the way it is for a file) - the chosen sort only reorders the files. */
private fun List<LocalFileNode>.sortedFor(option: BrowseSortOption): List<LocalFileNode> {
    val (folders, files) = partition { it.isDirectory }
    val sortedFiles = when (option) {
        BrowseSortOption.NAME_ASC -> files.sortedBy { it.name.lowercase() }
        BrowseSortOption.NEWEST -> files.sortedByDescending { it.lastModified }
        BrowseSortOption.OLDEST -> files.sortedBy { it.lastModified }
        BrowseSortOption.LARGEST -> files.sortedByDescending { it.sizeBytes }
        BrowseSortOption.SMALLEST -> files.sortedBy { it.sizeBytes }
    }
    return folders.sortedBy { it.name.lowercase() } + sortedFiles
}

/** Best-effort category from a bare filesystem extension, for thumbnail/icon purposes only -
 *  the folder browser has no MediaStore category the way the picker does. */
private fun categoryForNode(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif" -> "Photos"
    "mp4", "mkv", "webm", "3gp", "mov", "avi", "m4v" -> "Videos"
    "mp3", "wav", "ogg", "m4a", "flac", "aac", "opus" -> "Audio"
    "apk" -> "Apps"
    "zip", "rar", "7z", "tar", "gz" -> "Archive"
    else -> "Documents"
}

private fun LocalFileNode.thumbnailSource(): String = Uri.fromFile(File(path)).toString()

@Composable
fun BrowseScreen(viewModel: PulseViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val pathStack by viewModel.browsePathStack.collectAsState()
    val entriesRaw by viewModel.browseEntries.collectAsState()
    val loading by viewModel.browseLoading.collectAsState()
    val selectedFiles by viewModel.browseSelectedFiles.collectAsState()
    val selectedFolders by viewModel.browseSelectedFolders.collectAsState()
    val summary by viewModel.browseSelectionSummary.collectAsState()

    var sortOption by remember { mutableStateOf(BrowseSortOption.NAME_ASC) }
    var viewMode by remember { mutableStateOf(BrowseViewMode.LIST) }
    var showSortMenu by remember { mutableStateOf(false) }
    var previewNode by remember { mutableStateOf<LocalFileNode?>(null) }

    val entries = entriesRaw.sortedFor(sortOption)
    val allSelectedHere = entries.isNotEmpty() && entries.all {
        if (it.isDirectory) it.path in selectedFolders else it.path in selectedFiles
    }

    // Internal storage's real path ends in ".../0" (the Android user-profile id) - falling
    // back to the raw last path segment for a breadcrumb label would show a bare "0" instead
    // of "Internal storage", so the top-level segment always prefers the matching
    // StorageRoot's human label.
    fun labelFor(index: Int): String {
        val seg = pathStack[index]
        if (index == 0) {
            viewModel.storageRoots.firstOrNull { it.path == seg }?.let { return it.label }
        }
        return seg.substringAfterLast('/').ifBlank { "Storage" }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(if (pathStack.isEmpty()) "Browse" else labelFor(pathStack.lastIndex)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            actions = {
                if (pathStack.isNotEmpty() && entries.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setBrowseSelectionForCurrentFolder(!allSelectedHere) }) {
                        Icon(
                            if (allSelectedHere) Icons.Filled.RemoveDone else Icons.Filled.DoneAll,
                            contentDescription = if (allSelectedHere) "Select none" else "Select all",
                        )
                    }
                    IconButton(onClick = { viewMode = if (viewMode == BrowseViewMode.LIST) BrowseViewMode.GRID else BrowseViewMode.LIST }) {
                        Icon(
                            if (viewMode == BrowseViewMode.LIST) Icons.Filled.GridView else Icons.Filled.ViewList,
                            contentDescription = "Toggle view",
                        )
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Filled.Sort, contentDescription = "Sort")
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            BrowseSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = { sortOption = option; showSortMenu = false },
                                    trailingIcon = {
                                        if (sortOption == option) Icon(Icons.Filled.Check, contentDescription = null)
                                    },
                                )
                            }
                        }
                    }
                }
            },
        )

        if (pathStack.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                pathStack.forEachIndexed { index, _ ->
                    TextButton(onClick = { viewModel.browseJumpTo(index) }) {
                        Text(labelFor(index), style = MaterialTheme.typography.labelMedium)
                    }
                    if (index != pathStack.lastIndex) Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        previewNode?.let { node ->
            FilePreviewOverlay(
                source = node.thumbnailSource(), category = categoryForNode(node.name), name = node.name,
                onDismiss = { previewNode = null },
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                pathStack.isEmpty() -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(viewModel.storageRoots, key = { it.path }) { root ->
                        SparkCard(onClick = { viewModel.browseIntoRoot(root) }) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.size(12.dp))
                                Text(root.label, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                entries.isEmpty() -> EmptyState(icon = Icons.Filled.Folder, title = "Empty folder", body = "There's nothing here.")
                viewMode == BrowseViewMode.LIST -> LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    items(entries, key = { it.path }) { node ->
                        BrowseListRow(
                            node = node,
                            selected = if (node.isDirectory) node.path in selectedFolders else node.path in selectedFiles,
                            onToggleSelect = { if (node.isDirectory) viewModel.toggleBrowseFolder(node.path) else viewModel.toggleBrowseFile(node.path) },
                            onOpen = { viewModel.browseInto(node) },
                            onPreview = { previewNode = node },
                        )
                    }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(entries, key = { it.path }) { node ->
                        BrowseGridCell(
                            node = node,
                            selected = if (node.isDirectory) node.path in selectedFolders else node.path in selectedFiles,
                            onToggleSelect = { if (node.isDirectory) viewModel.toggleBrowseFolder(node.path) else viewModel.toggleBrowseFile(node.path) },
                            onOpen = { viewModel.browseInto(node) },
                            onPreview = { previewNode = node },
                        )
                    }
                }
            }
        }

        if (summary.first > 0) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${summary.first} selected \u00b7 ${formatBytes(summary.second)}", style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onDone) { Text("Done") }
            }
        }
    }
}

@Composable
private fun BrowseListRow(
    node: LocalFileNode,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onOpen: () -> Unit,
    onPreview: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onToggleSelect) {
            Icon(
                if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = "Select",
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (node.isDirectory) {
            Row(
                modifier = Modifier.weight(1f).padding(vertical = 6.dp).clickable(onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Spacer(Modifier.size(12.dp))
                Text(node.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Row(
                modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FileThumbnail(
                    source = node.thumbnailSource(),
                    category = categoryForNode(node.name),
                    onClick = onToggleSelect,
                    onLongClick = onPreview,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(node.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatBytes(node.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Folders: tap opens, long-press selects. Files: tap selects, long-press previews - mirrors
 *  how a typical file manager's grid behaves, since there's no separate checkbox affordance
 *  once everything is a square tile. */
@Composable
private fun BrowseGridCell(
    node: LocalFileNode,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onOpen: () -> Unit,
    onPreview: () -> Unit,
) {
    Column {
        Box {
            if (node.isDirectory) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .size(110.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.small)
                        .combinedClickable(onClick = onOpen, onLongClick = onToggleSelect),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                }
            } else {
                FileThumbnail(
                    source = node.thumbnailSource(),
                    category = categoryForNode(node.name),
                    selected = selected,
                    onClick = onToggleSelect,
                    onLongClick = onPreview,
                    modifier = Modifier.fillMaxWidth().size(110.dp),
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .padding(4.dp)
                        .size(20.dp)
                        .align(Alignment.TopEnd)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                }
            }
        }
        Text(
            node.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
