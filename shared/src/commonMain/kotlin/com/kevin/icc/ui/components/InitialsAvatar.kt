package com.kevin.icc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.absoluteValue

/** Google-style avatar: the person's initials on a colour derived from their name. */
@Composable
fun InitialsAvatar(
    name: String,
    modifier: Modifier = Modifier,
    sizeDp: Int = 40
) {
    val initials = name.trim().split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }

    val bg = avatarColor(name)
    Box(
        modifier.size(sizeDp.dp).clip(CircleShape).background(bg)
            .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initials,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (sizeDp * 0.4f).sp
        )
    }
}

private val palette = listOf(
    Color(0xFF0A84FF), Color(0xFF1C2B45), Color(0xFF7B4DD6),
    Color(0xFF1E7A46), Color(0xFFB3261E), Color(0xFFF59E0B), Color(0xFF0EA5A5)
)

private fun avatarColor(seed: String): Color =
    palette[(seed.hashCode().absoluteValue) % palette.size]
