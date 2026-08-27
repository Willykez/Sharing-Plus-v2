package com.willyshare.willykez.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.ui.theme.LocalSparkAmbiance

/**
 * Two slow-drifting glows (this device's teal, the peer's amber) behind screen content -
 * a quiet, always-there echo of the two-signal motif, never sharp/animated enough to compete
 * with foreground content. Respects [com.willyshare.willykez.ui.theme.SparkAmbiance.animate]
 * (the "reduce motion" toggle): off dims to a static wash instead of vanishing outright.
 */
@Composable
fun AmbientBackground(modifier: Modifier = Modifier) {
    val ambiance = LocalSparkAmbiance.current
    val bg = MaterialTheme.colorScheme.background
    val intensity = ambiance.shadingIntensity.coerceIn(0f, 1.5f)

    val transition = rememberInfiniteTransition(label = "ambiance")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift"
    )
    val t = if (ambiance.animate) drift else 0.5f

    Canvas(modifier = modifier.background(bg)) {
        if (!ambiance.useGradient || intensity <= 0f) return@Canvas
        val w = size.width
        val h = size.height
        val alphaA = 0.16f * intensity
        val alphaB = 0.12f * intensity

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(BeaconColors.thisDevice.copy(alpha = alphaA), Color.Transparent),
                center = Offset(w * (0.15f + 0.10f * t), h * 0.18f),
                radius = w * 0.9f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(BeaconColors.peerDevice.copy(alpha = alphaB), Color.Transparent),
                center = Offset(w * (0.9f - 0.12f * t), h * (0.75f + 0.05f * t)),
                radius = w * 1.0f
            )
        )
    }
}
