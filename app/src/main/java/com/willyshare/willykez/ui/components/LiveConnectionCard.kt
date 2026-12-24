package com.willyshare.willykez.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.core.LinkState
import com.willyshare.willykez.core.SessionPhase
import com.willyshare.willykez.core.TransferDirection
import com.willyshare.willykez.core.TransportKind
import com.willyshare.willykez.ui.theme.BeaconColors

enum class FlowDirection { NONE, TO_PEER, FROM_PEER }

/**
 * Animated dual-beacon bridge encoding live session phase, direction, and transport link.
 */
@Composable
fun LiveConnectionCard(
    phase: SessionPhase,
    thisLabel: String,
    peerLabel: String,
    transport: TransportKind,
    direction: TransferDirection,
    subtitle: String,
    modifier: Modifier = Modifier,
    sessionBadge: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val accent = when (phase) {
        SessionPhase.IDLE -> BeaconColors.linkIdle
        SessionPhase.DISCOVERING -> BeaconColors.thisDevice
        SessionPhase.CONNECTING_P2P, SessionPhase.HANDSHAKING -> BeaconColors.peerDevice
        SessionPhase.CONNECTED, SessionPhase.PREPARING, SessionPhase.TRANSFERRING -> BeaconColors.thisDevice
        SessionPhase.RECONNECTING -> BeaconColors.peerDevice
        SessionPhase.VERIFYING -> BeaconColors.verify
        SessionPhase.PAUSED -> BeaconColors.peerDevice
        SessionPhase.COMPLETED -> BeaconColors.success
        SessionPhase.CANCELLED -> BeaconColors.linkIdle
        SessionPhase.FAILED -> BeaconColors.danger
    }

    val phaseLabel = when (phase) {
        SessionPhase.IDLE -> "Standby"
        SessionPhase.DISCOVERING -> "Scanning"
        SessionPhase.CONNECTING_P2P -> "Linking"
        SessionPhase.HANDSHAKING -> "Verify PIN"
        SessionPhase.CONNECTED -> "Linked"
        SessionPhase.PREPARING -> "Preparing"
        SessionPhase.TRANSFERRING -> if (direction == TransferDirection.RECEIVE) "Receiving" else "Sending"
        SessionPhase.RECONNECTING -> "Reconnecting"
        SessionPhase.VERIFYING -> "Verifying"
        SessionPhase.PAUSED -> "Paused"
        SessionPhase.COMPLETED -> "Verified"
        SessionPhase.CANCELLED -> "Cancelled"
        SessionPhase.FAILED -> "Interrupted"
    }

    val flowDir = when (direction) {
        TransferDirection.SEND -> FlowDirection.TO_PEER
        TransferDirection.RECEIVE -> FlowDirection.FROM_PEER
        TransferDirection.NONE -> FlowDirection.NONE
    }

    val linkState = when (phase) {
        SessionPhase.IDLE, SessionPhase.DISCOVERING -> LinkState.IDLE
        SessionPhase.CONNECTING_P2P, SessionPhase.HANDSHAKING, SessionPhase.RECONNECTING -> LinkState.RESOLVING
        SessionPhase.PREPARING, SessionPhase.TRANSFERRING, SessionPhase.VERIFYING -> LinkState.TRANSFERRING
        else -> LinkState.CONNECTED
    }

    AccentHeroCard(accent = accent, modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    label = phaseLabel,
                    color = accent,
                    showDot = phase != SessionPhase.COMPLETED && phase != SessionPhase.FAILED,
                    icon = when (phase) {
                        SessionPhase.COMPLETED -> Icons.Filled.CheckCircle
                        SessionPhase.VERIFYING -> Icons.Filled.Shield
                        SessionPhase.RECONNECTING -> Icons.Filled.Refresh
                        SessionPhase.FAILED -> Icons.Filled.ErrorOutline
                        else -> null
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (transport != TransportKind.NONE) {
                        StatusPill(
                            label = transport.label,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            icon = if (transport == TransportKind.WIFI_DIRECT_5GHZ) Icons.Filled.Bolt else null,
                        )
                    }
                    if (!sessionBadge.isNullOrBlank()) {
                        Text(
                            text = "#$sessionBadge",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DeviceEndpointNode(
                    label = thisLabel,
                    sublabel = "This device",
                    color = if (phase == SessionPhase.IDLE) BeaconColors.linkIdle else BeaconColors.thisDevice,
                    modifier = Modifier.weight(0.32f),
                    alignEnd = false,
                )
                AnimatedSignalBridge(
                    state = linkState,
                    direction = flowDir,
                    accent = accent,
                    modifier = Modifier.weight(0.36f).height(28.dp),
                )
                DeviceEndpointNode(
                    label = peerLabel,
                    sublabel = if (phase == SessionPhase.IDLE) "No peer" else "Peer",
                    color = when (phase) {
                        SessionPhase.IDLE -> BeaconColors.linkIdle
                        SessionPhase.FAILED -> BeaconColors.danger
                        else -> BeaconColors.peerDevice
                    },
                    modifier = Modifier.weight(0.32f),
                    alignEnd = true,
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DeviceEndpointNode(
    label: String,
    sublabel: String,
    color: Color,
    modifier: Modifier = Modifier,
    alignEnd: Boolean,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(color.copy(alpha = 0.16f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = sublabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
fun AnimatedSignalBridge(
    state: LinkState,
    direction: FlowDirection,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "signal-bridge")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "bridge-phase",
    )

    Canvas(modifier = modifier) {
        val y = size.height / 2f
        val startX = 2.dp.toPx()
        val endX = size.width - 2.dp.toPx()
        when (state) {
            LinkState.IDLE -> {
                drawLine(
                    color = BeaconColors.linkIdle.copy(alpha = 0.4f),
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f),
                )
            }
            LinkState.RESOLVING -> {
                drawLine(
                    color = accent.copy(alpha = 0.85f),
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), -phase * 24f),
                )
            }
            LinkState.CONNECTED -> {
                drawLine(
                    brush = Brush.horizontalGradient(listOf(BeaconColors.thisDevice, BeaconColors.peerDevice)),
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            LinkState.TRANSFERRING -> {
                drawLine(
                    brush = Brush.horizontalGradient(listOf(BeaconColors.thisDevice, BeaconColors.peerDevice)),
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                repeat(3) { idx ->
                    val local = (phase + idx / 3f) % 1f
                    val t = if (direction == FlowDirection.FROM_PEER) 1f - local else local
                    val x = startX + (endX - startX) * t
                    drawCircle(
                        color = accent.copy(alpha = 0.35f),
                        radius = 7.dp.toPx(),
                        center = Offset(x, y),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.dp.toPx(),
                        center = Offset(x, y),
                    )
                }
            }
        }
    }
}

/** Compact legacy-compatible bridge used inside overlays. */
@Composable
fun SignalLink(
    state: LinkState,
    peerLabel: String,
    modifier: Modifier = Modifier,
    thisLabel: String = "This device",
    direction: FlowDirection = FlowDirection.NONE,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(modifier = Modifier.size(10.dp).background(BeaconColors.thisDevice, CircleShape))
        AnimatedSignalBridge(
            state = state,
            direction = direction,
            accent = BeaconColors.thisDevice,
            modifier = Modifier.weight(1f).height(20.dp),
        )
        Box(modifier = Modifier.size(10.dp).background(BeaconColors.peerDevice, CircleShape))
    }
}
