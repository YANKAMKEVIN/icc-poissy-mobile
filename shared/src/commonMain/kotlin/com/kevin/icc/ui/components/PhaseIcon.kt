package com.kevin.icc.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The three shuttle-service phases, drawn as one coherent solar icon set. */
enum class ServicePhaseGlyph { Sunrise, Midday, Sunset }

/**
 * Coherent line icon for a service phase:
 * Sunrise (Matin), Midday (Inter-culte), Sunset (Fin de culte).
 * Monochrome, so it inherits the card's foreground [tint] (adapts to the selected state).
 */
@Composable
fun PhaseIcon(kind: ServicePhaseGlyph, tint: Color, modifier: Modifier = Modifier, sizeDp: Int = 30) {
    Canvas(modifier.size(sizeDp.dp)) {
        val s = size.minDimension
        val sw = s * 0.075f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round)
        fun p(fx: Float, fy: Float) = Offset(s * fx, s * fy)
        fun ray(cx: Float, cy: Float, angleDeg: Float, r0: Float, r1: Float) {
            val a = angleDeg * PI.toFloat() / 180f
            drawLine(tint, Offset(s * (cx + r0 * cos(a)), s * (cy + r0 * sin(a))),
                Offset(s * (cx + r1 * cos(a)), s * (cy + r1 * sin(a))), sw, StrokeCap.Round)
        }
        when (kind) {
            ServicePhaseGlyph.Midday -> {
                // full sun high, rays all around
                drawCircle(tint, radius = s * 0.17f, center = p(0.5f, 0.5f), style = stroke)
                for (i in 0 until 8) ray(0.5f, 0.5f, i * 45f, 0.26f, 0.35f)
            }
            else -> {
                val rising = kind == ServicePhaseGlyph.Sunrise
                // horizon line
                drawLine(tint, p(0.1f, 0.74f), p(0.9f, 0.74f), sw, StrokeCap.Round)
                // half sun on the horizon
                drawArc(tint, startAngle = 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = Offset(s * 0.31f, s * 0.55f), size = Size(s * 0.38f, s * 0.38f), style = stroke)
                // a few rays above the sun
                ray(0.5f, 0.74f, 235f, 0.30f, 0.40f)
                ray(0.5f, 0.74f, 270f, 0.32f, 0.42f)
                ray(0.5f, 0.74f, 305f, 0.30f, 0.40f)
                // direction chevron: up = sunrise, down = sunset
                if (rising) {
                    drawLine(tint, p(0.4f, 0.26f), p(0.5f, 0.16f), sw, StrokeCap.Round)
                    drawLine(tint, p(0.6f, 0.26f), p(0.5f, 0.16f), sw, StrokeCap.Round)
                } else {
                    drawLine(tint, p(0.4f, 0.16f), p(0.5f, 0.26f), sw, StrokeCap.Round)
                    drawLine(tint, p(0.6f, 0.16f), p(0.5f, 0.26f), sw, StrokeCap.Round)
                }
            }
        }
    }
}
