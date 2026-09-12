@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.ui.LinkState
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.TargetSource
import com.willyshare.willykez.ui.components.GroupedRow
import com.willyshare.willykez.ui.components.ConnectionStatusCard
import com.willyshare.willykez.ui.components.FileThumbnail
import com.willyshare.willykez.ui.components.FlowDirection
import com.willyshare.willykez.ui.components.InlineActionBanner
import com.willyshare.willykez.ui.components.SectionLabel
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.formatBytes
import com.willyshare.willykez.ui.discoveryPermissions
import com.willyshare.willykez.util.BluetoothEnableHelper
import com.willyshare.willykez.util.LocationEnableHelper
import com.willyshare.willykez.util.WifiEnableHelper
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()

    val wifiPeers by viewModel.discoveredDevices.collectAsState()
    val blePeers by viewModel.nearbyBleDevices.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val recentDevices by viewModel.recentDevices.collectAsState()
    val linkState by viewModel.linkState.collectAsState()
    val targetName by viewModel.targetName.collectAsState()
    val targetSource by viewModel.targetSource.collectAsState()
    val hasPendingCart by viewModel.hasPendingCart.collectAsState()
    val cartSummary by viewModel.pendingCartSummary.collectAsState()
    val connectTimeout by viewModel.connectTimeoutMessage.collectAsState()
    val bleFastDiscovery by viewModel.bleFastDiscoveryEnabled.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()

    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showScanSheet by remember { mutableStateOf(false) }

    var hasRequestedPermsOnce by remember { mutableStateOf(false) }
    val permState = rememberMultiplePermissionsState(discoveryPermissions)
    LaunchedEffect(permState.allPermissionsGranted) {
        if (permState.allPermissionsGranted) {
            viewModel.startPeerDiscovery()
            viewModel.refreshBle()
        }
    }
    LaunchedEffect(Unit) {
        if (!permState.allPermissionsGranted) {
            permState.launchMultiplePermissionRequest()
            hasRequestedPermsOnce = true
        }
    }
    // shouldShowRationale is also false before ever asking, so on its own it can't tell
    // "permanently denied" apart from "never asked yet" - hasRequestedPermsOnce is what
    // narrows it down. Without this, someone who denies with "Don't ask again" gets silently
    // stuck on an empty Nearby Devices list forever, since the system dialog will never
    // reappear and nothing else in this screen was telling them why.
    val permanentlyDenied = hasRequestedPermsOnce && !permState.allPermissionsGranted &&
        permState.permissions.any { p ->
            val status = p.status
            status is com.google.accompanist.permissions.PermissionStatus.Denied && !status.shouldShowRationale
        }

    // Once linked, jump straight to Transferring if files are already queued (share-intent
    // or a picker/browser cart from before Send was even opened) - otherwise wait for the
    // person to pick files first via the buttons below.
    LaunchedEffect(linkState, hasPendingCart) {
        if (linkState == LinkState.CONNECTED && hasPendingCart) {
            viewModel.startTransferSession { success -> if (!success) statusMessage = "Transfer failed" }
            onTransferring()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Send") },
            navigationIcon = {
                IconButton(onClick = {
                    viewModel.resetConnection()
                    onBack()
                }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            },
        )

        if (showScanSheet) {
            ScanQrDialog(
                viewModel = viewModel,
                onDismiss = { showScanSheet = false },
                onScanned = {
                    showScanSheet = false
                    viewModel.startPullSession { success -> if (!success) statusMessage = "Couldn't reach that device" }
                    onTransferring()
                },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (permanentlyDenied) {
                item {
                    InlineActionBanner(
                        message = "Nearby-device permission was denied - needed to find or connect to other devices",
                        actionLabel = "Open Settings",
                        onAction = {
                            context.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(android.net.Uri.fromParts("package", context.packageName, null))
                            )
                        },
                    )
                }
            }

            if (!WifiEnableHelper.isWifiEnabled(context)) {
                item {
                    InlineActionBanner(
                        message = "Wi-Fi is off - needed to find nearby devices",
                        actionLabel = "Enable",
                        onAction = { context.startActivity(WifiEnableHelper.requestEnable(context)) },
                        icon = Icons.Filled.Wifi,
                    )
                }
            }

            if (LocationEnableHelper.isRelevant() && !LocationEnableHelper.isLocationEnabled(context)) {
                item {
                    InlineActionBanner(
                        message = "Location is off - Android requires it to be on for finding nearby devices on this OS version",
                        actionLabel = "Enable",
                        onAction = { context.startActivity(LocationEnableHelper.requestEnable()) },
                        icon = Icons.Filled.LocationOn,
                    )
                }
            }

            if (linkState != LinkState.IDLE) {
                item {
                    ConnectionStatusCard(
                        linkState = linkState,
                        peerLabel = targetName ?: "Nearby device",
                        thisLabel = thisDeviceName,
                        direction = FlowDirection.TO_PEER,
                        caption = when (linkState) {
                            LinkState.RESOLVING -> "Identifying\u2026"
                            LinkState.CONNECTED -> if (!hasPendingCart) "Linked - pick files below to send" else "Connecting to transfer\u2026"
                            LinkState.TRANSFERRING -> "Sending\u2026"
                            else -> ""
                        },
                    )
                }
            }

            // What's actually queued, shown the moment anything is picked - whether that
            // happens before or after a device is connected. Previously the only feedback was
            // the connection card's caption text ("Linked - pick files below to send"), with no
            // visible list of what had actually been selected until the Transferring screen.
            if (hasPendingCart) {
                item {
                    SparkCard {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "${cartSummary.count} file${if (cartSummary.count == 1) "" else "s"} ready \u00b7 ${formatBytes(cartSummary.totalBytes)}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (cartSummary.previewSources.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    cartSummary.previewSources.forEach { (source, category) ->
                                        FileThumbnail(
                                            source = source,
                                            category = category,
                                            modifier = Modifier.size(52.dp),
                                        )
                                    }
                                    if (cartSummary.count > cartSummary.previewSources.size) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.small),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                "+${cartSummary.count - cartSummary.previewSources.size}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            connectTimeout?.let { msg ->
                item {
                    InlineActionBanner(message = msg, actionLabel = "Dismiss", onAction = { viewModel.resetConnection() })
                }
            }
            statusMessage?.let { msg ->
                item { Text(msg, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)) }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SparkCard(modifier = Modifier.weight(1f), onClick = onPickFiles) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp))
                            Text("Pick files", style = MaterialTheme.typography.titleMedium)
                            Text("Photos, videos, apps\u2026", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    SparkCard(modifier = Modifier.weight(1f), onClick = onBrowseFiles) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp))
                            Text("Browse folders", style = MaterialTheme.typography.titleMedium)
                            Text("Full device storage", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                SparkCard(onClick = { showScanSheet = true }) {
                    GroupedRow(
                        title = "Scan a code instead",
                        subtitle = "Pull their queued files by scanning their QR",
                        leadingIcon = Icons.Filled.QrCodeScanner,
                    )
                }
            }

            if (recentDevices.isNotEmpty()) {
                item { SectionLabel("Recent devices") }
                items(recentDevices, key = { "recent:${it.address}" }) { device ->
                    SparkCard(onClick = {
                        statusMessage = null
                        viewModel.wifiDirect.connectByAddress(device.address, device.name) { ok, msg ->
                            statusMessage = if (ok) null else msg
                        }
                    }) {
                        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Smartphone, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(12.dp))
                            Text(device.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { viewModel.setDeviceTrusted(device.address, !device.trusted) }) {
                                Icon(
                                    if (device.trusted) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    contentDescription = "Trusted",
                                    tint = if (device.trusted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("Nearby devices", modifier = Modifier.weight(1f))
                    if (isDiscovering) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                }
            }

            if (!BluetoothEnableHelper.isBluetoothEnabled(context) && bleFastDiscovery) {
                item {
                    InlineActionBanner(
                        message = "Bluetooth is off - turning it on finds devices faster",
                        actionLabel = "Enable",
                        onAction = { context.startActivity(BluetoothEnableHelper.requestEnableIntent()) },
                        icon = Icons.Filled.Bluetooth,
                    )
                }
            }

            val bleAddresses = blePeers.mapNotNull { it.wifiP2pAddress }.toSet()
            val extraWifiPeers = wifiPeers.filter { it.deviceAddress !in bleAddresses }

            items(blePeers, key = { "ble:${it.bleAddress}" }) { device ->
                SparkCard(onClick = {
                    statusMessage = null
                    viewModel.connectToBleDevice(device) { msg -> statusMessage = msg }
                }) {
                    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Bluetooth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(device.name.ifBlank { "Nearby device" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!device.readyToReceive) {
                                Text("Busy - will queue", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            items(extraWifiPeers, key = { "wifi:${it.deviceAddress}" }) { device ->
                SparkCard(onClick = {
                    statusMessage = null
                    viewModel.connectToPeer(device) { msg -> statusMessage = msg }
                }) {
                    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(device.deviceName.ifBlank { "Nearby device" }, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (blePeers.isEmpty() && extraWifiPeers.isEmpty() && !isDiscovering) {
                item {
                    Text(
                        "No devices found yet. Make sure the other device has Sharing Plus open too.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}
