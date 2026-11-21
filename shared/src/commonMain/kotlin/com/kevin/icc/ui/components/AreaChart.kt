package com.kevin.icc.ui.components

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Premium filled line/area chart: a smooth (cubic) curve that rises in on first render,
 * a soft gradient fill underneath, a light baseline grid, haloed points and an emphasised
 * last point (the "now" value).
 */
@Composable
fun AreaChart(
    points: List<BarDatum>,
    modifier: Modifier = Modifier,
    heightDp: Int = 150
) {
    if (points.isEmpty()) return
    val max = points.maxOf { it.value }.coerceAtLeast(1)
    val line = MaterialTheme.colorScheme.primary
    val fillTop = line.copy(alpha = 0.32f)
    val fillBottom = line.copy(alpha = 0.02f)
    val dotColor = com.kevin.icc.ui.theme.statusPalette.chartAccent
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val haloColor = MaterialTheme.colorScheme.surface

    var played by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = tween(durationMillis = 1000, easing = EaseOutCubic),
        label = "areaRise"
    )
    LaunchedEffect(points) { played = true }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(heightDp.dp)) {
            val n = points.size
            val stepX = if (n > 1) size.width / (n - 1) else 0f
            val usableH = size.height - 8f
            fun px(i: Int) = i * stepX
            // Values rise from the baseline as `progress` animates 0 -> 1.
            fun py(v: Int): Float {
                val target = size.height - (v.toFloat() / max) * usableH
                return size.height - (size.height - target) * progress
            }

            // Light grid (quarters).
            for (q in 1..3) {
                val y = size.height * q / 4f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }

            val offsets = points.mapIndexed { i, p -> Offset(px(i), py(p.value)) }

            if (n == 1) {
                drawCircle(dotColor, radius = 5f, center = offsets[0])
                return@Canvas
            }

            val linePath = smoothLinePath(offsets)
            // Fill = the curve closed down to the baseline.
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(px(n - 1), size.height)
                lineTo(px(0), size.height)
                close()
            }
            drawPath(fillPath, brush = Brush.verticalGradient(listOf(fillTop, fillBottom)))
            drawPath(linePath, color = line, style = Stroke(width = 3.5f))

            // Points: white halo + coloured dot; the last point is emphasised.
            offsets.forEachIndexed { i, o ->
                val isLast = i == offsets.lastIndex
                if (isLast) {
                    drawCircle(line.copy(alpha = 0.20f), radius = 11f, center = o)
                    drawCircle(haloColor, radius = 6.5f, center = o)
                    drawCircle(line, radius = 4.5f, center = o)
                } else {
                    drawCircle(haloColor, radius = 5f, center = o)
                    drawCircle(dotColor, radius = 3f, center = o)
                }
            }
        }
        if (points.size >= 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(points.first().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(points.last().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
