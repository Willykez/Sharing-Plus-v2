@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import android.media.RingtoneManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.willyshare.willykez.core.FileProgressItem
import com.willyshare.willykez.core.FileTransferStatus
import com.willyshare.willykez.core.SessionPhase
import com.willyshare.willykez.core.TransferDirection
import com.willyshare.willykez.core.etaSeconds
import com.willyshare.willykez.core.formatBytes
import com.willyshare.willykez.core.formatDuration
import com.willyshare.willykez.core.formatSpeed
import com.willyshare.willykez.core.formatSpeedMbNumber
import com.willyshare.willykez.core.shortSessionId
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.InlineActionBanner
import com.willyshare.willykez.ui.components.LiveConnectionCard
import com.willyshare.willykez.ui.components.MetricChip
import com.willyshare.willykez.ui.components.SectionLabel
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.SpeedSparkline
import com.willyshare.willykez.ui.components.StatusPill
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.ui.theme.ReadoutStyle

@Composable
fun TransferringScreen(
    viewModel: PulseViewModel,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val session by viewModel.session.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()
    val renamedNotice by viewModel.renamedFileNotice.collectAsState()
    val currentIsPull by viewModel.currentSessionIsPull.collectAsState()
    val progress = session.progress
    val diagnostics = session.diagnostics

    var showDiagnostics by remember { mutableStateOf(false) }
    var playedCompletionFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(session.phase) {
        if (session.phase == SessionPhase.COMPLETED && !playedCompletionFeedback) {
            playedCompletionFeedback = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(context, uri)?.play()
            }
        }
    }

    val accent = when (session.phase) {
        SessionPhase.COMPLETED -> BeaconColors.success
        SessionPhase.FAILED -> BeaconColors.danger
        SessionPhase.RECONNECTING -> BeaconColors.peerDevice
        SessionPhase.VERIFYING -> BeaconColors.verify
        SessionPhase.CANCELLED -> BeaconColors.linkIdle
        else -> BeaconColors.thisDevice
    }

    val screenTitle = when (session.phase) {
        SessionPhase.COMPLETED -> "Transfer verified"
        SessionPhase.FAILED -> "Transfer interrupted"
        SessionPhase.CANCELLED -> "Transfer cancelled"
        SessionPhase.RECONNECTING -> "Reconnecting session…"
        SessionPhase.VERIFYING -> "Verifying integrity…"
        else -> if (session.direction == TransferDirection.RECEIVE) "Receiving files" else "Sending files"
    }

    val eta = etaSeconds(progress.overallBytes, progress.overallTotal, progress.overallSpeed)

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            title = { Text(screenTitle, style = MaterialTheme.typography.titleLarge) },
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Live connection bridge
            item {
                LiveConnectionCard(
                    phase = session.phase,
                    thisLabel = thisDeviceName,
                    peerLabel = session.peerName ?: "Nearby device",
                    transport = session.transport,
                    direction = session.direction,
                    subtitle = session.statusMessage ?: diagnostics.lastEventMessage,
                    sessionBadge = shortSessionId(session.sessionId),
                )
            }

            // Renamed file collision notice
            if (!renamedNotice.isNullOrBlank()) {
                item {
                    InlineActionBanner(
                        message = renamedNotice.orEmpty(),
                        actionLabel = "Dismiss",
                        icon = Icons.Filled.Shield,
                        tint = BeaconColors.verify,
                        onAction = { viewModel.renamedFileNotice.value = null },
                    )
                }
            }

            // Throughput Hero Telemetry Card
            item {
                SparkCard(borderColor = accent.copy(alpha = 0.30f)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = formatSpeedMbNumber(progress.overallSpeed),
                                    style = ReadoutStyle.copy(fontSize = 42.sp, lineHeight = 44.sp),
                                    color = accent,
                                )
                                Text(
                                    text = "MB/s",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 7.dp),
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${progress.percent}%",
                                    style = ReadoutStyle.copy(fontSize = 24.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${formatBytes(progress.overallBytes)} / ${formatBytes(progress.overallTotal)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progress.fraction },
                            color = accent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                        )

                        if (progress.speedSamples.isNotEmpty() || session.isActiveTransfer) {
                            SpeedSparkline(
                                samplesMbPerSec = progress.speedSamples,
                                lineColor = accent,
                                modifier = Modifier.fillMaxWidth().height(64.dp),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MetricChip(
                                label = "Peak",
                                value = formatSpeed(progress.peakSpeed),
                                accent = BeaconColors.peerDevice,
                                modifier = Modifier.weight(1f),
                            )
                            MetricChip(
                                label = if (session.isTerminal) "Elapsed" else "ETA",
                                value = when {
                                    session.isTerminal -> formatDuration(progress.elapsedSeconds).ifBlank { "—" }
                                    eta != null && eta > 0 -> formatDuration(eta)
                                    else -> "Calculating"
                                },
                                accent = BeaconColors.thisDevice,
                                modifier = Modifier.weight(1f),
                            )
                            MetricChip(
                                label = "Verified",
                                value = "${progress.verifiedCount}/${progress.files.size}",
                                accent = BeaconColors.verify,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        if (progress.activeAttempt > 1 || progress.resumedFilesCount > 0) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (progress.activeAttempt > 1) {
                                    StatusPill(
                                        label = "Attempt ${progress.activeAttempt}/${progress.maxAttempts}",
                                        color = BeaconColors.peerDevice,
                                        icon = Icons.Filled.Refresh,
                                    )
                                }
                                if (progress.resumedFilesCount > 0) {
                                    StatusPill(
                                        label = "${progress.resumedFilesCount} resumed",
                                        color = BeaconColors.verify,
                                        icon = Icons.Filled.Restore,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Expandable Connection Diagnostics Card
            item {
                SparkCard {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showDiagnostics = !showDiagnostics }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("transfer_diagnostics_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.Speed, contentDescription = null, tint = BeaconColors.verify, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("Connection diagnostics", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Session #${shortSessionId(session.sessionId)} · ${diagnostics.activeStreams} stream(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Icon(
                                if (showDiagnostics) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (showDiagnostics) "Hide diagnostics" else "Show diagnostics",
                            )
                        }

                        AnimatedVisibility(
                            visible = showDiagnostics,
                            enter = expandVertically(),
                            exit = shrinkVertically(),
                        ) {
                            Column(
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                                DiagRow("Session ID", shortSessionId(session.sessionId))
                                DiagRow("Transport", session.transport.label)
                                DiagRow("Peer address", diagnostics.peerAddress.ifBlank { session.peerIp ?: "—" })
                                DiagRow("Active streams", "${diagnostics.activeStreams}")
                                DiagRow("Retries used", "${diagnostics.retryCount}")
                                DiagRow("CRC32 integrity", if (diagnostics.checksumEnabled) "Enabled" else "Off")
                                DiagRow("Auto-resume", if (diagnostics.autoResumeEnabled) "Enabled" else "Off")
                                DiagRow(
                                    "P2P role",
                                    when (diagnostics.p2pGroupOwner) {
                                        true -> "Group owner (host)"
                                        false -> "Client"
                                        null -> "Direct / LAN"
                                    },
                                )
                                DiagRow("Last event", diagnostics.lastEventMessage)
                            }
                        }
                    }
                }
            }

            // Per-file Queue
            if (progress.files.isNotEmpty()) {
                item {
                    SectionLabel(
                        text = "Files in session",
                        trailing = {
                            Text(
                                "${progress.completedFileCount}/${progress.files.size} done",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                    )
                }
                items(progress.files, key = { it.key }) { file ->
                    FileTransferRow(file = file)
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }

        // Bottom Controls Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when {
                    session.isActiveTransfer -> {
                        OutlinedButton(
                            onClick = { viewModel.cancelTransferSession() },
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("transfer_cancel_button"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BeaconColors.danger),
                            border = BorderStroke(1.dp, BeaconColors.danger.copy(alpha = 0.5f)),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Cancel transfer")
                        }
                    }
                    (session.phase == SessionPhase.FAILED || session.phase == SessionPhase.CANCELLED) && session.canRetry -> {
                        FilledTonalButton(
                            onClick = onDone,
                            modifier = Modifier.weight(1f).height(52.dp).testTag("transfer_close_button"),
                        ) {
                            Text("Close")
                        }
                        Button(
                            onClick = {
                                playedCompletionFeedback = false
                                if (currentIsPull) viewModel.startPullSession()
                                else viewModel.startTransferSession()
                            },
                            modifier = Modifier.weight(1.4f).height(52.dp).testTag("transfer_retry_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BeaconColors.peerDevice,
                                contentColor = Color(0xFF2B1800),
                            ),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Retry & resume")
                        }
                    }
                    else -> {
                        Button(
                            onClick = onDone,
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("transfer_done_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (session.phase == SessionPhase.COMPLETED) BeaconColors.success else BeaconColors.thisDevice,
                                contentColor = Color(0xFF06201D),
                            ),
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Done")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = ReadoutStyle.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FileTransferRow(file: FileProgressItem) {
    val fraction = if (file.totalBytes > 0L) (file.transferredBytes.toFloat() / file.totalBytes).coerceIn(0f, 1f) else 0f
    val statusColor = when (file.status) {
        FileTransferStatus.VERIFIED -> BeaconColors.success
        FileTransferStatus.VERIFYING -> BeaconColors.verify
        FileTransferStatus.RESUMING -> BeaconColors.peerDevice
        FileTransferStatus.FAILED -> BeaconColors.danger
        FileTransferStatus.CANCELLED -> BeaconColors.linkIdle
        FileTransferStatus.TRANSFERRING -> BeaconColors.thisDevice
        FileTransferStatus.QUEUED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when (file.status) {
        FileTransferStatus.QUEUED -> "Queued"
        FileTransferStatus.RESUMING -> "Resuming from ${formatBytes(file.resumedFromBytes)}"
        FileTransferStatus.TRANSFERRING -> "${(fraction * 100).toInt()}%"
        FileTransferStatus.VERIFYING -> "Verifying CRC32"
        FileTransferStatus.VERIFIED -> "Verified"
        FileTransferStatus.FAILED -> file.error ?: "Failed"
        FileTransferStatus.CANCELLED -> "Cancelled"
    }

    SparkCard {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier.size(38.dp).background(statusColor.copy(alpha = 0.14f), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    when (file.status) {
                        FileTransferStatus.VERIFIED -> Icon(Icons.Filled.VerifiedUser, contentDescription = "Verified", tint = statusColor, modifier = Modifier.size(20.dp))
                        FileTransferStatus.FAILED -> Icon(Icons.Filled.ErrorOutline, contentDescription = "Failed", tint = statusColor, modifier = Modifier.size(20.dp))
                        FileTransferStatus.CANCELLED -> Icon(Icons.Filled.Cancel, contentDescription = "Cancelled", tint = statusColor, modifier = Modifier.size(20.dp))
                        FileTransferStatus.TRANSFERRING, FileTransferStatus.VERIFYING, FileTransferStatus.RESUMING ->
                            CircularProgressIndicator(
                                progress = { if (file.status == FileTransferStatus.VERIFYING) 1f else fraction },
                                color = statusColor,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        FileTransferStatus.QUEUED -> Box(modifier = Modifier.size(8.dp).background(statusColor.copy(alpha = 0.6f), CircleShape))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${formatBytes(file.transferredBytes)} / ${formatBytes(file.totalBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(label = statusLabel, color = statusColor)
            }
            if (file.status == FileTransferStatus.TRANSFERRING || file.status == FileTransferStatus.RESUMING) {
                LinearProgressIndicator(
                    progress = { fraction },
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                )
            }
        }
    }
}
