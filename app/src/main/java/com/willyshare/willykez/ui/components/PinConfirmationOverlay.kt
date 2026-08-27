package com.willyshare.willykez.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.theme.ReadoutStyle
import com.willyshare.willykez.ui.theme.SparkShapes

/**
 * Mounted once above the whole nav host - [pending] can go non-null regardless of which screen
 * is on top, since it's driven by an inbound socket connection, not navigation. Two entirely
 * different presentations share one composable because they're the same *moment* (the match
 * code) seen from either side of it:
 *  - isIncoming: someone connected TO us - an active Confirm/Decline gate.
 *  - !isIncoming: we dialed out - a passive "waiting on them" display with a Cancel escape.
 */
@Composable
fun PinConfirmationOverlay(pending: PulseViewModel.PendingPinConfirmation?, viewModel: PulseViewModel) {
    AnimatedVisibility(
        visible = pending != null,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 6 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 6 }),
    ) {
        val state = pending ?: return@AnimatedVisibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, SparkShapes.extraLarge)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = Modifier.height(4.dp).fillMaxWidth(0.15f).background(MaterialTheme.colorScheme.outlineVariant, SparkShapes.extraSmall))
                Spacer(Modifier.height(20.dp))

                SignalLink(
                    state = com.willyshare.willykez.ui.LinkState.CONNECTED,
                    peerLabel = state.peerLabel,
                    thisLabel = "This device",
                )

                Spacer(Modifier.height(24.dp))

                Text(
                    text = if (state.isIncoming) "${state.peerLabel} wants to ${if (state.isPullIntent) "pull your files" else "share files"}"
                    else "Waiting for ${state.peerLabel}\u2026",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Confirm this code matches on both screens",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(20.dp))

                Text(
                    text = state.pin,
                    style = ReadoutStyle.copy(fontSize = 44.sp, letterSpacing = 10.sp),
                    color = MaterialTheme.colorScheme.primary,
                )

                Spacer(Modifier.height(28.dp))

                if (state.isIncoming) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.respondToPinConfirmation(false) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Decline") }
                        Button(
                            onClick = { viewModel.respondToPinConfirmation(true) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) { Text("Confirm") }
                    }
                } else {
                    TextButton(onClick = { viewModel.cancelPendingHandshake() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}
