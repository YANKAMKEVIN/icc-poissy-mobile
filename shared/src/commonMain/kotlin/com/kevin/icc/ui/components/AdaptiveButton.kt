package com.kevin.icc.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kevin.icc.core.platform.isIOS
import com.kevin.icc.ui.theme.statusPalette

/**
 * Primary call-to-action that adapts to the platform:
 *  - iOS: solid navy, tight corners, flat (no elevation) — the iOS filled-button look.
 *  - Android: Material 3 filled Button (Material You primary colour, Material shape, elevation, ripple).
 */
@Composable
fun AdaptivePrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    if (isIOS) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = statusPalette.selectedBg,
                contentColor = statusPalette.selectedFg
            ),
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
            content = content
        )
    } else {
        Button(onClick = onClick, enabled = enabled, modifier = modifier, content = content)
    }
}
