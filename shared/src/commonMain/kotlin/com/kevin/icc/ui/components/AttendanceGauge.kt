package com.kevin.icc.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val Green = Color(0xFF22C55E)
private val Orange = Color(0xFFF59E0B)
private val Red = Color(0xFFEF4444)

/** Fill color for an attendance ratio, matching the admin gauges (green → orange → red). */
fun gaugeColor(ratio: Float): Color = when {
    ratio >= 0.9f -> Red
    ratio >= 0.7f -> Orange
    else -> Green
}

/**
 * Attendance gauge like the admin's: a dark count badge, a colored fill bar, and the `present/cap`
 * ratio. When capacity is unknown, only the count badge is shown.
 * [onColored]: drawn in white, for a coloured card (the blue "PROCHAIN" culte).
 */
@Composable
fun AttendanceGauge(
    present: Int,
    capacity: Int?,
    modifier: Modifier = Modifier,
    onColored: Boolean = false
) {
    val track = if (onColored) Color.White.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceVariant
    val label = if (onColored) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    val cap = capacity?.takeIf { it > 0 }
    val ratio = if (cap != null) (present.toFloat() / cap).coerceIn(0f, 1f) else 0f
    
    val animatedRatio by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(durationMillis = 800)
    )

    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CountBadge(present, onColored)
        if (cap != null) {
            // Manual continuous bar: Material3's LinearProgressIndicator draws a gap + stop dot
            // in this version, which reads as a "cut" (non-continuous) bar.
            Box(
                Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                    .background(track)
            ) {
                Box(
                    Modifier.fillMaxWidth(animatedRatio).fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (onColored) Color.White else gaugeColor(animatedRatio))
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedNumber(present, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = label)
                Text(
                    "/$cap",
                    style = MaterialTheme.typography.labelSmall,
                    color = label
                )
            }
        }
    }
}

@Composable
private fun CountBadge(count: Int, onColored: Boolean) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (onColored) Color.White else MaterialTheme.colorScheme.primary)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            count.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (onColored) com.kevin.icc.ui.theme.IccColors.Blue else MaterialTheme.colorScheme.onPrimary
        )
    }
}
