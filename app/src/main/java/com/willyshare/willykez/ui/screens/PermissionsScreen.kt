package com.willyshare.willykez.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.willyshare.willykez.ui.allRuntimePermissions
import com.willyshare.willykez.ui.allFilesAccessIntent
import com.willyshare.willykez.ui.components.GroupedRow
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.hasAllFilesAccess

/**
 * One combined upfront ask for everything the app could plausibly need, shown once at first
 * launch (see [com.willyshare.willykez.ui.OnboardingPrefs.hasRequestedPermissions]) instead of
 * drip-feeding separate system dialogs the first time someone happens to visit Send, then
 * Select Files, then the QR scanner - which is also what was letting Wi-Fi Direct/BLE
 * operations fire at ViewModel init before any permission existed yet in the first place.
 * Skippable - each screen's own contextual prompt remains the fallback for anyone who skips or
 * denies here, and "All files access" (its own row, since it isn't a dialog-based permission
 * at all) can always be granted later from Settings.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PermissionsScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val permState = rememberMultiplePermissionsState(allRuntimePermissions)
    var hasAskedOnce by remember { mutableStateOf(false) }
    var filesAccessGranted by remember { mutableStateOf(hasAllFilesAccess()) }
    var locationEnabled by remember { mutableStateOf(com.willyshare.willykez.util.LocationEnableHelper.isLocationEnabled(context)) }
    val locationRelevant = com.willyshare.willykez.util.LocationEnableHelper.isRelevant()

    // Re-check "All files access" whenever this screen comes back into composition after the
    // person returns from the Settings screen it sends them to - there's no callback for that
    // special permission the way there is for a normal runtime dialog. Location Services is the
    // same story: a system toggle, not a dialog, so the same re-check-on-return pattern applies.
    LaunchedEffect(Unit) {
        filesAccessGranted = hasAllFilesAccess()
        locationEnabled = com.willyshare.willykez.util.LocationEnableHelper.isLocationEnabled(context)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Let's get set up", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Sharing Plus works best with a few permissions granted upfront - you can change any of these later in Settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))

        SparkCard {
            GroupedRow(
                title = "Find nearby devices",
                subtitle = "Bluetooth + Wi-Fi Direct discovery",
                leadingIcon = Icons.Filled.Bluetooth,
                showChevron = false,
                trailing = { if (permState.allPermissionsGranted) GrantedCheck() },
            )
            GroupedRow(
                title = "Your photos, videos & files",
                subtitle = "To pick what you want to send",
                leadingIcon = Icons.Filled.PhotoLibrary,
                showChevron = false,
                trailing = { if (permState.allPermissionsGranted) GrantedCheck() },
            )
            GroupedRow(
                title = "Camera",
                subtitle = "To scan a pairing code",
                leadingIcon = Icons.Filled.QrCodeScanner,
                showChevron = false,
                trailing = { if (permState.allPermissionsGranted) GrantedCheck() },
            )
            GroupedRow(
                title = "Notifications",
                subtitle = "Transfer progress and completion",
                leadingIcon = Icons.Filled.Notifications,
                showChevron = false,
                trailing = { if (permState.allPermissionsGranted) GrantedCheck() },
            )
        }

        Spacer(Modifier.height(12.dp))

        val onFilesAccessClick: (() -> Unit)? = if (filesAccessGranted) {
            null
        } else {
            { context.startActivity(allFilesAccessIntent(context)) }
        }
        SparkCard(onClick = onFilesAccessClick) {
            GroupedRow(
                title = "All files access",
                subtitle = "Optional - lets you browse and share from any folder, including an SD card",
                leadingIcon = Icons.Filled.Folder,
                showChevron = !filesAccessGranted,
                trailing = { if (filesAccessGranted) GrantedCheck() },
            )
        }

        if (locationRelevant) {
            Spacer(Modifier.height(12.dp))
            val onLocationClick: (() -> Unit)? = if (locationEnabled) {
                null
            } else {
                { context.startActivity(com.willyshare.willykez.util.LocationEnableHelper.requestEnable()) }
            }
            SparkCard(onClick = onLocationClick) {
                GroupedRow(
                    title = "Location Services",
                    subtitle = "Android requires this on (not app-level, the system toggle) for finding nearby devices on this OS version",
                    leadingIcon = Icons.Filled.LocationOn,
                    showChevron = !locationEnabled,
                    trailing = { if (locationEnabled) GrantedCheck() },
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        Button(
            onClick = {
                if (permState.allPermissionsGranted) {
                    onDone()
                } else {
                    permState.launchMultiplePermissionRequest()
                    hasAskedOnce = true
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text(if (permState.allPermissionsGranted) "Continue" else "Allow permissions")
        }

        if (hasAskedOnce && !permState.allPermissionsGranted) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDone) { Text("Not now") }
        }
    }
}

@Composable
private fun GrantedCheck() {
    androidx.compose.material3.Icon(
        Icons.Filled.Check,
        contentDescription = "Granted",
        tint = MaterialTheme.colorScheme.primary,
    )
}
