package com.kevin.icc.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

data class BarDatum(val label: String, val value: Int)

/** Reusable vertical bar chart with labels under each bar and the peak highlighted. */
@Composable
fun BarChart(
    data: List<BarDatum>,
    modifier: Modifier = Modifier,
    barHeight: Int = 160
) {
    if (data.isEmpty()) return
    val max = data.maxOf { it.value }.coerceAtLeast(1)
    val peakIndex = data.indexOfFirst { it.value == data.maxOf { d -> d.value } }
    val barColor = MaterialTheme.colorScheme.primary
    val peakColor = com.kevin.icc.ui.theme.IccColors.Navy

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Value labels on top of bars
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            data.forEach { d ->
                Text(
                    d.value.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Canvas(Modifier.fillMaxWidth().height(barHeight.dp)) {
            val gap = 12f
            val barWidth = (size.width - gap * (data.size - 1)) / data.size
            data.forEachIndexed { i, d ->
                val h = (d.value.toFloat() / max) * (size.height - 4f)
                val x = i * (barWidth + gap)
                drawRect(
                    color = if (i == peakIndex) peakColor else barColor,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barWidth, h)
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
