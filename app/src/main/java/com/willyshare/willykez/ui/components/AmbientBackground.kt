package com.willyshare.willykez.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.ui.theme.LocalSparkAmbiance
import kotlin.math.cos
import kotlin.math.sin

/** Subtle atmospheric gradient backdrop honoring theme ambiance settings. */
@Composable
fun AmbientBackground(modifier: Modifier = Modifier) {
    val ambiance = LocalSparkAmbiance.current
    if (!ambiance.useGradient) return

    val drift = if (ambiance.animate) {
        val transition = rememberInfiniteTransition(label = "ambient-drift")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2).toFloat(),
            animationSpec = infiniteRepeatable(tween(22_000, easing = LinearEasing), RepeatMode.Restart),
            label = "angle",
        )
        value
    } else 0f

    val intensity = (ambiance.shadingIntensity.coerceIn(0f, 1.5f)) * (if (ambiance.isDark) 0.14f else 0.08f)
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val tealCenter = Offset(
            x = w * (0.2f + 0.08f * cos(drift)),
            y = h * (0.12f + 0.05f * sin(drift)),
        )
        val amberCenter = Offset(
            x = w * (0.85f + 0.06f * sin(drift)),
            y = h * (0.82f + 0.05f * cos(drift)),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(BeaconColors.thisDevice.copy(alpha = intensity), Color.Transparent),
                center = tealCenter,
                radius = w * 0.85f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(BeaconColors.peerDevice.copy(alpha = intensity * 0.72f), Color.Transparent),
                center = amberCenter,
                radius = w * 0.75f,
            ),
        )
    }
}
