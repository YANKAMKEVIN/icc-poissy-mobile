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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kevin.icc.domain.model.ArrivalBucket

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
            buckets.forEachIndexed { i, bucket ->
                val h = (bucket.count.toFloat() / max) * (size.height - 8f) * progress
                val x = i * (barWidth + gap)
                val color = if (bucket === peak) peakColor else barColor
                drawRect(
                    color = color,
                    topLeft = Offset(x, baseline - h),
                    size = Size(barWidth, h)
                )
            }
            // baseline axis
            drawRect(
                color = axisColor,
                topLeft = Offset(0f, baseline - 1f),
                size = Size(size.width, 1.5f)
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
