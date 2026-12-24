package com.willyshare.willykez.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.willyshare.willykez.ui.allFilesAccessIntent
import com.willyshare.willykez.ui.allRuntimePermissions
import com.willyshare.willykez.ui.components.GroupedRow
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.StatusPill
import com.willyshare.willykez.ui.hasAllFilesAccess
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.util.LocationEnableHelper

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PermissionsScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val permState = rememberMultiplePermissionsState(allRuntimePermissions)
    var hasAskedOnce by remember { mutableStateOf(false) }
    var filesAccessGranted by remember { mutableStateOf(hasAllFilesAccess()) }
    var locationEnabled by remember { mutableStateOf(LocationEnableHelper.isLocationEnabled(context)) }
    val locationRelevant = LocationEnableHelper.isRelevant()

    LaunchedEffect(Unit) {
        filesAccessGranted = hasAllFilesAccess()
        locationEnabled = LocationEnableHelper.isLocationEnabled(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        StatusPill(label = "Setup · 1 minute", color = BeaconColors.verify)
        Spacer(Modifier.height(14.dp))
        Text("Enable direct sharing", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Grant these once so nearby discovery, QR pairing, and background transfers work reliably.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))

        SparkCard {
            GroupedRow(
                title = "Nearby devices",
                subtitle = "Bluetooth LE & Wi-Fi Direct discovery",
                leadingIcon = Icons.Filled.Bluetooth,
                leadingTint = BeaconColors.thisDevice,
                showChevron = false,
                showDivider = true,
                trailing = { if (permState.allPermissionsGranted) GrantedIcon() },
            )
            GroupedRow(
                title = "Media & files",
                subtitle = "Browse photos, videos, audio, and APKs",
                leadingIcon = Icons.Filled.PhotoLibrary,
                leadingTint = BeaconColors.peerDevice,
                showChevron = false,
                showDivider = true,
                trailing = { if (permState.allPermissionsGranted) GrantedIcon() },
            )
            GroupedRow(
                title = "Camera",
                subtitle = "Scan peer QR pairing codes",
                leadingIcon = Icons.Filled.QrCodeScanner,
                leadingTint = BeaconColors.verify,
                showChevron = false,
                showDivider = true,
                trailing = { if (permState.allPermissionsGranted) GrantedIcon() },
            )
            GroupedRow(
                title = "Notifications",
                subtitle = "Live transfer progress & cancel controls",
                leadingIcon = Icons.Filled.Notifications,
                leadingTint = BeaconColors.thisDevice,
                showChevron = false,
                trailing = { if (permState.allPermissionsGranted) GrantedIcon() },
            )
        }

        Spacer(Modifier.height(12.dp))

        SparkCard(
            onClick = if (filesAccessGranted) null else {
                { context.startActivity(allFilesAccessIntent(context)) }
            },
        ) {
            GroupedRow(
                title = "All files access",
                subtitle = "Optional — browse any folder or SD card",
                leadingIcon = Icons.Filled.Folder,
                leadingTint = BeaconColors.peerDevice,
                showChevron = !filesAccessGranted,
                trailing = { if (filesAccessGranted) GrantedIcon() },
            )
        }

        if (locationRelevant) {
            Spacer(Modifier.height(12.dp))
            SparkCard(
                onClick = if (locationEnabled) null else {
                    { context.startActivity(LocationEnableHelper.requestEnable()) }
                },
            ) {
                GroupedRow(
                    title = "Location Services",
                    subtitle = "Required by Android for peer discovery",
                    leadingIcon = Icons.Filled.LocationOn,
                    leadingTint = BeaconColors.verify,
                    showChevron = !locationEnabled,
                    trailing = { if (locationEnabled) GrantedIcon() },
                )
            }
        }

        Spacer(Modifier.height(26.dp))

        Button(
            onClick = {
                if (permState.allPermissionsGranted) onDone()
                else {
                    permState.launchMultiplePermissionRequest()
                    hasAskedOnce = true
                }
            },
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("permissions_primary_button"),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BeaconColors.thisDevice),
        ) {
            Text(
                if (permState.allPermissionsGranted) "Continue" else "Allow permissions",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
        }

        if (hasAskedOnce && !permState.allPermissionsGranted) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Skip for now")
            }
        }
    }
}

@Composable
private fun GrantedIcon() {
    Icon(Icons.Filled.CheckCircle, contentDescription = "Granted", tint = BeaconColors.success)
}
