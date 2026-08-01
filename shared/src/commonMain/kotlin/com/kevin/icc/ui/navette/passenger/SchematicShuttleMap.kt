package com.kevin.icc.ui.navette.passenger

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevin.icc.domain.model.BusPosition
import com.kevin.icc.domain.model.GeoPoint
import kotlin.math.max
import kotlin.math.min

/**
 * Dependency-free "map": church, station and the live bus plotted at their true relative GPS
 * positions, with the bus animating between updates. Works identically on Android and iOS.
 */
@Composable
fun SchematicShuttleMap(
    church: GeoPoint,
    station: GeoPoint,
    bus: BusPosition?,
    modifier: Modifier = Modifier
) {
    val targetLat = (bus?.lat ?: station.lat).toFloat()
    val targetLng = (bus?.lng ?: station.lng).toFloat()
    val busLat by animateFloatAsState(targetLat, tween(1500), label = "busLat")
    val busLng by animateFloatAsState(targetLng, tween(1500), label = "busLng")

    val churchColor = MaterialTheme.colorScheme.tertiary
    val stationColor = MaterialTheme.colorScheme.primary
    val busColor = Color(0xFF1E7A46)
    val lineColor = MaterialTheme.colorScheme.outline
    val labelColor = MaterialTheme.colorScheme.onSurface
    val bg = MaterialTheme.colorScheme.surfaceVariant
    val measurer = rememberTextMeasurer()

    // Bounding box over all points (with the bus target so it stays in frame).
    val lats = listOf(church.lat.toFloat(), station.lat.toFloat(), targetLat)
    val lngs = listOf(church.lng.toFloat(), station.lng.toFloat(), targetLng)
    val minLat = lats.min(); val maxLat = lats.max()
    val minLng = lngs.min(); val maxLng = lngs.max()

    Canvas(modifier.fillMaxWidth()) {
        val pad = 56f
        val w = size.width - pad * 2
        val h = size.height - pad * 2
        fun x(lng: Float) = pad + if (maxLng == minLng) w / 2 else (lng - minLng) / (maxLng - minLng) * w
        // Latitude grows upward, screen y grows downward → invert.
        fun y(lat: Float) = pad + if (maxLat == minLat) h / 2 else (1 - (lat - minLat) / (maxLat - minLat)) * h

        val churchP = Offset(x(church.lng.toFloat()), y(church.lat.toFloat()))
        val stationP = Offset(x(station.lng.toFloat()), y(station.lat.toFloat()))
        val busP = Offset(x(busLng), y(busLat))

        drawRoundRectBg(bg)
        // Route line church ↔ station
        drawLine(
            color = lineColor,
            start = churchP,
            end = stationP,
            strokeWidth = 3f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
        )
        marker(churchP, churchColor, "Église", measurer, labelColor)
        marker(stationP, stationColor, station.label.ifBlank { "Gare" }, measurer, labelColor)
        if (bus != null) {
            drawCircle(busColor.copy(alpha = 0.25f), radius = 22f, center = busP)
            drawCircle(busColor, radius = 11f, center = busP)
            labelAt(busP, "🚌", measurer, labelColor, dyAbove = true)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoundRectBg(color: Color) {
    drawRect(color = color.copy(alpha = 0.4f))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.marker(
    p: Offset,
    color: Color,
    label: String,
    measurer: TextMeasurer,
    labelColor: Color
) {
    drawCircle(color.copy(alpha = 0.25f), radius = 18f, center = p)
    drawCircle(color, radius = 9f, center = p, style = Stroke(width = 4f))
    drawCircle(color, radius = 4f, center = p)
    labelAt(p, label, measurer, labelColor)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.labelAt(
    p: Offset,
    text: String,
    measurer: TextMeasurer,
    labelColor: Color,
    dyAbove: Boolean = false
) {
    val layout = measurer.measure(text, TextStyle(fontSize = 12.sp, color = labelColor))
    val tx = p.x - layout.size.width / 2
    val ty = if (dyAbove) p.y - 34f - layout.size.height else p.y + 16f
    drawText(layout, topLeft = Offset(tx, ty))
}
