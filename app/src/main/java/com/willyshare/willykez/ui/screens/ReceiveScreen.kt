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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.willyshare.willykez.ui.LinkState
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.ConnectionStatusCard
import com.willyshare.willykez.ui.components.FlowDirection
import com.willyshare.willykez.ui.components.InlineActionBanner
import com.willyshare.willykez.ui.components.PulsingBeacon
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.discoveryPermissions
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.util.BluetoothEnableHelper
import com.willyshare.willykez.util.LocationEnableHelper
import com.willyshare.willykez.util.WifiEnableHelper

/**
 * Deliberately mirrors Send's structure line for line where the two roles overlap - same
 * discovery-permission gate (Receive needs it too, for BLE advertising/being found), same
 * [ConnectionStatusCard] for the connecting/connected phase, same hand-off to
 * [TransferringScreen] the moment bytes actually start moving. The idle state (nobody's
 * connecting yet) gets its own hero treatment instead - a receiver with nothing happening yet
 * is a genuinely different moment than one mid-handshake, and deserves to look like one rather
 * than showing the same small status card in both cases.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ReceiveScreen(
    viewModel: PulseViewModel,
    onBack: () -> Unit,
    onSendToConnectedPeer: () -> Unit,
    onTransferring: () -> Unit,
) {
    val context = LocalContext.current
    val linkState by viewModel.linkState.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val senderConnected by viewModel.senderConnected.collectAsState()
    val connectedPeerIp by viewModel.connectedPeerIp.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()
    val bleFastDiscovery by viewModel.bleFastDiscoveryEnabled.collectAsState()

    var showMyQr by remember { mutableStateOf(false) }
    var hasRequestedPermsOnce by remember { mutableStateOf(false) }

    // Same permission set Send requests, for the same underlying reason: being found over
    // BLE/Wi-Fi Direct needs it just as much as finding someone else does. Previously only
    // Send ever asked, so arriving here first (many people's first tap is "Receive", not
    // "Send") could leave this device silently unadvertised with no explanation at all.
    val permState = rememberMultiplePermissionsState(discoveryPermissions)
    LaunchedEffect(Unit) {
        if (!permState.allPermissionsGranted) {
            permState.launchMultiplePermissionRequest()
            hasRequestedPermsOnce = true
        }
    }
    val permanentlyDenied = hasRequestedPermsOnce && !permState.allPermissionsGranted &&
        permState.permissions.any { p ->
            val status = p.status
            status is com.google.accompanist.permissions.PermissionStatus.Denied && !status.shouldShowRationale
        }

    // The moment an inbound transfer actually starts, hand off to the same full Transferring
    // screen Send uses - this used to never happen; Receive just stayed put showing its own
    // smaller inline progress bar with no per-file breakdown, a genuinely different experience
    // for what is, from bytes-on-the-wire's perspective, the exact same kind of event.
    LaunchedEffect(linkState) {
        if (linkState == LinkState.TRANSFERRING) {
            viewModel.currentSessionIsPull.value = true
            // A passive receive (someone else connected and pushed to us) has nothing on this
            // side to retry - the sender is the one who'd need to resend - so make sure a
            // stale "true" from an earlier explicit send/pull on this device doesn't leak into
            // showing a Retry button here that would just silently do nothing.
            viewModel.canRetryCurrentSession.value = false
            onTransferring()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Receive") },
            navigationIcon = {
                IconButton(onClick = {
                    viewModel.resetConnection()
                    onBack()
                }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            },
        )

        if (showMyQr) {
            MyQrBottomSheet(viewModel = viewModel, onDismiss = { showMyQr = false })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (permanentlyDenied) {
                item {
                    InlineActionBanner(
                        message = "Nearby-device permission was denied - other devices won't be able to find you",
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
                        message = "Wi-Fi is off - needed so others can reach you",
                        actionLabel = "Enable",
                        onAction = { context.startActivity(WifiEnableHelper.requestEnable(context)) },
                        icon = Icons.Filled.Wifi,
                    )
                }
            }
            if (LocationEnableHelper.isRelevant() && !LocationEnableHelper.isLocationEnabled(context)) {
                item {
                    InlineActionBanner(
                        message = "Location is off - Android requires it to be on for others to find you on this OS version",
                        actionLabel = "Enable",
                        onAction = { context.startActivity(LocationEnableHelper.requestEnable()) },
                        icon = Icons.Filled.LocationOn,
                    )
                }
            }
            if (!BluetoothEnableHelper.isBluetoothEnabled(context) && bleFastDiscovery) {
                item {
                    InlineActionBanner(
                        message = "Bluetooth is off - turning it on helps others find you faster",
                        actionLabel = "Enable",
                        onAction = { context.startActivity(BluetoothEnableHelper.requestEnableIntent()) },
                        icon = Icons.Filled.Bluetooth,
                    )
                }
            }

            if (linkState == LinkState.IDLE) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PulsingBeacon(icon = Icons.Filled.Wifi, color = BeaconColors.thisDevice)
                        Spacer(Modifier.height(20.dp))
                        Text(
                            if (isListening) "Ready to receive" else "Starting\u2026",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Visible as \u201c$thisDeviceName\u201d - keep this open",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                item {
                    ConnectionStatusCard(
                        linkState = linkState,
                        peerLabel = if (senderConnected) "Nearby device" else "Waiting\u2026",
                        thisLabel = thisDeviceName,
                        direction = FlowDirection.FROM_PEER,
                        caption = if (senderConnected) "Connected - waiting for files" else "Identifying\u2026",
                    )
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
