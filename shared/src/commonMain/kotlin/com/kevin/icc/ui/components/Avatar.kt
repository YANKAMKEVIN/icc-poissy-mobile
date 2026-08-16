package com.kevin.icc.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage

/** Circular avatar: the photo when [url] is set, otherwise initials. Falls back to initials while
 *  loading or on error. */
@Composable
fun Avatar(
    url: String?,
    name: String,
    modifier: Modifier = Modifier,
    sizeDp: Int = 40
) {
    if (url.isNullOrBlank()) {
        InitialsAvatar(name = name, modifier = modifier, sizeDp = sizeDp)
        return
    }
    SubcomposeAsyncImage(
        model = url,
        contentDescription = name,
        modifier = modifier.size(sizeDp.dp).clip(CircleShape)
            .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape),
        contentScale = ContentScale.Crop,
        loading = { InitialsAvatar(name = name, sizeDp = sizeDp) },
        error = { InitialsAvatar(name = name, sizeDp = sizeDp) }
    )
}
