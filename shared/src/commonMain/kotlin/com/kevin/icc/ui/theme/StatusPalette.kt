package com.kevin.icc.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * The few brand / status colours that used to be hard-coded light values (the driver's green
 * "position envoyée" box, the red "oubli probable" card, the navy selected option, the navy chart
 * accent), with a dark variant so they stay readable on the dark theme.
 */
data class StatusPalette(
    /** Driver: "Position envoyée" box. */
    val successBg: Color,
    val successFg: Color,
    val successStrong: Color,
    /** Admin: shuttle flagged as probably forgotten. */
    val dangerBg: Color,
    val dangerFg: Color,
    /** Selected option card and iOS primary button (navy with white content in light). */
    val selectedBg: Color,
    val selectedFg: Color,
    /** Selected option card, soft style. */
    val softSelectedBg: Color,
    val softSelectedFg: Color,
    /** Driver: "waiting for the first GPS fix" pill. */
    val infoPillBg: Color,
    val infoPillFg: Color,
    /** Chart dots and peak bars. */
    val chartAccent: Color,
) {
    companion object {
        /** The original light values, unchanged. */
        val Light = StatusPalette(
            successBg = Color(0xFFE7F4EC),
            successFg = Color(0xFF1E7A46),
            successStrong = Color(0xFF14532D),
            dangerBg = Color(0xFFFDECEA),
            dangerFg = Color(0xFFB3261E),
            selectedBg = IccColors.Navy,
            selectedFg = IccColors.OnNavy,
            softSelectedBg = IccColors.BlueSoft,
            softSelectedFg = IccColors.Blue,
            infoPillBg = Color(0xFF0F3D2E),
            infoPillFg = IccColors.Blue,
            chartAccent = IccColors.Navy,
        )

        /** Dark variants, on the ScanBg / ScanCard surfaces of the dark theme. */
        val Dark = StatusPalette(
            successBg = Color(0xFF0F2E1D),
            successFg = Color(0xFF6FD49B),
            successStrong = Color(0xFFB4EBC9),
            dangerBg = Color(0xFF3A1714),
            dangerFg = Color(0xFFFF9C92),
            selectedBg = Color(0xFF1F4E8C),
            selectedFg = Color.White,
            softSelectedBg = Color(0xFF0A2A4D),
            softSelectedFg = Color(0xFF7DB8FF),
            infoPillBg = Color(0xFF0A2A4D),
            infoPillFg = Color(0xFF7DB8FF),
            chartAccent = Color(0xFFB7C6E0),
        )

        fun of(dark: Boolean): StatusPalette = if (dark) Dark else Light
    }
}

/** True when the current theme is dark (dark background), whatever the platform's palette. */
val isDarkPalette: Boolean
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** The status palette matching the current theme. */
val statusPalette: StatusPalette
    @Composable @ReadOnlyComposable
    get() = StatusPalette.of(isDarkPalette)

/** WCAG contrast ratio between two colours, from 1 (same) to 21 (black on white). */
fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}
