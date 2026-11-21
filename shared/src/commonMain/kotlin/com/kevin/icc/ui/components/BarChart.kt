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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class BarDatum(val label: String, val value: Int)

/**
 * Premium vertical bar chart: top-rounded gradient bars that grow in on first render,
 * a subtle quarter grid, and the peak bar highlighted (colour + bold value).
 */
@Composable
fun BarChart(
    data: List<BarDatum>,
    modifier: Modifier = Modifier,
    barHeight: Int = 160
) {
    if (data.isEmpty()) return
    val maxValue = data.maxOf { it.value }
    val max = maxValue.coerceAtLeast(1)
    val peakIndex = data.indexOfFirst { it.value == maxValue }
    val barColor = MaterialTheme.colorScheme.primary
    val peakColor = com.kevin.icc.ui.theme.statusPalette.chartAccent
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

    var played by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = tween(durationMillis = 900, easing = EaseOutCubic),
        label = "barGrow"
    )
    LaunchedEffect(data) { played = true }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Value labels on top of bars (peak in accent + bold).
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            data.forEachIndexed { i, d ->
                Text(
                    d.value.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (i == peakIndex) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                    color = if (i == peakIndex) peakColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Canvas(Modifier.fillMaxWidth().height(barHeight.dp)) {
            val gap = 12f
            val barWidth = (size.width - gap * (data.size - 1)) / data.size
            val radius = barWidth * 0.30f

            // Subtle quarter gridlines behind the bars.
            for (q in 1..3) {
                val y = size.height * q / 4f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }

            data.forEachIndexed { i, d ->
                val full = (d.value.toFloat() / max) * (size.height - 4f)
                val h = full * progress
                if (h <= 0.5f) return@forEachIndexed
                val x = i * (barWidth + gap)
                val top = size.height - h
                val accent = if (i == peakIndex) peakColor else barColor
                val path = topRoundedBarPath(x, top, barWidth, size.height, radius)
                drawPath(
                    path,
                    brush = Brush.verticalGradient(
                        colors = listOf(accent, accent.copy(alpha = 0.5f)),
                        startY = top,
                        endY = size.height
                    )
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            data.forEach { d ->
                Text(
                    d.label,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
