package com.willyshare.willykez.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.willyshare.willykez.core.LinkState
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.ui.theme.ReadoutStyle

@Composable
fun PinConfirmationOverlay(
    pending: PulseViewModel.PendingPinConfirmation?,
    viewModel: PulseViewModel,
) {
    AnimatedVisibility(
        visible = pending != null,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 5 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 5 }),
    ) {
        val state = pending ?: return@AnimatedVisibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(12.dp).navigationBarsPadding(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, BeaconColors.verify.copy(alpha = 0.35f)),
                tonalElevation = 8.dp,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StatusPill(
                        label = if (state.isIncoming) "Incoming pairing request" else "Waiting for peer",
                        color = BeaconColors.verify,
                        icon = Icons.Filled.Shield,
                    )
                    Spacer(Modifier.height(18.dp))

                    SignalLink(
                        state = LinkState.CONNECTED,
                        peerLabel = state.peerLabel,
                        thisLabel = "This device",
                        direction = if (state.isPullIntent) FlowDirection.FROM_PEER else FlowDirection.TO_PEER,
                    )

                    Spacer(Modifier.height(20.dp))

                    Text(
                        text = if (state.isIncoming) {
                            "${state.peerLabel} wants to ${if (state.isPullIntent) "receive your queued files" else "send you files"}"
                        } else {
                            "Confirm on ${state.peerLabel}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Make sure this 4-digit match code appears on both screens",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.pin.forEach { digit ->
                            Surface(
                                modifier = Modifier.size(width = 58.dp, height = 68.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                border = BorderStroke(1.dp, BeaconColors.verify.copy(alpha = 0.4f)),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = digit.toString(),
                                        style = ReadoutStyle.copy(fontSize = 32.sp),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(26.dp))

                    if (state.isIncoming) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.respondToPinConfirmation(false) },
                                modifier = Modifier.weight(1f).height(52.dp),
                            ) { Text("Decline") }
                            Button(
                                onClick = { viewModel.respondToPinConfirmation(true) },
                                modifier = Modifier.weight(1f).height(52.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BeaconColors.thisDevice),
                            ) { Text("Accept & Verify", color = Color.White) }
                        }
                    } else {
                        TextButton(
                            onClick = { viewModel.cancelPendingHandshake() },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Cancel request", color = BeaconColors.danger)
                        }
                    }
                }
            }
        }
    }
}
