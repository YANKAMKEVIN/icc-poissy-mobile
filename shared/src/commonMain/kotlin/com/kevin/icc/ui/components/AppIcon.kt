package com.kevin.icc.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** App-wide line-icon set, drawn to a coherent outline style (replaces emojis). */
enum class AppGlyph {
    Bus, Steering, Radar, People, BarChart, Train, Church, Pause, Fingerprint, Sync,
    Pencil, Star, Child, Person, Antenna, Hourglass, Bolt, Check, Close, Alert, Play
}

@Composable
fun AppIcon(glyph: AppGlyph, tint: Color, modifier: Modifier = Modifier, sizeDp: Int = 24) {
    Canvas(modifier.size(sizeDp.dp)) {
        val s = size.minDimension
        val w = s * 0.083f
        val st = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun o(fx: Float, fy: Float) = Offset(s * fx, s * fy)
        fun line(fx1: Float, fy1: Float, fx2: Float, fy2: Float) =
            drawLine(tint, o(fx1, fy1), o(fx2, fy2), w, StrokeCap.Round)
        fun ring(cx: Float, cy: Float, r: Float) = drawCircle(tint, s * r, o(cx, cy), style = st)
        fun dot(cx: Float, cy: Float, r: Float) = drawCircle(tint, s * r, o(cx, cy))
        fun rrect(fx: Float, fy: Float, fw: Float, fh: Float, rad: Float, fill: Boolean = false) =
            drawRoundRect(tint, o(fx, fy), Size(s * fw, s * fh), CornerRadius(s * rad),
                style = if (fill) androidx.compose.ui.graphics.drawscope.Fill else st)
        fun arc(fx: Float, fy: Float, fw: Float, fh: Float, start: Float, sweep: Float) =
            drawArc(tint, start, sweep, false, o(fx, fy), Size(s * fw, s * fh), style = st)
        /** Closed polygon through (x, y) pairs, outlined or filled. */
        fun poly(fill: Boolean, vararg xy: Float) {
            val path = Path().apply {
                moveTo(s * xy[0], s * xy[1])
                for (i in 2 until xy.size step 2) lineTo(s * xy[i], s * xy[i + 1])
                close()
            }
            if (fill) drawPath(path, tint) else drawPath(path, tint, style = st)
        }

        when (glyph) {
            AppGlyph.Bus -> {
                rrect(0.14f, 0.22f, 0.72f, 0.46f, 0.10f)     // body
                line(0.14f, 0.40f, 0.86f, 0.40f)             // window strip
                line(0.40f, 0.22f, 0.40f, 0.40f)             // window divider
                line(0.60f, 0.22f, 0.60f, 0.40f)
                dot(0.31f, 0.72f, 0.065f); dot(0.69f, 0.72f, 0.065f)  // wheels
            }
            AppGlyph.Steering -> {
                ring(0.5f, 0.5f, 0.37f)
                dot(0.5f, 0.5f, 0.075f)                      // hub
                line(0.5f, 0.575f, 0.5f, 0.87f)              // spokes
                line(0.5f, 0.5f, 0.24f, 0.35f)
                line(0.5f, 0.5f, 0.76f, 0.35f)
            }
            AppGlyph.Radar -> {
                ring(0.5f, 0.5f, 0.36f)
                arc(0.32f, 0.32f, 0.36f, 0.36f, 200f, 140f)  // inner ring hint
                dot(0.5f, 0.5f, 0.05f)
                line(0.5f, 0.5f, 0.80f, 0.30f)               // sweep
                dot(0.70f, 0.35f, 0.035f)                    // blip
            }
            AppGlyph.People -> {
                ring(0.35f, 0.36f, 0.11f)                    // left head
                arc(0.17f, 0.52f, 0.36f, 0.36f, 180f, 180f)  // left shoulders
                ring(0.66f, 0.34f, 0.115f)                   // right head
                arc(0.47f, 0.50f, 0.40f, 0.40f, 180f, 180f)  // right shoulders
            }
            AppGlyph.BarChart -> {
                line(0.16f, 0.84f, 0.84f, 0.84f)             // baseline
                line(0.30f, 0.84f, 0.30f, 0.56f)             // bars
                line(0.50f, 0.84f, 0.50f, 0.34f)
                line(0.70f, 0.84f, 0.70f, 0.64f)
            }
            AppGlyph.Train -> {
                rrect(0.24f, 0.14f, 0.52f, 0.56f, 0.12f)     // body
                rrect(0.33f, 0.24f, 0.34f, 0.18f, 0.03f)     // window
                line(0.24f, 0.56f, 0.76f, 0.56f)             // lower band
                dot(0.36f, 0.62f, 0.028f); dot(0.64f, 0.62f, 0.028f) // headlights
                line(0.30f, 0.70f, 0.24f, 0.86f)             // legs
                line(0.70f, 0.70f, 0.76f, 0.86f)
            }
            AppGlyph.Church -> {
                line(0.5f, 0.04f, 0.5f, 0.17f)               // cross vertical
                line(0.43f, 0.095f, 0.57f, 0.095f)           // cross horizontal
                Path().apply {                               // roof
                    moveTo(o(0.5f, 0.17f).x, o(0.5f, 0.17f).y)
                    lineTo(o(0.26f, 0.42f).x, o(0.26f, 0.42f).y)
                    lineTo(o(0.74f, 0.42f).x, o(0.74f, 0.42f).y)
                    close()
                }.also { drawPath(it, tint, style = st) }
                rrect(0.30f, 0.42f, 0.40f, 0.44f, 0.03f)     // body
                arc(0.42f, 0.60f, 0.16f, 0.16f, 180f, 180f)  // door arch
                line(0.42f, 0.68f, 0.42f, 0.86f)
                line(0.58f, 0.68f, 0.58f, 0.86f)
            }
            AppGlyph.Pause -> {
                rrect(0.33f, 0.24f, 0.12f, 0.52f, 0.06f, fill = true)
                rrect(0.55f, 0.24f, 0.12f, 0.52f, 0.06f, fill = true)
            }
            AppGlyph.Sync -> {
                // Two arcs chasing each other clockwise, each ending in an arrow head.
                arc(0.2f, 0.2f, 0.6f, 0.6f, 200f, 140f)
                arc(0.2f, 0.2f, 0.6f, 0.6f, 20f, 140f)
                for (endDeg in listOf(340f, 160f)) {
                    val a = endDeg * PI.toFloat() / 180f
                    val tx = 0.5f + 0.3f * cos(a)
                    val ty = 0.5f + 0.3f * sin(a)
                    val dx = -sin(a)   // clockwise tangent at the arc's end
                    val dy = cos(a)
                    for (wing in listOf(-0.6f, 0.6f)) {
                        val wx = dx * cos(wing) - dy * sin(wing)
                        val wy = dx * sin(wing) + dy * cos(wing)
                        line(tx, ty, tx - 0.16f * wx, ty - 0.16f * wy)
                    }
                }
            }
            AppGlyph.Pencil -> {
                poly(false, 0.20f, 0.80f, 0.25f, 0.61f, 0.64f, 0.22f, 0.78f, 0.36f, 0.39f, 0.75f)
                line(0.56f, 0.30f, 0.70f, 0.44f)             // ferrule
            }
            AppGlyph.Star -> {
                val pts = FloatArray(20)
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 0.40f else 0.17f
                    val a = (-90f + i * 36f) * PI.toFloat() / 180f
                    pts[2 * i] = 0.5f + r * cos(a)
                    pts[2 * i + 1] = 0.54f + r * sin(a)
                }
                poly(false, *pts)
            }
            AppGlyph.Child -> {
                ring(0.5f, 0.24f, 0.11f)                     // head
                line(0.5f, 0.38f, 0.5f, 0.62f)               // body
                line(0.30f, 0.47f, 0.70f, 0.47f)             // arms
                line(0.5f, 0.62f, 0.36f, 0.84f)              // legs
                line(0.5f, 0.62f, 0.64f, 0.84f)
            }
            AppGlyph.Person -> {
                ring(0.5f, 0.33f, 0.14f)                     // head
                arc(0.22f, 0.56f, 0.56f, 0.56f, 180f, 180f)  // shoulders
            }
            AppGlyph.Antenna -> {
                dot(0.5f, 0.42f, 0.06f)
                line(0.5f, 0.48f, 0.5f, 0.86f)               // mast
                arc(0.32f, 0.24f, 0.36f, 0.36f, 135f, 90f)   // inner waves
                arc(0.32f, 0.24f, 0.36f, 0.36f, -45f, 90f)
                arc(0.17f, 0.09f, 0.66f, 0.66f, 140f, 80f)   // outer waves
                arc(0.17f, 0.09f, 0.66f, 0.66f, -40f, 80f)
            }
            AppGlyph.Hourglass -> {
                line(0.26f, 0.14f, 0.74f, 0.14f)
                line(0.26f, 0.86f, 0.74f, 0.86f)
                poly(false, 0.32f, 0.14f, 0.68f, 0.14f, 0.5f, 0.5f)
                poly(false, 0.32f, 0.86f, 0.68f, 0.86f, 0.5f, 0.5f)
                poly(true, 0.40f, 0.86f, 0.60f, 0.86f, 0.5f, 0.74f)  // sand
            }
            AppGlyph.Bolt -> {
                poly(true, 0.58f, 0.08f, 0.24f, 0.56f, 0.47f, 0.56f, 0.40f, 0.92f, 0.76f, 0.42f, 0.53f, 0.42f)
            }
            AppGlyph.Check -> {
                line(0.22f, 0.53f, 0.42f, 0.73f)
                line(0.42f, 0.73f, 0.78f, 0.31f)
            }
            AppGlyph.Close -> {
                line(0.28f, 0.28f, 0.72f, 0.72f)
                line(0.72f, 0.28f, 0.28f, 0.72f)
            }
            AppGlyph.Alert -> {
                line(0.5f, 0.20f, 0.5f, 0.58f)
                dot(0.5f, 0.78f, 0.065f)
            }
            AppGlyph.Play -> {
                poly(true, 0.32f, 0.20f, 0.32f, 0.80f, 0.80f, 0.50f)
            }
            AppGlyph.Fingerprint -> {
                arc(0.35f, 0.35f, 0.3f, 0.3f, 180f, 180f)
                arc(0.25f, 0.25f, 0.5f, 0.5f, 180f, 180f)
                arc(0.15f, 0.15f, 0.7f, 0.7f, 180f, 150f)
                line(0.5f, 0.35f, 0.5f, 0.85f)
                arc(0.4f, 0.75f, 0.2f, 0.2f, 0f, 180f)
            }
        }
    }
}
