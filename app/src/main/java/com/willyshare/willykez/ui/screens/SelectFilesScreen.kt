@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.willyshare.willykez.data.FileItemEntity
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.EmptyState
import com.willyshare.willykez.ui.components.FilePreviewOverlay
import com.willyshare.willykez.ui.components.FileThumbnail
import com.willyshare.willykez.ui.components.formatBytes
import com.willyshare.willykez.ui.mediaPermissions

private val categories = listOf("Photos", "Videos", "Audio", "Documents", "Apps")

private enum class SortOption(val label: String) {
    NAME_ASC("Name"),
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    LARGEST("Largest first"),
    SMALLEST("Smallest first"),
}

private enum class ViewMode { GRID, LIST }

private fun List<FileItemEntity>.sortedFor(option: SortOption): List<FileItemEntity> = when (option) {
    SortOption.NAME_ASC -> sortedBy { it.name.lowercase() }
    SortOption.NEWEST -> sortedByDescending { it.dateModifiedMs }
    SortOption.OLDEST -> sortedBy { it.dateModifiedMs }
    SortOption.LARGEST -> sortedByDescending { it.sizeBytes }
    SortOption.SMALLEST -> sortedBy { it.sizeBytes }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun SelectFilesScreen(viewModel: PulseViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val allFiles by viewModel.allFiles.collectAsState()
    val selectedTab by viewModel.selectedCategoryTab.collectAsState()
    val isLoading by viewModel.isLoadingFiles.collectAsState()
    val isLoadingApps by viewModel.isLoadingApps.collectAsState()

    var previewItem by remember { mutableStateOf<FileItemEntity?>(null) }
    var sortOption by remember { mutableStateOf(SortOption.NEWEST) }
    var viewMode by remember { mutableStateOf(ViewMode.GRID) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val permState = rememberMultiplePermissionsState(mediaPermissions)
    LaunchedEffect(permState.allPermissionsGranted) {
        if (permState.allPermissionsGranted) viewModel.loadDeviceFiles()
    }
    LaunchedEffect(Unit) { if (!permState.allPermissionsGranted) permState.launchMultiplePermissionRequest() }

    val itemsInTab = allFiles.filter { it.category.equals(selectedTab, ignoreCase = true) }
        .filter { searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true) }
        .sortedFor(sortOption)
    val allSelectedInTab = itemsInTab.isNotEmpty() && itemsInTab.all { it.isSelected }
    val selectedCount = allFiles.count { it.isSelected }
    val selectedBytes = allFiles.filter { it.isSelected }.sumOf { it.sizeBytes }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Select files") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            actions = {
                IconButton(onClick = {
                    showSearch = !showSearch
                    if (!showSearch) searchQuery = ""
                }) {
                    Icon(if (showSearch) Icons.Filled.Close else Icons.Filled.Search, contentDescription = "Search")
                }
                IconButton(
                    onClick = { viewModel.setCategorySelection(selectedTab, !allSelectedInTab) },
                    enabled = itemsInTab.isNotEmpty(),
                ) {
                    Icon(
                        if (allSelectedInTab) Icons.Filled.RemoveDone else Icons.Filled.DoneAll,
                        contentDescription = if (allSelectedInTab) "Select none" else "Select all",
                    )
                }
                IconButton(onClick = { viewMode = if (viewMode == ViewMode.GRID) ViewMode.LIST else ViewMode.GRID }) {
                    Icon(
                        if (viewMode == ViewMode.GRID) Icons.Filled.ViewList else Icons.Filled.GridView,
                        contentDescription = "Toggle view",
                    )
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.Filled.Sort, contentDescription = "Sort")
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        SortOption.entries.forEach { option ->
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
            },
        )

        if (showSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search $selectedTab") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                } else null,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedTab == cat,
                    onClick = { viewModel.selectedCategoryTab.value = cat },
                    label = { Text(cat) },
                    trailingIcon = if (cat == "Apps" && isLoadingApps) {
                        { CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp) }
                    } else null,
                )
            }
        }

        previewItem?.let { item ->
            FilePreviewOverlay(
                source = item.uri, category = item.category, name = item.name,
                onDismiss = { previewItem = null },
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                itemsInTab.isEmpty() -> EmptyState(
                    icon = Icons.Filled.Apps,
                    title = "Nothing here",
                    body = if (!permState.allPermissionsGranted) "Grant access to see your $selectedTab" else "No $selectedTab found on this device.",
                )
                viewMode == ViewMode.GRID -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(itemsInTab, key = { it.id }) { file ->
                        FileGridCell(
                            file = file,
                            onToggle = { viewModel.toggleFileSelection(file.id, file.isSelected) },
                            onPreview = { previewItem = file },
                        )
                    }
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(itemsInTab, key = { it.id }) { file ->
                        FileListRow(
                            file = file,
                            onToggle = { viewModel.toggleFileSelection(file.id, file.isSelected) },
                            onPreview = { previewItem = file },
                        )
                    }
                }
            }
        }

        if (selectedCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("$selectedCount selected \u00b7 ${formatBytes(selectedBytes)}", style = MaterialTheme.typography.bodyMedium)
                Row {
                    Button(onClick = { viewModel.clearSelections() }) { Text("Clear") }
                    androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                    Button(onClick = onNext) { Text("Done") }
                }
            }
        }
    }
}

@Composable
private fun FileGridCell(file: FileItemEntity, onToggle: () -> Unit, onPreview: () -> Unit) {
    Column {
        Box {
            FileThumbnail(
                source = file.displaySource(),
                category = file.category,
                selected = file.isSelected,
                onClick = onToggle,
                onLongClick = onPreview,
                modifier = Modifier.fillMaxWidth().size(110.dp),
            )
            if (file.isSelected) {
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
            file.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun FileListRow(file: FileItemEntity, onToggle: () -> Unit, onPreview: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FileThumbnail(
            source = file.displaySource(),
            category = file.category,
            selected = file.isSelected,
            onClick = onToggle,
            onLongClick = onPreview,
            modifier = Modifier.size(48.dp),
        )
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
            Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            Text(formatBytes(file.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(
                    if (file.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (file.isSelected) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
            }
        }
    }
}
