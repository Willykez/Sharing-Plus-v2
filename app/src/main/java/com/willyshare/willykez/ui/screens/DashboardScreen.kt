@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.ui.LinkState
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.EmptyState
import com.willyshare.willykez.ui.components.FileThumbnail
import com.willyshare.willykez.ui.components.SectionLabel
import com.willyshare.willykez.ui.components.SignalLinkWithLabels
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.formatBytes

@Composable
fun DashboardScreen(viewModel: PulseViewModel, onSend: () -> Unit, onReceive: () -> Unit) {
    val linkState by viewModel.linkState.collectAsState()
    val targetName by viewModel.targetName.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()
    val transfers by viewModel.transfers.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column {
                Text("Sharing Plus", style = MaterialTheme.typography.headlineLarge)
                Text(thisDeviceName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        item {
            SparkCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SignalLinkWithLabels(
                        state = linkState,
                        peerLabel = targetName ?: if (linkState == LinkState.IDLE) "No link yet" else "Nearby device",
                        thisLabel = thisDeviceName,
                        caption = when (linkState) {
                            LinkState.IDLE -> "Tap Send or Receive to find a nearby device"
                            LinkState.RESOLVING -> "Found a device, identifying\u2026"
                            LinkState.CONNECTED -> "Linked - ready to transfer"
                            LinkState.TRANSFERRING -> "Transfer in progress\u2026"
                        },
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onSend,
                    modifier = Modifier.weight(1f).height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Send")
                    }
                }
                OutlinedButton(onClick = onReceive, modifier = Modifier.weight(1f).height(56.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Receive")
                    }
                }
            }
        }

        item { SectionLabel("Recent activity") }

        if (transfers.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Filled.History,
                    title = "Nothing yet",
                    body = "Files you send or receive will show up here.",
                )
            }
        } else {
            items(transfers.take(5), key = { it.id }) { t ->
                SparkCard {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        FileThumbnail(
                            source = t.savedPath ?: t.sourceUri,
                            category = t.category,
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${if (t.isSend) "Sent to" else "Received from"} ${t.deviceName} \u00b7 ${formatBytes(t.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
