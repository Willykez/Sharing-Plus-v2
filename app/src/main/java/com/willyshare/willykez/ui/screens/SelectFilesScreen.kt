@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.EmptyState
import com.willyshare.willykez.ui.components.FilePreviewOverlay
import com.willyshare.willykez.ui.components.FileThumbnail
import com.willyshare.willykez.ui.components.formatBytes
import com.willyshare.willykez.ui.mediaPermissions

private val categories = listOf("Photos", "Videos", "Audio", "Documents", "Apps")

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun SelectFilesScreen(viewModel: PulseViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val allFiles by viewModel.allFiles.collectAsState()
    val selectedTab by viewModel.selectedCategoryTab.collectAsState()
    val isLoading by viewModel.isLoadingFiles.collectAsState()
    val isLoadingApps by viewModel.isLoadingApps.collectAsState()

    var previewItem by remember { mutableStateOf<com.willyshare.willykez.data.FileItemEntity?>(null) }

    val permState = rememberMultiplePermissionsState(mediaPermissions)
    LaunchedEffect(permState.allPermissionsGranted) {
        if (permState.allPermissionsGranted) viewModel.loadDeviceFiles()
    }
    LaunchedEffect(Unit) { if (!permState.allPermissionsGranted) permState.launchMultiplePermissionRequest() }

    val itemsInTab = allFiles.filter { it.category.equals(selectedTab, ignoreCase = true) }
    val selectedCount = allFiles.count { it.isSelected }
    val selectedBytes = allFiles.filter { it.isSelected }.sumOf { it.sizeBytes }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Select files") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
        )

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
                else -> LazyVerticalGrid(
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
private fun FileGridCell(
    file: com.willyshare.willykez.data.FileItemEntity,
    onToggle: () -> Unit,
    onPreview: () -> Unit,
) {
    Box {
        FileThumbnail(
            source = file.uri,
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
                    .background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
            }
        }
    }
}
