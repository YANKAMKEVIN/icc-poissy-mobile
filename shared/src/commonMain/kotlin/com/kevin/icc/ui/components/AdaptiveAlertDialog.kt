package com.kevin.icc.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.kevin.icc.core.platform.isIOS

private val IosBlue = Color(0xFF007AFF)
private val IosRed = Color(0xFFFF3B30)
private val IosSeparator = Color(0xFF3C3C43).copy(alpha = 0.22f)

/**
 * Confirmation dialog that matches the platform:
 *  - Android: Material 3 [AlertDialog].
 *  - iOS: a native-looking UIAlertController-style alert (centered 270pt card, centered
 *    title/message, full-width buttons split by hairline dividers, blue/red text).
 * [dismissText] null: a single-button information alert (only [confirmText]).
 */
@Composable
fun AdaptiveAlertDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String? = "Annuler",
    confirmDestructive: Boolean = false
) {
    if (!isIOS) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = onConfirm) {
                    Text(
                        confirmText,
                        color = if (confirmDestructive) IosRed else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = dismissText?.let { text -> { TextButton(onClick = onDismiss) { Text(text) } } }
        )
        return
    }

    // Subtle UIAlertController-style entrance: settle into place (scale down) + fade, with a
    // tiny spring bounce.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val appear by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "iosAlertAppear"
    )

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.width(270.dp)
                .graphicsLayer {
                    alpha = appear
                    val s = 1.12f - 0.12f * appear
                    scaleX = s
                    scaleY = s
                }
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(top = 19.dp, start = 16.dp, end = 16.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    message,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                )
            }
            val confirmColor = if (confirmDestructive) IosRed else IosBlue
            // iOS stacks buttons vertically when labels are too long to sit side by side.
            val stack = dismissText != null && dismissText.length + confirmText.length > 16
            HorizontalDivider(color = IosSeparator, thickness = 0.5.dp)
            if (dismissText == null) {
                IosAlertAction(confirmText, confirmColor, bold = true, modifier = Modifier.fillMaxWidth(), onClick = onConfirm)
            } else if (stack) {
                // Action on top, "cancel" (bold) at the bottom — the iOS convention.
                IosAlertAction(confirmText, confirmColor, bold = false, modifier = Modifier.fillMaxWidth(), onClick = onConfirm)
                HorizontalDivider(color = IosSeparator, thickness = 0.5.dp)
                IosAlertAction(dismissText, IosBlue, bold = true, modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
            } else {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    IosAlertAction(dismissText, IosBlue, bold = true, modifier = Modifier.weight(1f).fillMaxHeight(), onClick = onDismiss)
                    VerticalDivider(color = IosSeparator, thickness = 0.5.dp)
                    IosAlertAction(confirmText, confirmColor, bold = false, modifier = Modifier.weight(1f).fillMaxHeight(), onClick = onConfirm)
                }
            }
        }
    }
}

@Composable
private fun IosAlertAction(
    text: String,
    color: Color,
    bold: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    // iOS press feedback: a light grey fill over the whole button, no Material ripple.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier.heightIn(min = 44.dp)
            .background(if (pressed) Color(0xFF787880).copy(alpha = 0.18f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = color,
            fontSize = 17.sp,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}
