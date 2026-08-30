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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.ui.LinkState
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.SignalLinkWithLabels
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.formatBytes
import com.willyshare.willykez.ui.components.formatSpeed

@Composable
fun ReceiveScreen(viewModel: PulseViewModel, onBack: () -> Unit, onSendToConnectedPeer: () -> Unit) {
    val linkState by viewModel.linkState.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val senderConnected by viewModel.senderConnected.collectAsState()
    val connectedPeerIp by viewModel.connectedPeerIp.collectAsState()
    val progress by viewModel.receiveProgress.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()

    var showMyQr by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Receive") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
        )

        if (showMyQr) {
            MyQrBottomSheet(viewModel = viewModel, onDismiss = { showMyQr = false })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SparkCard {
                    Column(modifier = Modifier.padding(20.dp)) {
                        SignalLinkWithLabels(
                            state = linkState,
                            peerLabel = if (senderConnected || linkState == LinkState.TRANSFERRING) "Nearby device" else "Waiting\u2026",
                            thisLabel = thisDeviceName,
                            caption = when {
                                linkState == LinkState.TRANSFERRING -> "Receiving\u2026 ${formatSpeed(progress.overallSpeed)}"
                                senderConnected -> "Connected - waiting for files"
                                isListening -> "Ready to receive - keep this open"
                                else -> "Starting\u2026"
                            },
                        )
                        if (linkState == LinkState.TRANSFERRING && progress.overallTotal > 0) {
                            Spacer(Modifier.height(16.dp))
                            LinearProgressIndicator(
                                progress = { (progress.overallBytes.toFloat() / progress.overallTotal).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${formatBytes(progress.overallBytes)} of ${formatBytes(progress.overallTotal)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                SparkCard(onClick = { showMyQr = true }) {
                    Row(modifier = Modifier.padding(20.dp)) {
                        Icon(Icons.Filled.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Show my code", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Let another device scan to pull your queued files",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (connectedPeerIp != null) {
                item {
                    Button(onClick = onSendToConnectedPeer, modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Send files to them too")
                        }
                    }
                }
            }
        }
    }
}
