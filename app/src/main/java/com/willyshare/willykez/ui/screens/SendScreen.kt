@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import android.net.wifi.p2p.WifiP2pDevice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.willyshare.willykez.core.SessionPhase
import com.willyshare.willykez.core.formatBytes
import com.willyshare.willykez.core.shortSessionId
import com.willyshare.willykez.net.BleNearbyDevice
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.EmptyState
import com.willyshare.willykez.ui.components.FileThumbnail
import com.willyshare.willykez.ui.components.InlineActionBanner
import com.willyshare.willykez.ui.components.LiveConnectionCard
import com.willyshare.willykez.ui.components.RadarBeacon
import com.willyshare.willykez.ui.components.SectionLabel
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.StatusPill
import com.willyshare.willykez.ui.discoveryPermissions
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.util.BluetoothEnableHelper
import com.willyshare.willykez.util.LocationEnableHelper
import com.willyshare.willykez.util.RecentDevicesStore
import com.willyshare.willykez.util.WifiEnableHelper

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun SendScreen(
    viewModel: PulseViewModel,
    onBack: () -> Unit,
    onPickFiles: () -> Unit,
    onBrowseFiles: () -> Unit,
    onTransferring: () -> Unit,
) {
    val context = LocalContext.current
    val session by viewModel.session.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()
    val bleDevices by viewModel.nearbyBleDevices.collectAsState()
    val p2pPeers by viewModel.discoveredDevices.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val wifiError by viewModel.wifiDirectError.collectAsState()
    val connectTimeoutMsg by viewModel.connectTimeoutMessage.collectAsState()
    val recentDevices by viewModel.recentDevices.collectAsState()
    val cart by viewModel.pendingCartSummary.collectAsState()
    val hasPendingCart by viewModel.hasPendingCart.collectAsState()
    val bleEnabledPref by viewModel.bleFastDiscoveryEnabled.collectAsState()

    val perms = rememberMultiplePermissionsState(discoveryPermissions)
    var showQrScanner by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var wifiOn by remember { mutableStateOf(WifiEnableHelper.isWifiEnabled(context)) }
    var btOn by remember { mutableStateOf(BluetoothEnableHelper.isBluetoothEnabled(context)) }
    var locOn by remember { mutableStateOf(!LocationEnableHelper.isRelevant() || LocationEnableHelper.isLocationEnabled(context)) }

    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        wifiOn = WifiEnableHelper.isWifiEnabled(context)
        btOn = BluetoothEnableHelper.isBluetoothEnabled(context)
        locOn = !LocationEnableHelper.isRelevant() || LocationEnableHelper.isLocationEnabled(context)
        if (perms.allPermissionsGranted) {
            viewModel.startPeerDiscovery()
            viewModel.refreshBle()
        }
    }

    LaunchedEffect(perms.allPermissionsGranted) {
        if (perms.allPermissionsGranted) {
            viewModel.startPeerDiscovery()
            viewModel.refreshBle()
        } else {
            perms.launchMultiplePermissionRequest()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopPeerDiscovery() }
    }

    // Auto-transition to live transfer monitor once actively sending/receiving
    LaunchedEffect(session.phase) {
        if (session.isActiveTransfer) {
            onTransferring()
        }
    }

    // Filter out duplicate MAC addresses already shown in BLE list
    val bleMacs = remember(bleDevices) { bleDevices.mapNotNull { it.wifiP2pAddress?.lowercase() }.toSet() }
    val filteredP2pPeers = remember(p2pPeers, bleMacs) {
        p2pPeers.filterNot { it.deviceAddress?.lowercase() in bleMacs }
    }

    if (showQrScanner) {
        ScanQrDialog(
            viewModel = viewModel,
            onDismiss = { showQrScanner = false },
            onScanned = {
                showQrScanner = false
                if (hasPendingCart) {
                    viewModel.startTransferSession()
                    onTransferring()
                }
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            title = { Text("Send files", style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("send_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(
                    onClick = { showQrScanner = true },
                    modifier = Modifier.testTag("send_scan_qr_icon"),
                ) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan QR code")
                }
                IconButton(
                    onClick = {
                        wifiOn = WifiEnableHelper.isWifiEnabled(context)
                        btOn = BluetoothEnableHelper.isBluetoothEnabled(context)
                        locOn = !LocationEnableHelper.isRelevant() || LocationEnableHelper.isLocationEnabled(context)
                        if (perms.allPermissionsGranted) {
                            viewModel.startPeerDiscovery()
                            viewModel.refreshBle()
                        } else {
                            perms.launchMultiplePermissionRequest()
                        }
                    },
                    modifier = Modifier.testTag("send_refresh_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh nearby devices")
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // System toggle banners
            if (!wifiOn) {
                item {
                    InlineActionBanner(
                        message = "Wi-Fi is off. Turn it on for high-speed peer discovery.",
                        actionLabel = "Enable",
                        icon = Icons.Filled.WifiOff,
                        tint = BeaconColors.danger,
                        onAction = { settingsLauncher.launch(WifiEnableHelper.requestEnable(context)) },
                    )
                }
            }
            if (bleEnabledPref && !btOn) {
                item {
                    InlineActionBanner(
                        message = "Bluetooth is off. Enable it for faster nearby detection.",
                        actionLabel = "Turn on",
                        icon = Icons.Filled.Bluetooth,
                        tint = BeaconColors.peerDevice,
                        onAction = { settingsLauncher.launch(BluetoothEnableHelper.requestEnableIntent()) },
                    )
                }
            }
            if (!locOn) {
                item {
                    InlineActionBanner(
                        message = "Location Services must be on for Wi-Fi Direct scanning on this Android version.",
                        actionLabel = "Open",
                        icon = Icons.Filled.LocationOff,
                        tint = BeaconColors.peerDevice,
                        onAction = { settingsLauncher.launch(LocationEnableHelper.requestEnable()) },
                    )
                }
            }
            if (!perms.allPermissionsGranted) {
                item {
                    InlineActionBanner(
                        message = "Grant nearby-device permissions to discover phones around you.",
                        actionLabel = "Grant",
                        icon = Icons.Filled.Wifi,
                        tint = BeaconColors.thisDevice,
                        onAction = { perms.launchMultiplePermissionRequest() },
                    )
                }
            }

            // Live connection bridge OR Radar scanner header
            item {
                val showBridge = session.phase == SessionPhase.CONNECTING_P2P ||
                    session.phase == SessionPhase.HANDSHAKING ||
                    session.phase == SessionPhase.CONNECTED ||
                    session.phase == SessionPhase.FAILED
                if (showBridge) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LiveConnectionCard(
                            phase = session.phase,
                            thisLabel = thisDeviceName,
                            peerLabel = session.peerName ?: "Nearby device",
                            transport = session.transport,
                            direction = session.direction,
                            subtitle = connectTimeoutMsg ?: session.statusMessage ?: statusNotice ?: wifiError ?: "Link ready",
                            sessionBadge = session.sessionId.takeIf { it.isNotBlank() }?.let(::shortSessionId),
                        )
                        if (session.phase == SessionPhase.CONNECTED) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        if (hasPendingCart) {
                                            viewModel.startTransferSession()
                                            onTransferring()
                                        } else {
                                            onPickFiles()
                                        }
                                    },
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("send_start_transfer_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BeaconColors.thisDevice,
                                        contentColor = Color(0xFF06201D),
                                    ),
                                ) {
                                    Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (hasPendingCart) "Send ${cart.count} file(s)" else "Pick files")
                                }
                                FilledTonalButton(
                                    onClick = { viewModel.resetConnection() },
                                    modifier = Modifier.height(50.dp).testTag("send_disconnect_button"),
                                ) {
                                    Text("Unlink")
                                }
                            }
                        }
                    }
                } else {
                    SparkCard(
                        borderColor = BeaconColors.thisDevice.copy(alpha = 0.24f),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            RadarBeacon(
                                icon = Icons.Filled.Radar,
                                color = BeaconColors.thisDevice,
                                size = 152.dp,
                                active = isDiscovering || bleEnabledPref,
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = if (isDiscovering) "Scanning for nearby devices…" else "Ready to pair",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = statusNotice ?: wifiError ?: "Open Receive on the other phone or scan its QR code",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Staged Queue Cart
            item {
                SectionLabel(
                    text = "Transfer queue",
                    trailing = if (hasPendingCart) {
                        {
                            TextButton(
                                onClick = { viewModel.clearAllPendingCart() },
                                modifier = Modifier.testTag("send_clear_cart_button"),
                            ) {
                                Text("Clear", color = BeaconColors.danger)
                            }
                        }
                    } else null,
                )
                Spacer(Modifier.height(6.dp))
                SparkCard {
                    if (hasPendingCart) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${cart.count} file(s) staged",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        formatBytes(cart.totalBytes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BeaconColors.thisDevice,
                                    )
                                }
                                StatusPill(label = "Ready", color = BeaconColors.success, icon = Icons.Filled.CheckCircle)
                            }
                            if (cart.previewSources.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    cart.previewSources.take(5).forEach { (src, cat) ->
                                        FileThumbnail(
                                            source = src,
                                            category = cat,
                                            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)),
                                        )
                                    }
                                    if (cart.count > 5) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("+${cart.count - 5}", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilledTonalButton(
                                    onClick = onPickFiles,
                                    modifier = Modifier.weight(1f).testTag("send_add_more_files_button"),
                                ) {
                                    Icon(Icons.Filled.PermMedia, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add media")
                                }
                                FilledTonalButton(
                                    onClick = onBrowseFiles,
                                    modifier = Modifier.weight(1f).testTag("send_browse_folders_button"),
                                ) {
                                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Folders")
                                }
                            }
                        }
                    } else {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "Stage files to send",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "Pick photos, videos, apps, or browse any folder directly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                QuickPickChip(
                                    label = "Media",
                                    icon = Icons.Filled.PermMedia,
                                    accent = BeaconColors.thisDevice,
                                    onClick = onPickFiles,
                                    modifier = Modifier.weight(1f).testTag("send_pick_media_button"),
                                )
                                QuickPickChip(
                                    label = "Folders",
                                    icon = Icons.Filled.FolderOpen,
                                    accent = BeaconColors.peerDevice,
                                    onClick = onBrowseFiles,
                                    modifier = Modifier.weight(1f).testTag("send_pick_folders_button"),
                                )
                                QuickPickChip(
                                    label = "Scan QR",
                                    icon = Icons.Filled.QrCodeScanner,
                                    accent = BeaconColors.verify,
                                    onClick = { showQrScanner = true },
                                    modifier = Modifier.weight(1f).testTag("send_quick_qr_button"),
                                )
                            }
                        }
                    }
                }
            }

            // Recent / Trusted Devices
            if (recentDevices.isNotEmpty()) {
                item {
                    SectionLabel("Recent & trusted")
                }
                items(recentDevices, key = { "recent_${it.address}" }) { recent ->
                    RecentDeviceCard(
                        device = recent,
                        onConnect = {
                            viewModel.connectToRecentDevice(recent) { statusNotice = it }
                        },
                        onToggleTrust = {
                            viewModel.setDeviceTrusted(recent.address, !recent.trusted)
                        },
                    )
                }
            }

            // Nearby Devices (BLE + Wi-Fi Direct unified)
            item {
                SectionLabel(
                    text = "Nearby devices",
                    trailing = {
                        Text(
                            "${bleDevices.size + filteredP2pPeers.size} found",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
            }

            if (bleDevices.isEmpty() && filteredP2pPeers.isEmpty()) {
                item {
                    EmptyState(
                        title = "No devices spotted yet",
                        body = "Make sure the other device has Sharing Plus open on Receive, or tap Scan QR for instant pairing.",
                        icon = Icons.Filled.Wifi,
                        action = {
                            FilledTonalButton(
                                onClick = { showQrScanner = true },
                                modifier = Modifier.testTag("send_empty_scan_qr_button"),
                            ) {
                                Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Scan QR code")
                            }
                        },
                    )
                }
            } else {
                items(bleDevices, key = { "ble_${it.bleAddress}" }) { ble ->
                    BlePeerCard(
                        device = ble,
                        onClick = { viewModel.connectToBleDevice(ble) { statusNotice = it } },
                    )
                }
                items(filteredP2pPeers, key = { "p2p_${it.deviceAddress}" }) { peer ->
                    P2pPeerCard(
                        device = peer,
                        onClick = { viewModel.connectToPeer(peer) { statusNotice = it } },
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun QuickPickChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(74.dp),
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
private fun RecentDeviceCard(
    device: RecentDevicesStore.RecentDevice,
    onConnect: () -> Unit,
    onToggleTrust: () -> Unit,
) {
    SparkCard(onClick = onConnect) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(
                        (if (device.trusted) BeaconColors.peerDevice else BeaconColors.thisDevice).copy(alpha = 0.15f),
                        RoundedCornerShape(13.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.PhoneAndroid,
                    contentDescription = null,
                    tint = if (device.trusted) BeaconColors.peerDevice else BeaconColors.thisDevice,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        device.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (device.trusted) {
                        StatusPill(label = "Trusted", color = BeaconColors.peerDevice)
                    }
                }
                Text(
                    "Tap to reconnect directly",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onToggleTrust,
                modifier = Modifier.testTag("recent_trust_toggle_${device.name}"),
            ) {
                Icon(
                    imageVector = if (device.trusted) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = if (device.trusted) "Remove trust" else "Mark trusted",
                    tint = if (device.trusted) BeaconColors.peerDevice else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BlePeerCard(device: BleNearbyDevice, onClick: () -> Unit) {
    val signalBars = when {
        device.rssi >= -60 -> 3
        device.rssi >= -76 -> 2
        else -> 1
    }
    SparkCard(
        onClick = onClick,
        borderColor = if (device.readyToReceive) BeaconColors.thisDevice.copy(alpha = 0.3f)
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(44.dp).background(BeaconColors.thisDevice.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = BeaconColors.thisDevice, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    device.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        label = if (device.readyToReceive) "Ready" else "Busy",
                        color = if (device.readyToReceive) BeaconColors.success else BeaconColors.peerDevice,
                        showDot = true,
                    )
                    StatusPill(label = "Fast BLE", color = BeaconColors.verify, icon = Icons.Filled.Bluetooth)
                }
            }
            SignalBars(strength = signalBars, color = BeaconColors.thisDevice)
        }
    }
}

@Composable
private fun P2pPeerCard(device: WifiP2pDevice, onClick: () -> Unit) {
    val available = device.status == WifiP2pDevice.AVAILABLE
    SparkCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(44.dp).background(BeaconColors.peerDevice.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = BeaconColors.peerDevice, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    device.deviceName.ifBlank { "Nearby device" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                StatusPill(
                    label = if (available) "Wi-Fi Direct" else "Connecting",
                    color = if (available) BeaconColors.thisDevice else BeaconColors.peerDevice,
                    icon = Icons.Filled.Wifi,
                )
            }
            Icon(Icons.Filled.Bolt, contentDescription = null, tint = BeaconColors.peerDevice.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun SignalBars(strength: Int, color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.padding(end = 4.dp),
    ) {
        listOf(8.dp, 13.dp, 18.dp).forEachIndexed { idx, h ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(h)
                    .background(
                        if (idx < strength) color else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        RoundedCornerShape(2.dp),
                    ),
            )
        }
    }
}
