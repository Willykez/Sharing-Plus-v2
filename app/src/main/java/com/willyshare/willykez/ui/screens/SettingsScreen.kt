@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DevicesOther
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.data.ColorSource
import com.willyshare.willykez.data.PaletteStyleOpt
import com.willyshare.willykez.data.ThemeMode
import com.willyshare.willykez.data.ThemePrefs
import com.willyshare.willykez.data.ThemeState
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.GroupedRow
import com.willyshare.willykez.ui.components.SectionLabel
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.StatusPill
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.ui.theme.CuratedNames
import com.willyshare.willykez.ui.theme.CuratedSeeds
import com.willyshare.willykez.ui.theme.DefaultSeed
import com.willyshare.willykez.util.BatteryOptimizationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: PulseViewModel,
    onTrustedDevices: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themePrefs = remember { ThemePrefs(context) }
    val themeState by themePrefs.state.collectAsState(initial = ThemeState())

    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "2.0"
    }

    val receiveTreeUri by viewModel.receiveTreeUri.collectAsState()
    val bleFastDiscovery by viewModel.bleFastDiscoveryEnabled.collectAsState()
    val autoResume by viewModel.autoResumeEnabled.collectAsState()
    val verifyChecksum by viewModel.verifyChecksumEnabled.collectAsState()
    val highSpeedMode by viewModel.highSpeedMode.collectAsState()
    val deviceAlias by viewModel.deviceAlias.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()
    val updateInfo by viewModel.updateInfo.collectAsState()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsState()
    val hasCheckedUpdate by viewModel.hasCheckedUpdate.collectAsState()

    var showAppearance by remember { mutableStateOf(false) }
    var showAliasDialog by remember { mutableStateOf(false) }
    var aliasDraft by remember(deviceAlias) { mutableStateOf(deviceAlias) }
    var batteryExempt by remember { mutableStateOf(BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)) }

    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.setReceiveDestination(uri)
        }
    }

    val batteryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        batteryExempt = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)
    }

    if (showAliasDialog) {
        AlertDialog(
            onDismissRequest = { showAliasDialog = false },
            title = { Text("Device display name") },
            text = {
                OutlinedTextField(
                    value = aliasDraft,
                    onValueChange = { aliasDraft = it.take(30) },
                    label = { Text("Custom alias") },
                    placeholder = { Text(android.os.Build.MODEL ?: "Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_alias_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setDeviceAlias(aliasDraft.trim())
                        showAliasDialog = false
                    },
                    modifier = Modifier.testTag("settings_alias_save_button"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.setDeviceAlias("")
                    aliasDraft = ""
                    showAliasDialog = false
                }) { Text("Reset") }
            },
        )
    }

    if (showAppearance) {
        AppearanceSheet(
            themeState = themeState,
            themePrefs = themePrefs,
            scope = scope,
            onDismiss = { showAppearance = false },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            title = { Text("Settings", style = MaterialTheme.typography.titleLarge) },
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Identity
            item {
                SectionLabel("This device")
                Spacer(Modifier.height(6.dp))
                SparkCard {
                    GroupedRow(
                        title = thisDeviceName,
                        subtitle = if (deviceAlias.isBlank()) "Default hardware name · tap to customize" else "Custom alias visible to nearby peers",
                        leadingIcon = Icons.Filled.Edit,
                        leadingTint = BeaconColors.thisDevice,
                        onClick = {
                            aliasDraft = deviceAlias
                            showAliasDialog = true
                        },
                        showDivider = true,
                        modifier = Modifier.testTag("settings_alias_row"),
                    )
                    GroupedRow(
                        title = "Trusted devices",
                        subtitle = "Skip PIN confirmations for recognized peers",
                        leadingIcon = Icons.Filled.DevicesOther,
                        leadingTint = BeaconColors.peerDevice,
                        onClick = onTrustedDevices,
                        modifier = Modifier.testTag("settings_trusted_devices_row"),
                    )
                }
            }

            // Connection & Reliability
            item {
                SectionLabel("Connection & reliability")
                Spacer(Modifier.height(6.dp))
                SparkCard {
                    GroupedRow(
                        title = "Auto-resume transfers",
                        subtitle = "Keep partial chunks so dropped links continue where they left off",
                        leadingIcon = Icons.Filled.Restore,
                        leadingTint = BeaconColors.verify,
                        showChevron = false,
                        showDivider = true,
                        trailing = {
                            Switch(
                                checked = autoResume,
                                onCheckedChange = { viewModel.setAutoResumeEnabled(it) },
                                modifier = Modifier.testTag("settings_autoresume_switch"),
                            )
                        },
                    )
                    GroupedRow(
                        title = "CRC32 integrity check",
                        subtitle = "Verify every file byte-for-byte with receiver acknowledgement",
                        leadingIcon = Icons.Filled.Shield,
                        leadingTint = BeaconColors.success,
                        showChevron = false,
                        showDivider = true,
                        trailing = {
                            Switch(
                                checked = verifyChecksum,
                                onCheckedChange = { viewModel.setVerifyChecksumEnabled(it) },
                                modifier = Modifier.testTag("settings_checksum_switch"),
                            )
                        },
                    )
                    GroupedRow(
                        title = "High-speed 5 GHz default",
                        subtitle = "Prefer 5 GHz Direct groups when creating QR pairing codes",
                        leadingIcon = Icons.Filled.Bolt,
                        leadingTint = BeaconColors.peerDevice,
                        showChevron = false,
                        showDivider = true,
                        trailing = {
                            Switch(
                                checked = highSpeedMode,
                                onCheckedChange = { viewModel.setHighSpeedMode(it) },
                                modifier = Modifier.testTag("settings_highspeed_switch"),
                            )
                        },
                    )
                    GroupedRow(
                        title = "Fast BLE discovery",
                        subtitle = "Advertise and spot nearby Sharing Plus devices immediately",
                        leadingIcon = Icons.Filled.Bluetooth,
                        leadingTint = BeaconColors.thisDevice,
                        showChevron = false,
                        showDivider = true,
                        trailing = {
                            Switch(
                                checked = bleFastDiscovery,
                                onCheckedChange = { viewModel.setBleFastDiscoveryEnabled(it) },
                                modifier = Modifier.testTag("settings_ble_switch"),
                            )
                        },
                    )
                    GroupedRow(
                        title = "Background reliability",
                        subtitle = if (batteryExempt) "Unrestricted battery access enabled" else "Allow exemption to prevent random drops when screen locks",
                        leadingIcon = Icons.Filled.BatteryChargingFull,
                        leadingTint = if (batteryExempt) BeaconColors.success else BeaconColors.peerDevice,
                        showChevron = !batteryExempt,
                        trailing = if (batteryExempt) {
                            { StatusPill(label = "Active", color = BeaconColors.success, icon = Icons.Filled.Check) }
                        } else null,
                        onClick = if (!batteryExempt) {
                            {
                                runCatching {
                                    batteryLauncher.launch(BatteryOptimizationHelper.requestExemption(context))
                                }.onFailure {
                                    batteryLauncher.launch(BatteryOptimizationHelper.openBatterySettingsFallback())
                                }
                            }
                        } else null,
                        modifier = Modifier.testTag("settings_battery_row"),
                    )
                }
            }

            // Storage & Appearance
            item {
                SectionLabel("Storage & appearance")
                Spacer(Modifier.height(6.dp))
                SparkCard {
                    GroupedRow(
                        title = "Save destination",
                        subtitle = viewModel.receiveDestinationLabel(receiveTreeUri),
                        leadingIcon = Icons.Filled.Folder,
                        leadingTint = BeaconColors.peerDevice,
                        onClick = { folderLauncher.launch(null) },
                        showDivider = true,
                        trailing = if (receiveTreeUri != null) {
                            {
                                TextButton(onClick = { viewModel.setReceiveDestination(null) }) {
                                    Text("Reset")
                                }
                            }
                        } else null,
                        modifier = Modifier.testTag("settings_storage_row"),
                    )
                    GroupedRow(
                        title = "Appearance",
                        subtitle = "${themeState.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }} · ${themeState.paletteStyle.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }}",
                        leadingIcon = Icons.Filled.Palette,
                        leadingTint = BeaconColors.verify,
                        onClick = { showAppearance = true },
                        modifier = Modifier.testTag("settings_appearance_row"),
                    )
                }
            }

            // About & Updates
            item {
                SectionLabel("About")
                Spacer(Modifier.height(6.dp))
                SparkCard {
                    GroupedRow(
                        title = "Sharing Plus",
                        subtitle = "Version $versionName · Offline P2P Relay Engine v2",
                        leadingIcon = Icons.Filled.Info,
                        leadingTint = BeaconColors.thisDevice,
                        showChevron = false,
                        showDivider = true,
                    )
                    GroupedRow(
                        title = "Check for updates",
                        subtitle = when {
                            isCheckingUpdate -> "Checking GitHub releases…"
                            updateInfo != null -> "Update ${updateInfo!!.versionName} available"
                            hasCheckedUpdate -> "You are up to date"
                            else -> "Tap to check latest release"
                        },
                        leadingIcon = Icons.Filled.SystemUpdate,
                        leadingTint = if (updateInfo != null) BeaconColors.success else BeaconColors.linkIdle,
                        onClick = {
                            val info = updateInfo
                            if (info != null) {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.releaseUrl)))
                            } else {
                                viewModel.checkForUpdate()
                            }
                        },
                        trailing = if (isCheckingUpdate) {
                            { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                        } else null,
                        modifier = Modifier.testTag("settings_update_row"),
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun AppearanceSheet(
    themeState: ThemeState,
    themePrefs: ThemePrefs,
    scope: CoroutineScope,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Appearance", style = MaterialTheme.typography.headlineSmall)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Theme mode", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeState.themeMode == mode,
                            onClick = { scope.launch { themePrefs.setThemeMode(mode) } },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Accent palette", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SwatchDot(
                        label = "Relay",
                        color = DefaultSeed,
                        selected = themeState.colorSource == ColorSource.DEFAULT,
                        onClick = { scope.launch { themePrefs.setColorSource(ColorSource.DEFAULT) } },
                    )
                    SwatchDot(
                        label = "Dynamic",
                        color = MaterialTheme.colorScheme.primary,
                        selected = themeState.colorSource == ColorSource.MATERIAL_YOU,
                        onClick = { scope.launch { themePrefs.setColorSource(ColorSource.MATERIAL_YOU) } },
                    )
                    CuratedSeeds.forEach { (source, seed) ->
                        SwatchDot(
                            label = CuratedNames[source] ?: "Color",
                            color = seed,
                            selected = themeState.colorSource == source,
                            onClick = { scope.launch { themePrefs.setColorSource(source) } },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Palette style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        PaletteStyleOpt.TONAL_SPOT,
                        PaletteStyleOpt.VIBRANT,
                        PaletteStyleOpt.EXPRESSIVE,
                        PaletteStyleOpt.NEUTRAL,
                        PaletteStyleOpt.FIDELITY,
                    ).forEach { style ->
                        FilterChip(
                            selected = themeState.paletteStyle == style,
                            onClick = { scope.launch { themePrefs.setPaletteStyle(style) } },
                            label = { Text(style.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Ambient background glow", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = themeState.useBackgroundEffects,
                    onCheckedChange = { scope.launch { themePrefs.setUseBackgroundEffects(it) } },
                )
            }

            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Done")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SwatchDot(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(color, CircleShape)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.25f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
