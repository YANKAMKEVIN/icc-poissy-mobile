package com.kevin.icc.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Unified corner-radius scale applied through the Material theme so every component
 * (cards, sheets, menus…) shares the same rounding. `medium` (16dp) is the default
 * card radius, matching the app's hand-rolled cards and inputs.
 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)
