@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.EmptyState
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.formatBytes

@Composable
fun BrowseScreen(viewModel: PulseViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val pathStack by viewModel.browsePathStack.collectAsState()
    val entries by viewModel.browseEntries.collectAsState()
    val loading by viewModel.browseLoading.collectAsState()
    val selectedFiles by viewModel.browseSelectedFiles.collectAsState()
    val selectedFolders by viewModel.browseSelectedFolders.collectAsState()
    val summary by viewModel.browseSelectionSummary.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        // Internal storage's real path ends in ".../0" (the Android user-profile id) - falling
        // back to the raw last path segment for a breadcrumb label would show a bare "0"
        // instead of "Internal storage", so the top-level segment always prefers the matching
        // StorageRoot's human label.
        fun labelFor(index: Int): String {
            val seg = pathStack[index]
            if (index == 0) {
                viewModel.storageRoots.firstOrNull { it.path == seg }?.let { return it.label }
            }
            return seg.substringAfterLast('/').ifBlank { "Storage" }
        }

        TopAppBar(
            title = { Text(if (pathStack.isEmpty()) "Browse" else labelFor(pathStack.lastIndex)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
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

        Column(modifier = Modifier.weight(1f)) {
            when {
                loading -> androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                else -> LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    items(entries, key = { it.path }) { node ->
                        val isSelected = if (node.isDirectory) node.path in selectedFolders else node.path in selectedFiles
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = {
                                if (node.isDirectory) viewModel.toggleBrowseFolder(node.path) else viewModel.toggleBrowseFile(node.path)
                            }) {
                                Icon(
                                    if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = "Select",
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 6.dp)
                                    .clickable(enabled = node.isDirectory) { viewModel.browseInto(node) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (node.isDirectory) Icons.Filled.Folder else Icons.Filled.InsertDriveFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.size(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(node.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (!node.isDirectory) {
                                        Text(formatBytes(node.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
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
