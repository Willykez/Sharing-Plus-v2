@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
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
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.ui.theme.CuratedNames
import com.willyshare.willykez.ui.theme.CuratedSeeds
import com.willyshare.willykez.ui.theme.DefaultSeed
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(viewModel: PulseViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themePrefs = remember { ThemePrefs(context) }
    val themeState by themePrefs.state.collectAsState(initial = ThemeState())

    val receiveTreeUri by viewModel.receiveTreeUri.collectAsState()
    val bleFastDiscovery by viewModel.bleFastDiscoveryEnabled.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()
    val updateInfo by viewModel.updateInfo.collectAsState()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsState()
    val hasCheckedUpdate by viewModel.hasCheckedUpdate.collectAsState()

    var showAppearance by remember { mutableStateOf(false) }

    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            viewModel.setReceiveDestination(uri)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Settings") })

        if (showAppearance) {
            AppearanceSheet(
                themeState = themeState,
                themePrefs = themePrefs,
                scope = scope,
                onDismiss = { showAppearance = false },
            )
        }

        LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            item {
                SectionLabel("This device")
                SparkCard { GroupedRow(title = thisDeviceName, subtitle = "Visible name to nearby devices", showChevron = false) }
            }

            item {
                SectionLabel("Appearance")
                SparkCard {
                    GroupedRow(
                        title = "Theme & colors",
                        subtitle = "Mode, palette, and background effects",
                        leadingIcon = Icons.Filled.Palette,
                        onClick = { showAppearance = true },
                    )
                }
            }

            item {
                SectionLabel("Transfers")
                SparkCard {
                    GroupedRow(
                        title = "Save received files to",
                        subtitle = viewModel.receiveDestinationLabel(receiveTreeUri),
                        leadingIcon = Icons.Filled.Folder,
                        onClick = { folderLauncher.launch(null) },
                    )
                    GroupedRow(
                        title = "Fast discovery",
                        subtitle = "Use Bluetooth to find devices faster",
                        leadingIcon = Icons.Filled.Bluetooth,
                        showChevron = false,
                        trailing = {
                            Switch(checked = bleFastDiscovery, onCheckedChange = { viewModel.setBleFastDiscoveryEnabled(it) })
                        },
                    )
                }
            }

            item {
                SectionLabel("About")
                SparkCard {
                    GroupedRow(
                        title = "Version",
                        subtitle = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "\u2013",
                        leadingIcon = Icons.Filled.Info,
                        showChevron = false,
                    )
                    GroupedRow(
                        title = when {
                            isCheckingUpdate -> "Checking\u2026"
                            updateInfo != null -> "Update available: ${updateInfo!!.versionName}"
                            hasCheckedUpdate -> "You're up to date"
                            else -> "Check for updates"
                        },
                        leadingIcon = Icons.Filled.SystemUpdate,
                        onClick = {
                            val info = updateInfo
                            if (info != null) {
                                context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(info.releaseUrl)))
                            } else {
                                viewModel.checkForUpdate()
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceSheet(
    themeState: ThemeState,
    themePrefs: ThemePrefs,
    scope: kotlinx.coroutines.CoroutineScope,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Text("Appearance", style = MaterialTheme.typography.headlineSmall)
            }

            item {
                SectionLabel("Theme mode")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeState.themeMode == mode,
                            onClick = { scope.launch { themePrefs.setThemeMode(mode) } },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }

            item {
                SectionLabel("Color")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ColorSwatch(
                        color = BeaconColors.thisDevice,
                        label = "Material You",
                        selected = themeState.colorSource == ColorSource.MATERIAL_YOU,
                        gradientEdges = true,
                        onClick = { scope.launch { themePrefs.setColorSource(ColorSource.MATERIAL_YOU) } },
                    )
                    ColorSwatch(
                        color = DefaultSeed,
                        label = "Signal",
                        selected = themeState.colorSource == ColorSource.DEFAULT,
                        onClick = { scope.launch { themePrefs.setColorSource(ColorSource.DEFAULT) } },
                    )
                    CuratedSeeds.forEach { (source, color) ->
                        ColorSwatch(
                            color = color,
                            label = CuratedNames[source].orEmpty(),
                            selected = themeState.colorSource == source,
                            onClick = { scope.launch { themePrefs.setColorSource(source) } },
                        )
                    }
                }
            }

            item {
                SectionLabel("Palette style")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PaletteStyleOpt.entries.forEach { style ->
                        FilterChip(
                            selected = themeState.paletteStyle == style,
                            onClick = { scope.launch { themePrefs.setPaletteStyle(style) } },
                            label = { Text(style.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }

            item {
                SectionLabel("Background")
                SparkCard {
                    GroupedRow(
                        title = "Ambient glow",
                        subtitle = "Soft color wash behind screens",
                        showChevron = false,
                        trailing = { Switch(checked = themeState.useGradient, onCheckedChange = { scope.launch { themePrefs.setUseGradient(it) } }) },
                    )
                    GroupedRow(
                        title = "Motion",
                        subtitle = "Let the glow drift slowly",
                        showChevron = false,
                        trailing = { Switch(checked = themeState.useBackgroundEffects, onCheckedChange = { scope.launch { themePrefs.setUseBackgroundEffects(it) } }) },
                    )
                }
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Text("Intensity", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = themeState.shadingIntensity,
                        onValueChange = { v -> scope.launch { themePrefs.setShadingIntensity(v) } },
                        valueRange = 0f..1.5f,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(color: androidx.compose.ui.graphics.Color, label: String, selected: Boolean, onClick: () -> Unit, gradientEdges: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (gradientEdges) Brush.sweepGradient(listOf(BeaconColors.thisDevice, BeaconColors.peerDevice, BeaconColors.thisDevice))
                    else Brush.linearGradient(listOf(color, color))
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White)
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.size(width = 64.dp, height = 28.dp))
    }
}
