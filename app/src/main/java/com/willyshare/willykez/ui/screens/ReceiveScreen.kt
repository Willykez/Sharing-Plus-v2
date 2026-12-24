@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.willyshare.willykez.core.SessionPhase
import com.willyshare.willykez.core.shortSessionId
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.GroupedRow
import com.willyshare.willykez.ui.components.InlineActionBanner
import com.willyshare.willykez.ui.components.LiveConnectionCard
import com.willyshare.willykez.ui.components.RadarBeacon
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.StatusPill
import com.willyshare.willykez.ui.discoveryPermissions
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.util.BluetoothEnableHelper
import com.willyshare.willykez.util.LocationEnableHelper
import com.willyshare.willykez.util.WifiEnableHelper

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ReceiveScreen(
    viewModel: PulseViewModel,
    onBack: () -> Unit,
    onSendToConnectedPeer: () -> Unit,
    onTransferring: () -> Unit,
) {
    val context = LocalContext.current
    val session by viewModel.session.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val connectedPeerIp by viewModel.connectedPeerIp.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()
    val bleFastDiscovery by viewModel.bleFastDiscoveryEnabled.collectAsState()
    val highSpeedMode by viewModel.highSpeedMode.collectAsState()

    var showMyQr by remember { mutableStateOf(false) }
    var hasRequestedPermsOnce by remember { mutableStateOf(false) }

    val permState = rememberMultiplePermissionsState(discoveryPermissions)
    LaunchedEffect(permState.allPermissionsGranted) {
        if (permState.allPermissionsGranted) {
            viewModel.refreshBle()
        }
    }
    LaunchedEffect(Unit) {
        if (!permState.allPermissionsGranted) {
            permState.launchMultiplePermissionRequest()
            hasRequestedPermsOnce = true
        }
    }

    val permanentlyDenied = hasRequestedPermsOnce && !permState.allPermissionsGranted &&
        permState.permissions.any { p ->
            val st = p.status
            st is PermissionStatus.Denied && !st.shouldShowRationale
        }

    LaunchedEffect(session.phase) {
        if (session.isActiveTransfer) {
            onTransferring()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Receive") },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                StatusPill(
                    label = if (isListening) "Listening" else "Starting",
                    color = if (isListening) BeaconColors.success else BeaconColors.peerDevice,
                    showDot = true,
                    modifier = Modifier.padding(end = 12.dp),
                )
            },
        )

        if (showMyQr) {
            MyQrBottomSheet(viewModel = viewModel, onDismiss = { showMyQr = false })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (permanentlyDenied) {
                item {
                    InlineActionBanner(
                        message = "Nearby-device permission denied — others won't find you",
                        actionLabel = "Settings",
                        onAction = {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(Uri.fromParts("package", context.packageName, null))
                            )
                        },
                        tint = BeaconColors.danger,
                    )
                }
            }
            if (!WifiEnableHelper.isWifiEnabled(context)) {
                item {
                    InlineActionBanner(
                        message = "Wi-Fi is off — needed so peers can connect",
                        actionLabel = "Turn on",
                        icon = Icons.Filled.Wifi,
                        onAction = { context.startActivity(WifiEnableHelper.requestEnable(context)) },
                    )
                }
            }
            if (LocationEnableHelper.isRelevant() && !LocationEnableHelper.isLocationEnabled(context)) {
                item {
                    InlineActionBanner(
                        message = "Location is required for peer discovery on this Android version",
                        actionLabel = "Turn on",
                        icon = Icons.Filled.LocationOn,
                        onAction = { context.startActivity(LocationEnableHelper.requestEnable()) },
                    )
                }
            }
            if (!BluetoothEnableHelper.isBluetoothEnabled(context) && bleFastDiscovery) {
                item {
                    InlineActionBanner(
                        message = "Turn on Bluetooth for instant nearby discovery",
                        actionLabel = "Enable",
                        icon = Icons.Filled.Bluetooth,
                        onAction = { context.startActivity(BluetoothEnableHelper.requestEnableIntent()) },
                    )
                }
            }

            if (session.phase == SessionPhase.IDLE || session.phase == SessionPhase.DISCOVERING) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        RadarBeacon(
                            icon = Icons.Filled.Download,
                            color = BeaconColors.thisDevice,
                            active = isListening,
                        )
                        Spacer(Modifier.height(18.dp))
                        Text(
                            if (isListening) "Ready to receive" else "Starting listener…",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Visible as \"$thisDeviceName\" — keep nearby",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                item {
                    LiveConnectionCard(
                        phase = session.phase,
                        thisLabel = thisDeviceName,
                        peerLabel = session.peerName ?: "Nearby device",
                        transport = session.transport,
                        direction = session.direction,
                        sessionBadge = session.sessionId.takeIf { it.isNotBlank() }?.let(::shortSessionId),
                        subtitle = session.statusMessage ?: "Connected — waiting for files",
                    )
                }
            }

            item {
                SparkCard(onClick = { showMyQr = true }) {
                    GroupedRow(
                        title = "Show QR pairing code",
                        subtitle = "Fast direct link — let another device scan to connect",
                        leadingIcon = Icons.Filled.QrCode2,
                        leadingTint = BeaconColors.thisDevice,
                    )
                }
            }

            if (viewModel.isFastConnectSupported) {
                item {
                    SparkCard {
                        GroupedRow(
                            title = "High-speed 5 GHz band",
                            subtitle = "Creates a dedicated 5 GHz group for peak speed",
                            leadingIcon = Icons.Filled.Bolt,
                            leadingTint = BeaconColors.peerDevice,
                            showChevron = false,
                            trailing = {
                                Switch(checked = highSpeedMode, onCheckedChange = { viewModel.setHighSpeedMode(it) })
                            },
                        )
                    }
                }
            }

            if (connectedPeerIp != null) {
                item {
                    Button(
                        onClick = onSendToConnectedPeer,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BeaconColors.peerDevice),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Upload, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("Send files back to peer", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}
