package com.kevin.icc.ui.components

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

enum class ChartKind { Bar, Area }

/** One selectable series in the enlarged chart view (e.g. "1er culte"). */
data class ChartSeries(val key: String, val label: String, val data: List<BarDatum>)

/**
 * Full-screen, high-readability view of a chart: big plot with a labelled value axis,
 * gridlines, every X label, the value printed on each bar/point, and a summary strip.
 * When several [series] are given, a chip selector lets the user switch series in place
 * (no need to close the dialog). Opened by tapping a compact chart card.
 */
@Composable
fun ChartDetailDialog(
    title: String,
    series: List<ChartSeries>,
    kind: ChartKind,
    onDismiss: () -> Unit,
    initialKey: String? = null,
    subtitle: String? = null,
    valueSuffix: String = ""
) {
    val safeSeries = series.ifEmpty { listOf(ChartSeries("empty", "", emptyList())) }
    var selectedKey by remember(safeSeries) { mutableStateOf(initialKey ?: safeSeries.first().key) }
    val current = safeSeries.firstOrNull { it.key == selectedKey } ?: safeSeries.first()
    val data = current.data
    val multi = safeSeries.size > 1
    val accent = if (multi) seriesAccent(current.key) else MaterialTheme.colorScheme.primary

    // Subtle fade + scale entrance.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val appear by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = EaseOutCubic),
        label = "dialogAppear"
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = appear
                scaleX = 0.98f + 0.02f * appear
                scaleY = 0.98f + 0.02f * appear
            },
            color = MaterialTheme.colorScheme.background
        ) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        val sub = subtitle ?: current.label.takeIf { multi && it.isNotBlank() }
                        if (sub != null) {
                            Text(
                                sub,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Fermer")
                    }
                }

                // In-place series selector (scrolls horizontally, no chip clipped).
                if (multi) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        safeSeries.forEach { s ->
                            ChartSeriesChip(s.label, s.key == selectedKey, seriesAccent(s.key)) { selectedKey = s.key }
                        }
                    }
                }

                if (data.isNotEmpty()) {
                    SummaryStrip(data, valueSuffix)
                }

                Box(Modifier.fillMaxWidth().weight(1f).padding(top = 12.dp), contentAlignment = Alignment.Center) {
                    if (data.isEmpty()) {
                        Text(
                            "Aucune donnée à afficher.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        DetailedChart(data = data, kind = kind, valueSuffix = valueSuffix, accent = accent)
                    }
                }
            }
        }
    }
}

/** Per-series accent so switching series gives an immediate visual cue. */
private fun seriesAccent(key: String): Color = when (key) {
    "first" -> Color(0xFF7C5CFC)   // violet
    "second" -> Color(0xFF0EA5A5)  // teal
    "ejp" -> Color(0xFFF59E0B)     // amber
    else -> com.kevin.icc.ui.theme.IccColors.Blue
}

@Composable
private fun ChartSeriesChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val bg = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = fg,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun SummaryStrip(data: List<BarDatum>, valueSuffix: String) {
    val total = data.sumOf { it.value }
    val avg = total / data.size
    val peak = data.maxBy { it.value }
    val low = data.minBy { it.value }
    // height(IntrinsicSize.Min) + fillMaxHeight so all four cells match the tallest
    // (Max/Min carry a date line that Total/Moyenne don't).
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SummaryCell("Total", "$total$valueSuffix", Modifier.weight(1f).fillMaxHeight())
        SummaryCell("Moyenne", "$avg$valueSuffix", Modifier.weight(1f).fillMaxHeight())
        SummaryCell("Max", "${peak.value}$valueSuffix", Modifier.weight(1f).fillMaxHeight(), hint = peak.label)
        SummaryCell("Min", "${low.value}$valueSuffix", Modifier.weight(1f).fillMaxHeight(), hint = low.label)
    }
}

@Composable
private fun SummaryCell(label: String, value: String, modifier: Modifier = Modifier, hint: String? = null) {
    Surface(
        modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(Modifier.padding(vertical = 10.dp, horizontal = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (hint != null) {
                Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun DetailedChart(data: List<BarDatum>, kind: ChartKind, valueSuffix: String, accent: Color) {
    val measurer = rememberTextMeasurer()
    val peakColor = com.kevin.icc.ui.theme.statusPalette.chartAccent
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val valueTextColor = MaterialTheme.colorScheme.onSurface
    val haloColor = MaterialTheme.colorScheme.surface
    val fillTop = accent.copy(alpha = 0.30f)
    val fillBottom = accent.copy(alpha = 0.02f)

    val maxValue = data.maxOf { it.value }
    val peakIndex = data.indexOfFirst { it.value == maxValue }
    val (niceMax, steps) = niceAxis(maxValue)

    var played by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = tween(durationMillis = 900, easing = EaseOutCubic),
        label = "detailChart"
    )
    LaunchedEffect(data, kind) { played = true }

    val axisStyle = TextStyle(color = axisTextColor, fontSize = 12.sp)
    val labelStyle = TextStyle(color = axisTextColor, fontSize = 11.sp)
    val valueStyle = TextStyle(color = valueTextColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    val rotate = data.size > 6

    Canvas(Modifier.fillMaxSize()) {
        val leftAxis = 44f
        val topPad = 26f
        val bottomAxis = if (rotate) 74f else 34f
        val plotW = size.width - leftAxis
        val plotH = size.height - topPad - bottomAxis
        val baseline = topPad + plotH

        // Horizontal gridlines + value-axis labels. Skip the "0" label: it sits on the
        // baseline and would collide with the first rotated X label (and 0 is implicit).
        for (q in 0..steps) {
            val y = baseline - plotH * q / steps
            drawLine(gridColor, Offset(leftAxis, y), Offset(size.width, y), strokeWidth = 1f)
            if (q == 0) continue
            val v = (niceMax * q / steps)
            val res = measurer.measure("$v", axisStyle)
            drawText(res, topLeft = Offset(leftAxis - 8f - res.size.width, y - res.size.height / 2f))
        }

        fun xLabel(i: Int, cx: Float) {
            val res = measurer.measure(data[i].label, labelStyle)
            if (rotate) {
                val tx = cx - res.size.height / 2f
                val ty = baseline + 10f
                rotate(degrees = 45f, pivot = Offset(tx + res.size.height / 2f, ty)) {
                    drawText(res, topLeft = Offset(cx - res.size.width, ty))
                }
            } else {
                drawText(res, topLeft = Offset(cx - res.size.width / 2f, baseline + 8f))
            }
        }

        fun valueLabel(v: Int, cx: Float, top: Float) {
            val res = measurer.measure("$v$valueSuffix", valueStyle)
            drawText(res, topLeft = Offset(cx - res.size.width / 2f, top - res.size.height - 4f))
        }

        if (kind == ChartKind.Bar) {
            val slot = plotW / data.size
            val barW = slot * 0.58f
            val radius = barW * 0.28f
            data.forEachIndexed { i, d ->
                val cx = leftAxis + slot * i + slot / 2f
                val full = (d.value.toFloat() / niceMax) * plotH
                val h = full * progress
                val top = baseline - h
                val isPeak = i == peakIndex
                val c = if (isPeak) peakColor else accent
                if (h > 0.5f) {
                    drawPath(
                        topRoundedBarPath(cx - barW / 2f, top, barW, baseline, radius),
                        brush = Brush.verticalGradient(listOf(c, c.copy(alpha = 0.5f)), startY = top, endY = baseline)
                    )
                }
                if (progress > 0.6f) valueLabel(d.value, cx, top)
                xLabel(i, cx)
            }
        } else if (data.size == 1) {
            // A single data point: center it (not glued to the left) and emphasise it.
            val cx = leftAxis + plotW / 2f
            val target = baseline - (data[0].value.toFloat() / niceMax) * plotH
            val cy = baseline - (baseline - target) * progress
            drawCircle(accent.copy(alpha = 0.20f), radius = 13f, center = Offset(cx, cy))
            drawCircle(haloColor, radius = 7f, center = Offset(cx, cy))
            drawCircle(accent, radius = 5f, center = Offset(cx, cy))
            if (progress > 0.6f) valueLabel(data[0].value, cx, cy)
            xLabel(0, cx)
        } else {
            val stepX = plotW / (data.size - 1)
            fun px(i: Int) = leftAxis + i * stepX
            fun py(v: Int): Float {
                val target = baseline - (v.toFloat() / niceMax) * plotH
                return baseline - (baseline - target) * progress
            }
            val offsets = data.indices.map { Offset(px(it), py(data[it].value)) }
            val linePath = smoothLinePath(offsets)
            val fill = Path().apply {
                addPath(linePath)
                lineTo(px(data.size - 1), baseline)
                lineTo(px(0), baseline)
                close()
            }
            drawPath(fill, brush = Brush.verticalGradient(listOf(fillTop, fillBottom), startY = topPad, endY = baseline))
            drawPath(linePath, color = accent, style = Stroke(width = 4f))
            offsets.forEachIndexed { i, o ->
                val isPeak = i == peakIndex
                drawCircle(haloColor, radius = 6f, center = o)
                drawCircle(if (isPeak) peakColor else accent, radius = if (isPeak) 5.5f else 4f, center = o)
                if (progress > 0.6f) valueLabel(data[i].value, o.x, o.y)
                xLabel(i, o.x)
            }
        }
    }
}

/**
 * Computes a clean value axis: a "nice" integer step (1/2/5 × 10ⁿ, min 1), the axis top
 * rounded up to a multiple of it, and the number of gridlines. Guarantees whole-number
 * labels evenly spaced (no "5/3/2/1" truncation on small-value series).
 */
private fun niceAxis(maxValue: Int): Pair<Int, Int> {
    val v = maxValue.coerceAtLeast(1)
    val rawStep = v.toDouble() / 4.0
    val mag = 10.0.pow(floor(log10(rawStep)))
    val norm = rawStep / mag
    val niceUnit = when {
        norm <= 1.0 -> 1.0
        norm <= 2.0 -> 2.0
        norm <= 5.0 -> 5.0
        else -> 10.0
    }
    val step = (niceUnit * mag).toInt().coerceAtLeast(1)
    val niceMax = ((v + step - 1) / step) * step
    return niceMax to (niceMax / step)
}
