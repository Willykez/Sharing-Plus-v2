package com.willyshare.willykez.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.willyshare.willykez.R

/**
 * Sonar pulse radar hub backed by our generated aura illustration and smooth concentric rings.
 */
@Composable
fun RadarBeacon(
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 196.dp,
    active: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "radar")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        val previewPainter = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_device_aura_1798146472500)
        } else null
        AsyncImage(
            model = R.drawable.img_device_aura_1798146472500,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .alpha(if (active) 0.55f else 0.25f),
        )

        if (active) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxR = this.size.minDimension / 2f
                repeat(3) { i ->
                    val t = (pulse + i / 3f) % 1f
                    drawCircle(
                        color = color.copy(alpha = (1f - t) * 0.45f),
                        radius = maxR * (0.28f + t * 0.7f),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(68.dp)
                .background(
                    Brush.radialGradient(listOf(color.copy(alpha = 0.92f), color.copy(alpha = 0.72f))),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
        }
    }
}
