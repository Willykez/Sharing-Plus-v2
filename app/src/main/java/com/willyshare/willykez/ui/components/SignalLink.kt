package com.willyshare.willykez.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.ui.LinkState
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.ui.theme.ChipShape

enum class FlowDirection { NONE, TO_PEER, FROM_PEER }

/**
 * The app's signature element: two device chips joined by a line whose treatment encodes
 * exactly what's happening between them - dashed/grey while searching, animating while an
 * address resolves, solid teal-to-amber once linked, and carrying flowing dots (in the real
 * transfer direction) while bytes are actually moving. Used compact on Dashboard and full-size
 * on Send/Receive/Transferring/the PIN overlay.
 */
@Composable
fun SignalLink(
    state: LinkState,
    peerLabel: String,
    modifier: Modifier = Modifier,
    thisLabel: String = "This device",
    direction: FlowDirection = FlowDirection.NONE,
    compact: Boolean = false,
) {
    val transition = rememberInfiniteTransition(label = "signal-link")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
        ) {
            DeviceChip(
                label = thisLabel,
                color = if (state == LinkState.IDLE) BeaconColors.linkIdle else BeaconColors.thisDevice,
                compact = compact,
                alignEnd = false,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (compact) 20.dp else 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(if (compact) 20.dp else 28.dp)) {
                    val y = size.height / 2f
                    val startX = 0f
                    val endX = size.width
                    when (state) {
                        LinkState.IDLE -> {
                            drawLine(
                                color = BeaconColors.linkIdle.copy(alpha = 0.5f),
                                start = Offset(startX, y), end = Offset(endX, y),
                                strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                            )
                        }
                        LinkState.RESOLVING -> {
                            drawLine(
                                color = BeaconColors.peerDeviceDim,
                                start = Offset(startX, y), end = Offset(endX, y),
                                strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), phase * 20f)
                            )
                        }
                        LinkState.CONNECTED -> {
                            drawLine(
                                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    listOf(BeaconColors.thisDevice, BeaconColors.peerDevice)
                                ),
                                start = Offset(startX, y), end = Offset(endX, y),
                                strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round,
                            )
                        }
                        LinkState.TRANSFERRING -> {
                            drawLine(
                                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    listOf(BeaconColors.thisDevice, BeaconColors.peerDevice)
                                ),
                                start = Offset(startX, y), end = Offset(endX, y),
                                strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round,
                            )
                            if (direction != FlowDirection.NONE) {
                                val dotColor = if (direction == FlowDirection.TO_PEER) BeaconColors.thisDevice else BeaconColors.peerDevice
                                repeat(3) { i ->
                                    val localPhase = (phase + i / 3f) % 1f
                                    val travel = if (direction == FlowDirection.TO_PEER) localPhase else 1f - localPhase
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.9f),
                                        radius = 3.dp.toPx(),
                                        center = Offset(startX + (endX - startX) * travel, y)
                                    )
                                    drawCircle(
                                        color = dotColor.copy(alpha = 0.4f),
                                        radius = 6.dp.toPx(),
                                        center = Offset(startX + (endX - startX) * travel, y)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            DeviceChip(
                label = peerLabel,
                color = when (state) {
                    LinkState.IDLE -> BeaconColors.linkIdle
                    LinkState.RESOLVING -> BeaconColors.peerDeviceDim
                    else -> BeaconColors.peerDevice
                },
                compact = compact,
                alignEnd = true,
            )
        }
    }
}

@Composable
private fun DeviceChip(label: String, color: Color, compact: Boolean, alignEnd: Boolean) {
    Row(
        modifier = Modifier
            .width(if (compact) 76.dp else 104.dp),
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
            Box(
                modifier = Modifier
                    .size(if (compact) 8.dp else 10.dp)
                    .background(color, shape = ChipShape)
            )
        }
    }
    // Label rendered separately below the dot for space efficiency at small sizes.
}

@Composable
fun SignalLinkWithLabels(
    state: LinkState,
    peerLabel: String,
    modifier: Modifier = Modifier,
    thisLabel: String = "This device",
    direction: FlowDirection = FlowDirection.NONE,
    caption: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        SignalLink(state = state, peerLabel = peerLabel, thisLabel = thisLabel, direction = direction)
        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(
                text = thisLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(104.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Box(modifier = Modifier.weight(1f))
            Text(
                text = peerLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(104.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End,
            )
        }
        caption?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}
