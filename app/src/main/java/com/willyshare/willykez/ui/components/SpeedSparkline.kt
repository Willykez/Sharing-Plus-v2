package com.willyshare.willykez.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.ui.theme.BeaconColors

/**
 * Live Canvas throughput sparkline rendered from rolling socket speed samples (MB/s).
 */
@Composable
fun SpeedSparkline(
    samplesMbPerSec: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = BeaconColors.thisDevice,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(72.dp)) {
        val width = size.width
        val height = size.height
        val gridLines = 3
        for (i in 1..gridLines) {
            val y = height * (i / (gridLines + 1f))
            drawLine(
                color = lineColor.copy(alpha = 0.08f),
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx(),
            )
        }
        if (samplesMbPerSec.isEmpty()) return@Canvas

        val pts = if (samplesMbPerSec.size == 1) listOf(samplesMbPerSec[0], samplesMbPerSec[0]) else samplesMbPerSec
        val maxVal = (pts.maxOrNull() ?: 1f).coerceAtLeast(1f) * 1.15f
        val stepX = width / (pts.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        pts.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = (value / maxVal).coerceIn(0f, 1f)
            val y = height - (normalized * (height - 10.dp.toPx())) - 5.dp.toPx()
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, height)
                fillPath.lineTo(x, y)
            } else {
                val prevX = (idx - 1) * stepX
                val prevNorm = (pts[idx - 1] / maxVal).coerceIn(0f, 1f)
                val prevY = height - (prevNorm * (height - 10.dp.toPx())) - 5.dp.toPx()
                val midX = (prevX + x) / 2f
                linePath.cubicTo(midX, prevY, midX, y, x, y)
                fillPath.cubicTo(midX, prevY, midX, y, x, y)
            }
        }
        fillPath.lineTo(width, height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.0f)),
                startY = 0f,
                endY = height,
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        val lastX = (pts.size - 1) * stepX
        val lastNorm = (pts.last() / maxVal).coerceIn(0f, 1f)
        val lastY = height - (lastNorm * (height - 10.dp.toPx())) - 5.dp.toPx()
        drawCircle(color = lineColor.copy(alpha = 0.3f), radius = 7.dp.toPx(), center = Offset(lastX, lastY))
        drawCircle(color = Color.White, radius = 3.dp.toPx(), center = Offset(lastX, lastY))
    }
}
