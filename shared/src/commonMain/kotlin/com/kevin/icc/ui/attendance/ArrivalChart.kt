package com.kevin.icc.ui.attendance

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import com.kevin.icc.domain.model.ArrivalBucket
import com.kevin.icc.ui.components.topRoundedBarPath

/** Simple bar chart of arrivals per time bucket, with the peak highlighted. */
@Composable
fun ArrivalChart(
    buckets: List<ArrivalBucket>,
    modifier: Modifier = Modifier
) {
    val max = buckets.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    val peak = buckets.maxByOrNull { it.count }
    val barColor = MaterialTheme.colorScheme.primary
    val peakColor = MaterialTheme.colorScheme.tertiary
    val axisColor = MaterialTheme.colorScheme.outlineVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    
    // Animation progress for the bars
    var animationPlayed by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (animationPlayed) 1f else 0f,
        animationSpec = tween(durationMillis = 1000)
    )
    
    LaunchedEffect(Unit) {
        animationPlayed = true
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        peak?.let {
            Text(
                "Pic : ${it.count} arrivée(s) vers ${it.time}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.tertiary
            )
        }

        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            if (buckets.isEmpty()) return@Canvas
            val gap = 4f
            val barWidth = (size.width - gap * (buckets.size - 1)) / buckets.size
            val baseline = size.height
            val radius = (barWidth * 0.4f).coerceAtMost(6f)

            // Subtle quarter gridlines behind the bars.
            for (q in 1..3) {
                val y = baseline * q / 4f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }

            buckets.forEachIndexed { i, bucket ->
                val h = (bucket.count.toFloat() / max) * (size.height - 8f) * progress
                if (h <= 0.5f) return@forEachIndexed
                val x = i * (barWidth + gap)
                val top = baseline - h
                val accent = if (bucket === peak) peakColor else barColor
                drawPath(
                    topRoundedBarPath(x, top, barWidth, baseline, radius),
                    brush = Brush.verticalGradient(
                        colors = listOf(accent, accent.copy(alpha = 0.5f)),
                        startY = top,
                        endY = baseline
                    )
                )
            }
            // baseline axis
            drawLine(
                axisColor,
                Offset(0f, baseline - 1f),
                Offset(size.width, baseline - 1f),
                strokeWidth = 1.5f
            )
        }

        // First / middle / last time labels
        if (buckets.size >= 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(buckets.first().time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(buckets[buckets.size / 2].time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(buckets.last().time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
