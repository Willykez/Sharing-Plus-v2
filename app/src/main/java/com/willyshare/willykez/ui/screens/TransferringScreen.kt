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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import com.willyshare.willykez.net.FileProgressItem
import com.willyshare.willykez.ui.LinkState
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.FlowDirection
import com.willyshare.willykez.ui.components.SignalLinkWithLabels
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.etaSeconds
import com.willyshare.willykez.ui.components.formatBytes
import com.willyshare.willykez.ui.components.formatDuration
import com.willyshare.willykez.ui.components.formatSpeed

@Composable
fun TransferringScreen(viewModel: PulseViewModel, onDone: () -> Unit) {
    val linkState by viewModel.linkState.collectAsState()
    val targetName by viewModel.targetName.collectAsState()
    val sendProgress by viewModel.sendProgress.collectAsState()
    val receiveProgress by viewModel.receiveProgress.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()
    // Set once, the instant startPullSession()/startTransferSession() is called - not inferred
    // after the fact from which progress flow happens to have a non-zero total yet. Both can
    // legitimately still read zero for a moment right after the handshake completes, before the
    // first byte count arrives, which made the old heuristic momentarily pick the wrong one.
    val isPull by viewModel.currentSessionIsPull.collectAsState()

    val progress = if (isPull) receiveProgress else sendProgress
    val direction = if (isPull) FlowDirection.FROM_PEER else FlowDirection.TO_PEER
    val done = progress.isComplete && progress.error == null
    val failed = progress.error != null
    val active = !done && !failed
    val filesDone = progress.files.count { it.isComplete }
    val filesTotal = progress.files.size
    val eta = etaSeconds(progress.overallBytes, progress.overallTotal, progress.overallSpeed)
    val overallPercent = if (progress.overallTotal > 0) {
        ((progress.overallBytes.toFloat() / progress.overallTotal) * 100).toInt().coerceIn(0, 100)
    } else 0

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text(
            when {
                done -> "Done"
                progress.error == "Cancelled" -> "Cancelled"
                failed -> "Transfer failed"
                progress.isConnecting -> "Connecting\u2026"
                else -> if (isPull) "Receiving" else "Sending"
            },
            style = MaterialTheme.typography.headlineMedium,
        )
        // "3 of 12 files" - the thing people actually glance at to gauge how much is left,
        // distinct from the byte-level progress bar below it which reads less intuitively at
        // a glance ("840 MB of 2.1 GB" says less at a glance than "3 of 12 files").
        if (filesTotal > 0 && active) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "$filesDone of $filesTotal files",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (progress.overallTotal > 0) {
                    Text(
                        "$overallPercent%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        SparkCard {
            Column(modifier = Modifier.padding(20.dp)) {
                SignalLinkWithLabels(
                    state = if (done || failed) LinkState.CONNECTED else LinkState.TRANSFERRING,
                    peerLabel = targetName ?: "Nearby device",
                    thisLabel = thisDeviceName,
                    direction = direction,
                    caption = when {
                        failed -> progress.error
                        done -> "Transfer complete"
                        progress.overallTotal > 0 -> buildString {
                            append(formatSpeed(progress.overallSpeed))
                            eta?.let { append(" \u00b7 ") ; append(formatDuration(it)); append(" left") }
                        }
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
                        "${formatBytes(progress.overallBytes)} of ${formatBytes(progress.overallTotal)} \u00b7 $overallPercent%",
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

        when {
            active -> OutlinedButton(
                onClick = { viewModel.cancelTransferSession() },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Cancel") }
            else -> Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        }
    }
}

@Composable
private fun FileProgressRow(file: FileProgressItem) {
    val filePercent = if (file.totalBytes > 0) {
        ((file.transferredBytes.toFloat() / file.totalBytes) * 100).toInt().coerceIn(0, 100)
    } else 0

    SparkCard {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        file.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!file.isComplete) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "$filePercent%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!file.isComplete) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { if (file.totalBytes > 0) (file.transferredBytes.toFloat() / file.totalBytes).coerceIn(0f, 1f) else 0f },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${formatBytes(file.transferredBytes)} of ${formatBytes(file.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (file.isComplete) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Done", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
