package com.willyshare.willykez.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.willyshare.willykez.R
import com.willyshare.willykez.ui.components.GroupedRow
import com.willyshare.willykez.ui.components.SparkCard
import com.willyshare.willykez.ui.components.StatusPill
import com.willyshare.willykez.ui.theme.BeaconColors

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            StatusPill(label = "Direct · Offline · Verified", color = BeaconColors.thisDevice, showDot = true)
            Spacer(Modifier.height(18.dp))

            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_onboarding_hero_1798146474697)
            } else null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer),
            ) {
                AsyncImage(
                    model = R.drawable.img_onboarding_hero_1798146474697,
                    contentDescription = "Direct device-to-device transfer illustration",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(Modifier.height(26.dp))
            Text(
                text = "Sharing Plus",
                style = MaterialTheme.typography.displayMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Resilient peer-to-peer transfers over Wi-Fi Direct — zero internet, zero cloud, zero lost progress.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))

            SparkCard {
                GroupedRow(
                    title = "Resumable sessions",
                    subtitle = "Automatically recovers from brief link drops mid-transfer",
                    leadingIcon = Icons.Filled.Speed,
                    leadingTint = BeaconColors.thisDevice,
                    showChevron = false,
                    showDivider = true,
                )
                GroupedRow(
                    title = "Integrity verified",
                    subtitle = "Match-code pairing + CRC32 verification on every file",
                    leadingIcon = Icons.Filled.Shield,
                    leadingTint = BeaconColors.verify,
                    showChevron = false,
                    showDivider = true,
                )
                GroupedRow(
                    title = "100% offline",
                    subtitle = "BLE discovery + direct 5 GHz Wi-Fi Direct transfers",
                    leadingIcon = Icons.Filled.CloudOff,
                    leadingTint = BeaconColors.peerDevice,
                    showChevron = false,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().height(56.dp).testTag("onboarding_continue_button"),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BeaconColors.thisDevice),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Get started", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}
