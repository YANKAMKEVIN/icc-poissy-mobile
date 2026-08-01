package com.kevin.icc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Accent colors matching the admin dashboard's circular stat icons. */
object StatAccents {
    val Navy = Color(0xFF334155)
    val Violet = Color(0xFF7C5CFC)
    val Green = Color(0xFF22C55E)
    val Orange = Color(0xFFF59E0B)
    val Blue = Color(0xFF2F6FED)
}

/** A stat card with a colored circular emoji icon, big value and label (admin dashboard style). */
@Composable
fun IconStatTile(
    emoji: String,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(44.dp).background(accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(emoji, style = MaterialTheme.typography.titleMedium)
            }
            Column {
                val intValue = value.toIntOrNull()
                if (intValue != null) {
                    AnimatedNumber(intValue, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                } else {
                    Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
