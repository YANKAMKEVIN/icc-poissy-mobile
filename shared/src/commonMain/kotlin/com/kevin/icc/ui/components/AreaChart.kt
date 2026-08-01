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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Filled line/area chart over a time series (e.g. attendance per service). */
@Composable
fun AreaChart(
    points: List<BarDatum>,
    modifier: Modifier = Modifier,
    heightDp: Int = 150
) {
    if (points.isEmpty()) return
    val max = points.maxOf { it.value }.coerceAtLeast(1)
    val line = MaterialTheme.colorScheme.primary
    val fillTop = line.copy(alpha = 0.35f)
    val fillBottom = line.copy(alpha = 0.02f)
    val dotColor = com.kevin.icc.ui.theme.IccColors.Navy

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(heightDp.dp)) {
            val n = points.size
            val stepX = if (n > 1) size.width / (n - 1) else 0f
            val usableH = size.height - 6f
            fun px(i: Int) = i * stepX
            fun py(v: Int) = size.height - (v.toFloat() / max) * usableH

            val linePath = Path()
            val fillPath = Path()
            points.forEachIndexed { i, p ->
                val x = px(i); val y = py(p.value)
                if (i == 0) { linePath.moveTo(x, y); fillPath.moveTo(x, size.height); fillPath.lineTo(x, y) }
                else { linePath.lineTo(x, y); fillPath.lineTo(x, y) }
            }
            fillPath.lineTo(px(n - 1), size.height)
            fillPath.close()

            drawPath(fillPath, brush = Brush.verticalGradient(listOf(fillTop, fillBottom)))
            drawPath(linePath, color = line, style = Stroke(width = 3f))
            points.forEachIndexed { i, p ->
                drawCircle(dotColor, radius = 4f, center = Offset(px(i), py(p.value)))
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
