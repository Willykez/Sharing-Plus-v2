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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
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
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.willyshare.willykez.core.formatBytes
import com.willyshare.willykez.data.FileItemEntity
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.EmptyState
import com.willyshare.willykez.ui.components.FilePreviewOverlay
import com.willyshare.willykez.ui.components.FileThumbnail
import com.willyshare.willykez.ui.components.InlineActionBanner
import com.willyshare.willykez.ui.components.iconForCategory
import com.willyshare.willykez.ui.mediaPermissions
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.util.FileOpener

private enum class FileSort(val label: String) {
    NEWEST("Newest first"),
    NAME("Name (A–Z)"),
    SIZE("Largest first"),
}

private val CATEGORIES = listOf("Photos", "Videos", "Audio", "Documents", "Apps")

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun SelectFilesScreen(
    viewModel: PulseViewModel,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onBrowseFolders: () -> Unit = {},
) {
    val context = LocalContext.current
    val allFiles by viewModel.allFiles.collectAsState()
    val isLoadingFiles by viewModel.isLoadingFiles.collectAsState()
    val isLoadingApps by viewModel.isLoadingApps.collectAsState()
    val selectedCategory by viewModel.selectedCategoryTab.collectAsState()
    val cart by viewModel.pendingCartSummary.collectAsState()
    val mediaPerms = rememberMultiplePermissionsState(mediaPermissions)

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(FileSort.NEWEST) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var gridView by remember { mutableStateOf(true) }
    var previewItem by remember { mutableStateOf<FileItemEntity?>(null) }

    LaunchedEffect(mediaPerms.allPermissionsGranted) {
        if (mediaPerms.allPermissionsGranted) viewModel.loadDeviceFiles()
    }

    val countsByCategory by remember(allFiles) {
        derivedStateOf { allFiles.groupingBy { it.category }.eachCount() }
    }

    val filteredFiles by remember(allFiles, selectedCategory, searchQuery, sortMode) {
        derivedStateOf {
            val base = allFiles.filter { item ->
                item.category.equals(selectedCategory, ignoreCase = true) &&
                    (searchQuery.isBlank() || item.name.contains(searchQuery.trim(), ignoreCase = true))
            }
            when (sortMode) {
                FileSort.NEWEST -> base.sortedByDescending { it.dateModifiedMs }
                FileSort.NAME -> base.sortedBy { it.name.lowercase() }
                FileSort.SIZE -> base.sortedByDescending { it.sizeBytes }
            }
        }
    }

    val isVisualCategory = selectedCategory == "Photos" || selectedCategory == "Videos" || selectedCategory == "Apps"

    previewItem?.let { item ->
        FilePreviewOverlay(
            source = item.displaySource() ?: item.uri,
            category = item.category,
            name = item.name,
            onDismiss = { previewItem = null },
            onOpenWith = { FileOpener.open(context, item.uri, item.name) },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            title = { Text(if (showBackButton) "Select files" else "Files", style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                if (showBackButton) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("files_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            },
            actions = {
                IconButton(
                    onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                    },
                    modifier = Modifier.testTag("files_search_toggle"),
                ) {
                    Icon(if (searchOpen) Icons.Filled.Close else Icons.Filled.Search, contentDescription = "Search files")
                }
                IconButton(onClick = onBrowseFolders, modifier = Modifier.testTag("files_browse_folders_button")) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = "Browse folders")
                }
                Box {
                    IconButton(onClick = { sortMenuOpen = true }, modifier = Modifier.testTag("files_sort_button")) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort files")
                    }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        FileSort.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                trailingIcon = if (sortMode == option) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                } else null,
                                onClick = {
                                    sortMode = option
                                    sortMenuOpen = false
                                },
                            )
                        }
                    }
                }
                IconButton(onClick = { gridView = !gridView }, modifier = Modifier.testTag("files_view_toggle")) {
                    Icon(
                        if (gridView) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                        contentDescription = if (gridView) "List view" else "Grid view",
                    )
                }
            },
        )

        AnimatedVisibility(visible = searchOpen) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search $selectedCategory…") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).testTag("files_search_input"),
            )
        }

        if (!mediaPerms.allPermissionsGranted) {
            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                InlineActionBanner(
                    message = "Grant media access to browse photos, videos, and audio.",
                    actionLabel = "Allow",
                    tint = BeaconColors.thisDevice,
                    onAction = { mediaPerms.launchMultiplePermissionRequest() },
                )
            }
        }

        // Category Filter Chips with counts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CATEGORIES.forEach { category ->
                val count = countsByCategory[category] ?: 0
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { viewModel.selectedCategoryTab.value = category },
                    label = {
                        Text(if (count > 0) "$category ($count)" else category)
                    },
                    leadingIcon = {
                        Icon(iconForCategory(category), contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("files_category_${category.lowercase()}"),
                )
            }
        }

        // Quick Select All / Clear Row
        if (filteredFiles.isNotEmpty()) {
            val allSelectedInCat = filteredFiles.all { it.isSelected }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${filteredFiles.size} item(s) · hold to preview",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = { viewModel.setCategorySelection(selectedCategory, !allSelectedInCat) },
                    modifier = Modifier.testTag("files_select_all_button"),
                ) {
                    Text(if (allSelectedInCat) "Deselect all" else "Select all")
                }
            }
        }

        // Content area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val busy = (isLoadingFiles && selectedCategory != "Apps") || (isLoadingApps && selectedCategory == "Apps")
            when {
                busy && filteredFiles.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = BeaconColors.thisDevice)
                        Text("Scanning $selectedCategory…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                filteredFiles.isEmpty() -> {
                    EmptyState(
                        title = "No $selectedCategory found",
                        body = if (searchQuery.isNotBlank()) "Try a different search term."
                        else "Try browsing storage folders directly for documents, APKs, or downloads.",
                        icon = iconForCategory(selectedCategory),
                        action = {
                            Button(onClick = onBrowseFolders, modifier = Modifier.testTag("files_empty_browse_button")) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Browse folders")
                            }
                        },
                    )
                }
                gridView && isVisualCategory -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 108.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filteredFiles, key = { it.id }) { file ->
                            GridFileTile(
                                file = file,
                                onToggle = { viewModel.toggleFileSelection(file.id, file.isSelected) },
                                onPreview = { previewItem = file },
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filteredFiles, key = { it.id }) { file ->
                            ListFileRow(
                                file = file,
                                onToggle = { viewModel.toggleFileSelection(file.id, file.isSelected) },
                                onPreview = { previewItem = file },
                            )
                        }
                    }
                }
            }
        }

        // Sticky Selection Queue Bar
        AnimatedVisibility(visible = cart.count > 0) {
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
                        Text(
                            "${cart.count} selected",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            formatBytes(cart.totalBytes),
                            style = MaterialTheme.typography.bodySmall,
                            color = BeaconColors.thisDevice,
                        )
                    }
                    TextButton(
                        onClick = { viewModel.clearAllPendingCart() },
                        modifier = Modifier.testTag("files_clear_queue_button"),
                    ) {
                        Text("Clear")
                    }
                    Button(
                        onClick = onNext,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BeaconColors.thisDevice,
                            contentColor = Color(0xFF06201D),
                        ),
                        modifier = Modifier.height(48.dp).testTag("files_send_queue_button"),
                    ) {
                        Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (showBackButton) "Done" else "Send")
                    }
                }
            }
        }
    }
}

@Composable
private fun GridFileTile(
    file: FileItemEntity,
    onToggle: () -> Unit,
    onPreview: () -> Unit,
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .combinedClickable(onClick = onToggle, onLongClick = onPreview),
    ) {
        FileThumbnail(
            source = file.displaySource(),
            category = file.category,
            selected = file.isSelected,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(24.dp)
                .background(
                    if (file.isSelected) BeaconColors.thisDevice else Color.Black.copy(alpha = 0.45f),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (file.isSelected) {
                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color(0xFF06201D), modifier = Modifier.size(15.dp))
            }
        }
        if (file.category == "Apps") {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.56f))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Text(file.name, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ListFileRow(
    file: FileItemEntity,
    onToggle: () -> Unit,
    onPreview: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onToggle, onLongClick = onPreview),
        shape = RoundedCornerShape(16.dp),
        color = if (file.isSelected) BeaconColors.thisDevice.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (file.isSelected) BeaconColors.thisDevice.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FileThumbnail(
                source = file.displaySource(),
                category = file.category,
                selected = file.isSelected,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(11.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatBytes(file.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(
                        if (file.isSelected) BeaconColors.thisDevice else MaterialTheme.colorScheme.surfaceContainerHighest,
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (file.isSelected) {
                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color(0xFF06201D), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
