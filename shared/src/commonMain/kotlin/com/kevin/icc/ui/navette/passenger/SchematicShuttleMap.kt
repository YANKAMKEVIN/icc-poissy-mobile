package com.kevin.icc.ui.navette.passenger

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.kevin.icc.domain.model.BusPosition
import com.kevin.icc.domain.model.GeoPoint
import com.kevin.icc.ui.components.AppGlyph
import com.kevin.icc.ui.components.AppIcon
import com.kevin.icc.ui.theme.IccColors

/**
 * A beautiful, high-fidelity transit-style schematic map.
 * Plots Church, Station and Bus at their relative GPS positions with a polished UI.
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
    val flow = rememberInfiniteTransition(label = "flow")
    val dashPhase by flow.animateFloat(
        initialValue = 0f,
        targetValue = 80f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
        label = "dash"
    )

    val churchColor = Color(0xFF7C5CFC) // ICC Violet
    val stationColor = IccColors.Blue
    val gridColor = Color.White.copy(alpha = 0.05f)
    
    val density = LocalDensity.current

    Box(modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF0F172A))) {
        Canvas(Modifier.fillMaxSize()) {
            val pad = 140f
            val w = size.width - pad * 2
            val h = size.height - pad * 2
            
            val lats = listOf(church.lat.toFloat(), station.lat.toFloat(), targetLat)
            val lngs = listOf(church.lng.toFloat(), station.lng.toFloat(), targetLng)
            val minLat = lats.min(); val maxLat = lats.max()
            val minLng = lngs.min(); val maxLng = lngs.max()

            fun x(lng: Float) = pad + if (maxLng == minLng) w / 2 else (lng - minLng) / (maxLng - minLng) * w
            fun y(lat: Float) = pad + if (maxLat == minLat) h / 2 else (1 - (lat - minLat) / (maxLat - minLat)) * h

            val churchP = Offset(x(church.lng.toFloat()), y(church.lat.toFloat()))
            val stationP = Offset(x(station.lng.toFloat()), y(station.lat.toFloat()))

            // Draw technical grid background
            val gridSize = 80f
            for (i in 0..(size.width / gridSize).toInt()) {
                drawLine(gridColor, Offset(i * gridSize, 0f), Offset(i * gridSize, size.height), 1f)
            }
            for (i in 0..(size.height / gridSize).toInt()) {
                drawLine(gridColor, Offset(0f, i * gridSize), Offset(size.width, i * gridSize), 1f)
            }

            // Draw route line shadow
            drawLine(
                Color.Black.copy(alpha = 0.4f),
                churchP + Offset(0f, 6f),
                stationP + Offset(0f, 6f),
                strokeWidth = 24f,
                cap = StrokeCap.Round
            )

            // Draw main route line with gradient
            drawLine(
                brush = Brush.linearGradient(listOf(churchColor, stationColor), start = churchP, end = stationP),
                start = churchP,
                end = stationP,
                strokeWidth = 20f,
                cap = StrokeCap.Round
            )
            
            // Draw animated dashed "flow" over the line
            drawLine(
                color = Color.White.copy(alpha = 0.3f),
                start = churchP,
                end = stationP,
                strokeWidth = 4f,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(30f, 50f), dashPhase)
            )
        }

        // Overlay UI components
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val pad = 140f
            
            val targetLatF = (bus?.lat ?: station.lat).toFloat()
            val targetLngF = (bus?.lng ?: station.lng).toFloat()
            val lats = listOf(church.lat.toFloat(), station.lat.toFloat(), targetLatF)
            val lngs = listOf(church.lng.toFloat(), station.lng.toFloat(), targetLngF)
            val minLat = lats.min(); val maxLat = lats.max()
            val minLng = lngs.min(); val maxLng = lngs.max()

            val w = maxWidth.value * density.density - pad * 2
            val h = maxHeight.value * density.density - pad * 2
            
            fun px(lng: Float) = (pad + if (maxLng == minLng) w / 2 else (lng - minLng) / (maxLng - minLng) * w) / density.density
            fun py(lat: Float) = (pad + if (maxLat == minLat) h / 2 else (1 - (lat - minLat) / (maxLat - minLat)) * h) / density.density

            // Church Marker
            TransitPoint(
                offset = Offset(px(church.lng.toFloat()), py(church.lat.toFloat())),
                color = churchColor,
                label = "ÉGLISE",
                glyph = AppGlyph.Church
            )

            // Station Marker
            TransitPoint(
                offset = Offset(px(station.lng.toFloat()), py(station.lat.toFloat())),
                color = stationColor,
                label = station.label.uppercase(),
                glyph = AppGlyph.Train
            )

            // Bus Marker (Animated position)
            if (bus != null) {
                LiveBusMarker(
                    offset = Offset(px(busLng), py(busLat))
                )
            }
        }
    }
}

@Composable
private fun TransitPoint(offset: Offset, color: Color, label: String, glyph: AppGlyph) {
    Column(
        Modifier.offset(offset.x.dp - 28.dp, offset.y.dp - 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF1E293B),
            border = BorderStroke(2.dp, color),
            modifier = Modifier.shadow(12.dp, RoundedCornerShape(14.dp))
        ) {
            Box(Modifier.padding(8.dp)) {
                AppIcon(glyph, tint = color, sizeDp = 20)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            modifier = Modifier.shadow(4.dp)
        )
    }
}

@Composable
private fun LiveBusMarker(offset: Offset) {
    val transition = rememberInfiniteTransition(label = "BusPulse")
    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Restart),
        label = "Pulse"
    )
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Restart),
        label = "Alpha"
    )

    Box(Modifier.offset(offset.x.dp - 24.dp, offset.y.dp - 24.dp), contentAlignment = Alignment.Center) {
        // Pulsing background
        Box(
            Modifier
                .size(48.dp)
                .graphicsLayer { 
                    scaleX = pulseScale
                    scaleY = pulseScale
                    alpha = pulseAlpha
                }
                .background(Color(0xFF22C55E), CircleShape)
        )
        
        // Bus icon
        Surface(
            shape = CircleShape,
            color = Color(0xFF22C55E),
            modifier = Modifier.size(32.dp).shadow(8.dp, CircleShape),
            border = BorderStroke(2.dp, Color.White)
        ) {
            Box(contentAlignment = Alignment.Center) {
                AppIcon(AppGlyph.Bus, tint = Color.White, sizeDp = 18)
            }
        }
    }
}
