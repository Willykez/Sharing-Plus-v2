@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DevicesOther
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.ui.components.EmptyState
import com.willyshare.willykez.ui.components.GroupedRow
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.util.RecentDevicesStore
import java.text.DateFormat
import java.util.Date

/**
 * Trust/untrust and forgetting was previously only reachable one device at a time, buried in
 * Send's recent-devices list (a star icon next to each row) - there was nowhere to see the
 * whole remembered set at once or clean it up. This is that place.
 */
@Composable
fun TrustedDevicesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var devices by remember { mutableStateOf(RecentDevicesStore.load(context)) }

    fun refresh() {
        devices = RecentDevicesStore.load(context)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Trusted devices") },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            },
        )

        if (devices.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.DevicesOther,
                title = "No remembered devices",
                body = "Devices you've connected to show up here, where you can mark them trusted to skip the confirm step next time, or forget them.",
                modifier = Modifier.fillMaxSize().padding(top = 64.dp),
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(devices, key = { it.address }) { device ->
                    SparkCard {
                        GroupedRow(
                            title = device.name,
                            subtitle = "Last connected ${DateFormat.getDateInstance(DateFormat.SHORT).format(Date(device.lastConnectedMs))}",
                            leadingIcon = Icons.Filled.Smartphone,
                            showChevron = false,
                            trailing = {
                                Row {
                                    IconButton(onClick = {
                                        RecentDevicesStore.setTrusted(context, device.address, !device.trusted)
                                        refresh()
                                    }) {
                                        Icon(
                                            if (device.trusted) Icons.Filled.Star else Icons.Filled.StarBorder,
                                            contentDescription = if (device.trusted) "Trusted - tap to untrust" else "Not trusted - tap to trust",
                                            tint = if (device.trusted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = {
                                        RecentDevicesStore.forget(context, device.address)
                                        refresh()
                                    }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Forget", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
