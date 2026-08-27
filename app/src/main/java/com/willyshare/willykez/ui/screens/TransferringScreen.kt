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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.net.FileProgressItem
import com.willyshare.willykez.ui.LinkState
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.TargetSource
import com.willyshare.willykez.ui.components.FlowDirection
import com.willyshare.willykez.ui.components.SignalLinkWithLabels
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.formatBytes
import com.willyshare.willykez.ui.components.formatSpeed

@Composable
fun TransferringScreen(viewModel: PulseViewModel, onDone: () -> Unit) {
    val linkState by viewModel.linkState.collectAsState()
    val targetName by viewModel.targetName.collectAsState()
    val targetSource by viewModel.targetSource.collectAsState()
    val sendProgress by viewModel.sendProgress.collectAsState()
    val receiveProgress by viewModel.receiveProgress.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()

    // A pull session receives files even though this device initiated it - the meaningful
    // split for "which progress flow to read" is push-vs-pull, not who dialed out.
    val isPull = targetSource == TargetSource.QR_PAIR && receiveProgress.overallTotal > 0 && sendProgress.overallTotal == 0L
    val progress = if (isPull) receiveProgress else sendProgress
    val direction = if (isPull) FlowDirection.FROM_PEER else FlowDirection.TO_PEER
    val done = progress.isComplete && progress.error == null

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text(
            when {
                done -> "Done"
                progress.error != null -> "Transfer failed"
                progress.isConnecting -> "Connecting\u2026"
                else -> if (isPull) "Receiving" else "Sending"
            },
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(20.dp))

        SparkCard {
            Column(modifier = Modifier.padding(20.dp)) {
                SignalLinkWithLabels(
                    state = if (done || progress.error != null) LinkState.CONNECTED else LinkState.TRANSFERRING,
                    peerLabel = targetName ?: "Nearby device",
                    thisLabel = thisDeviceName,
                    direction = direction,
                    caption = when {
                        progress.error != null -> progress.error
                        done -> "Transfer complete"
                        progress.overallTotal > 0 -> formatSpeed(progress.overallSpeed)
                        else -> null
                    },
                )
                if (progress.overallTotal > 0) {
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

        Spacer(Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(progress.files, key = { it.key }) { file -> FileProgressRow(file) }
        }

        if (done || progress.error != null) {
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        }
    }
}

@Composable
private fun FileProgressRow(file: FileProgressItem) {
    SparkCard {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                if (!file.isComplete) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { if (file.totalBytes > 0) (file.transferredBytes.toFloat() / file.totalBytes).coerceIn(0f, 1f) else 0f },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                    )
                }
            }
            Spacer(Modifier.height(0.dp))
            if (file.isComplete) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Done", tint = MaterialTheme.colorScheme.primary)
            } else {
                Text(formatBytes(file.totalBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
