package com.kevin.icc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import iccmobile.shared.generated.resources.Res
import iccmobile.shared.generated.resources.action_back
import iccmobile.shared.generated.resources.action_quit_check_in
import org.jetbrains.compose.resources.stringResource

/**
 * The one header of the in-tab screens: a 48 dp back arrow on the left, then the title (and an
 * optional subtitle). [dark]: white on the dark scanner / live screens. [close]: a cross instead
 * of the arrow, to leave the check-in. [leading]: something drawn just before the title (live dot).
 */
@Composable
fun ScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    dark: Boolean = false,
    close: Boolean = false,
    leading: (@Composable () -> Unit)? = null
) {
    val titleColor = if (dark) Color.White else MaterialTheme.colorScheme.onSurface
    val subtitleColor = if (dark) Color(0xFF8E8E93) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                if (close) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(if (close) Res.string.action_quit_check_in else Res.string.action_back),
                tint = titleColor
            )
        }
        leading?.invoke()
        Column(Modifier.weight(1f).padding(start = if (leading != null) 8.dp else 0.dp, end = 12.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = subtitleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
