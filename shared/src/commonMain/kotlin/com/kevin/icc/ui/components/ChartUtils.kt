package com.kevin.icc.ui.components

import androidx.compose.ui.graphics.Path

/**
 * Rectangle path with only the two TOP corners rounded — the premium bar-chart bar shape
 * (a bar sitting on the baseline shouldn't have rounded bottom corners).
 */
internal fun topRoundedBarPath(
    x: Float,
    top: Float,
    width: Float,
    bottom: Float,
    radius: Float
): Path {
    val r = radius.coerceAtMost(minOf(width / 2f, bottom - top)).coerceAtLeast(0f)
    return Path().apply {
        moveTo(x, bottom)
        lineTo(x, top + r)
        quadraticTo(x, top, x + r, top)
        lineTo(x + width - r, top)
        quadraticTo(x + width, top, x + width, top + r)
        lineTo(x + width, bottom)
        close()
    }
}

/**
 * Smooth (cubic) path through a series of points, with horizontal tangents at each point —
 * gives the soft, flowing look of a premium area/line chart without overshooting.
 */
internal fun smoothLinePath(points: List<androidx.compose.ui.geometry.Offset>): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size) {
        val p0 = points[i - 1]
        val p1 = points[i]
        val midX = (p0.x + p1.x) / 2f
        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
    }
}
