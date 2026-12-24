package com.willyshare.willykez.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.R
import com.willyshare.willykez.core.SessionPhase
import com.willyshare.willykez.core.formatBytes
import com.willyshare.willykez.core.shortSessionId
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.EmptyState
import com.willyshare.willykez.ui.components.FileThumbnail
import com.willyshare.willykez.ui.components.LiveConnectionCard
import com.willyshare.willykez.ui.components.MetricChip
import com.willyshare.willykez.ui.components.SectionLabel
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.StatusPill
import com.willyshare.willykez.ui.theme.BeaconColors

@Composable
fun DashboardScreen(
    viewModel: PulseViewModel,
    onSend: () -> Unit,
    onReceive: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTransferring: () -> Unit,
) {
    val session by viewModel.session.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()
    val transfers by viewModel.transfers.collectAsState()
    val hasPendingCart by viewModel.hasPendingCart.collectAsState()
    val cartSummary by viewModel.pendingCartSummary.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val highSpeed by viewModel.highSpeedMode.collectAsState()
    val verifyChecksum by viewModel.verifyChecksumEnabled.collectAsState()

    val sentBytes = remember(transfers) { transfers.filter { it.isSend }.sumOf { it.sizeBytes } }
    val recvBytes = remember(transfers) { transfers.filter { !it.isSend }.sumOf { it.sizeBytes } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sharing Plus", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        text = thisDeviceName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (verifyChecksum) {
                        StatusPill(label = "CRC32", color = BeaconColors.verify, icon = Icons.Filled.Shield)
                    }
                    StatusPill(
                        label = if (isListening) "Online" else "Starting",
                        color = if (isListening) BeaconColors.success else BeaconColors.peerDevice,
                        showDot = true,
                    )
                }
            }
        }

        item {
            LiveConnectionCard(
                phase = session.phase,
                thisLabel = thisDeviceName,
                peerLabel = session.peerName ?: if (session.phase == SessionPhase.IDLE) "Ready" else "Nearby device",
                transport = session.transport,
                direction = session.direction,
                sessionBadge = session.sessionId.takeIf { it.isNotBlank() }?.let(::shortSessionId),
                subtitle = session.statusMessage ?: when {
                    highSpeed && viewModel.isFastConnectSupported -> "5 GHz Direct ready · tap Send or Receive to connect"
                    else -> "Wi-Fi Direct ready · tap Send or Receive to connect"
                },
                onClick = {
                    when {
                        session.isActiveTransfer -> onOpenTransferring()
                        session.phase == SessionPhase.CONNECTED -> onSend()
                        else -> onReceive()
                    }
                },
            )
        }

        // Primary dual action tiles
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryActionTile(
                    title = "Send",
                    subtitle = if (hasPendingCart) "${cartSummary.count} queued" else "Pick & share",
                    icon = Icons.Filled.Upload,
                    accent = BeaconColors.thisDevice,
                    modifier = Modifier.weight(1f).testTag("home_send_button"),
                    onClick = onSend,
                )
                PrimaryActionTile(
                    title = "Receive",
                    subtitle = "QR & nearby",
                    icon = Icons.Filled.Download,
                    accent = BeaconColors.peerDevice,
                    modifier = Modifier.weight(1f).testTag("home_receive_button"),
                    onClick = onReceive,
                )
            }
        }

        // Queued cart shortcut banner
        if (hasPendingCart) {
            item {
                SparkCard(
                    onClick = onSend,
                    borderColor = BeaconColors.thisDevice.copy(alpha = 0.35f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(BeaconColors.thisDevice.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = BeaconColors.thisDevice)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${cartSummary.count} file${if (cartSummary.count == 1) "" else "s"} staged to send",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                formatBytes(cartSummary.totalBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = BeaconColors.thisDevice,
                            )
                        }
                        IconButton(onClick = { viewModel.clearAllPendingCart() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear queue", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Compact throughput & history metrics
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip(
                    label = "Sent",
                    value = formatBytes(sentBytes),
                    accent = BeaconColors.thisDevice,
                    modifier = Modifier.weight(1f),
                )
                MetricChip(
                    label = "Received",
                    value = formatBytes(recvBytes),
                    accent = BeaconColors.peerDevice,
                    modifier = Modifier.weight(1f),
                )
                MetricChip(
                    label = "Transfers",
                    value = "${transfers.size}",
                    accent = BeaconColors.verify,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Recent Activity header
        item {
            SectionLabel(
                text = "Recent activity",
                trailing = if (transfers.isNotEmpty()) {
                    {
                        TextButton(onClick = onOpenHistory) {
                            Text("See all", color = BeaconColors.thisDevice)
                        }
                    }
                } else null,
            )
        }

        if (transfers.isEmpty()) {
            item {
                SparkCard {
                    EmptyState(
                        illustrationRes = R.drawable.img_empty_history_1798146475526,
                        title = "No transfers yet",
                        body = "Stage files from the Files tab or tap Send to share over direct Wi-Fi.",
                        action = {
                            Surface(
                                onClick = onOpenFiles,
                                shape = CircleShape,
                                color = BeaconColors.thisDevice.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, BeaconColors.thisDevice.copy(alpha = 0.35f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text("Browse files", color = BeaconColors.thisDevice, style = MaterialTheme.typography.labelLarge)
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = BeaconColors.thisDevice, modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                    )
                }
            }
        } else {
            items(transfers.take(5), key = { it.id }) { item ->
                SparkCard(onClick = onOpenHistory) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FileThumbnail(
                            source = item.savedPath ?: item.sourceUri,
                            category = item.category,
                            modifier = Modifier.size(46.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${if (item.isSend) "To" else "From"} ${item.deviceName} · ${formatBytes(item.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(
                                    (if (item.isSend) BeaconColors.thisDevice else BeaconColors.peerDevice).copy(alpha = 0.14f),
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (item.isSend) Icons.Filled.Upload else Icons.Filled.Download,
                                contentDescription = null,
                                tint = if (item.isSend) BeaconColors.thisDevice else BeaconColors.peerDevice,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }

        if (highSpeed && viewModel.isFastConnectSupported) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = BeaconColors.thisDevice, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "High-speed 5 GHz & resumable sessions enabled",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PrimaryActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.height(118.dp).clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.34f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(accent.copy(alpha = 0.18f), accent.copy(alpha = 0.04f)))
                )
                .padding(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(accent, RoundedCornerShape(13.dp))
                    .align(Alignment.TopStart),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.align(Alignment.BottomStart)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
