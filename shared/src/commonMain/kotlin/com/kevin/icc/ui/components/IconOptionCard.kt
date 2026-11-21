package com.kevin.icc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class SelectedStyle { Navy, Blue }

/**
 * Big selectable card with an emoji icon and label, mirroring the mobile web app.
 * Selected = navy filled (white) or light-blue outline, per [selectedStyle].
 */
@Composable
fun IconOptionCard(
    icon: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    vertical: Boolean = false,
    /** Shorter vertical card (less padding + lower min height), to match the web app's phase buttons. */
    compact: Boolean = false,
    selectedStyle: SelectedStyle = SelectedStyle.Navy,
    /** Optional vector glyph, tinted with the card's foreground; replaces the emoji when set. */
    iconContent: (@Composable (Color) -> Unit)? = null
) {
    val shape = RoundedCornerShape(14.dp)
    val palette = com.kevin.icc.ui.theme.statusPalette
    val bg: Color
    val fg: Color
    val border: BorderStroke?
    when {
        selected && selectedStyle == SelectedStyle.Navy -> {
            bg = palette.selectedBg; fg = palette.selectedFg; border = null
        }
        selected -> {
            bg = palette.softSelectedBg; fg = palette.softSelectedFg; border = BorderStroke(2.dp, palette.softSelectedFg)
        }
        else -> {
            bg = MaterialTheme.colorScheme.surface; fg = MaterialTheme.colorScheme.onSurface
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        }
    }

    val base = modifier
        .clip(shape)
        .background(bg, shape)
        .then(if (border != null) Modifier.border(border, shape) else Modifier)
        .clickable(enabled = enabled) { onClick() }
        .padding(
            vertical = when { !vertical -> 16.dp; compact -> 12.dp; else -> 20.dp },
            horizontal = 14.dp
        )

    if (vertical) {
        Column(
            base.heightIn(min = if (compact) 64.dp else 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (iconContent != null) iconContent(fg) else Text(icon, fontSize = 26.sp)
            Text(
                label, color = fg, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(top = if (compact) 4.dp else 8.dp)
            )
        }
    } else {
        Row(base, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (iconContent != null) Box(Modifier.padding(end = 6.dp)) { iconContent(fg) }
            else Text(icon, fontSize = 18.sp, modifier = Modifier.padding(end = 6.dp))
            Text(label, color = fg, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, fontSize = 14.sp, lineHeight = 17.sp)
        }
    }
}
