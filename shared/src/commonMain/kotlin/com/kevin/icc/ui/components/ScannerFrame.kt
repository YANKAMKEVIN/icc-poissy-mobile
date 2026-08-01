package com.kevin.icc.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/**
 * Draws four corner brackets to frame the QR scan area.
 */
@Composable
fun ScannerFrame(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    strokeWidth: Float = 12f,
    cornerRadius: Float = 60f
) {
    val transition = rememberInfiniteTransition(label = "ScannerPulse")
    val alpha by transition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Alpha"
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val lineLength = width * 0.15f // Length of each side of the "L"

        val drawColor = color.copy(alpha = alpha)

        // Top Left
        drawLine(drawColor, Offset(0f, 0f), Offset(lineLength, 0f), strokeWidth, cap = StrokeCap.Round)
        drawLine(drawColor, Offset(0f, 0f), Offset(0f, lineLength), strokeWidth, cap = StrokeCap.Round)

        // Top Right
        drawLine(drawColor, Offset(width, 0f), Offset(width - lineLength, 0f), strokeWidth, cap = StrokeCap.Round)
        drawLine(drawColor, Offset(width, 0f), Offset(width, lineLength), strokeWidth, cap = StrokeCap.Round)

        // Bottom Left
        drawLine(drawColor, Offset(0f, height), Offset(lineLength, height), strokeWidth, cap = StrokeCap.Round)
        drawLine(drawColor, Offset(0f, height), Offset(0f, height - lineLength), strokeWidth, cap = StrokeCap.Round)

        // Bottom Right
        drawLine(drawColor, Offset(width, height), Offset(width - lineLength, height), strokeWidth, cap = StrokeCap.Round)
        drawLine(drawColor, Offset(width, height), Offset(width, height - lineLength), strokeWidth, cap = StrokeCap.Round)
    }
}
