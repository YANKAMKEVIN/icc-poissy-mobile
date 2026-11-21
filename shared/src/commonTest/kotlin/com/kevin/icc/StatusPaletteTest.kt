package com.kevin.icc

import com.kevin.icc.ui.theme.IccColors
import com.kevin.icc.ui.theme.StatusPalette
import com.kevin.icc.ui.theme.contrastRatio
import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class StatusPaletteTest {

    private fun assertReadable(fg: Color, bg: Color, what: String, min: Float = 4.5f) {
        val ratio = contrastRatio(fg, bg)
        assertTrue(ratio >= min, "$what: contrast $ratio < $min")
    }

    @Test
    fun contrastRatioMatchesTheWcagExtremes() {
        assertEquals(21f, contrastRatio(Color.Black, Color.White), 0.01f)
        assertEquals(1f, contrastRatio(IccColors.Blue, IccColors.Blue), 0.001f)
    }

    @Test
    fun darkTextColoursAreReadableOnTheirBackgrounds() {
        val d = StatusPalette.Dark
        assertReadable(d.successFg, d.successBg, "success")
        assertReadable(d.successStrong, d.successBg, "success strong")
        assertReadable(d.dangerFg, d.dangerBg, "danger")
        assertReadable(d.selectedFg, d.selectedBg, "selected")
        assertReadable(d.softSelectedFg, d.softSelectedBg, "soft selected")
        assertReadable(d.infoPillFg, d.infoPillBg, "info pill")
        // Text on the plain dark surfaces (guest sheet counter, stat tile number).
        assertReadable(d.successFg, IccColors.ScanCard, "success on card")
        assertReadable(d.chartAccent, IccColors.ScanCard, "chart accent on card")
    }

    @Test
    fun darkSelectedCardStandsOutFromAnUnselectedOne() {
        // Navy (light value) on the dark card grey was nearly invisible.
        assertTrue(contrastRatio(StatusPalette.Light.selectedBg, IccColors.ScanCard) < 1.5f)
        assertTrue(contrastRatio(StatusPalette.Dark.selectedBg, IccColors.ScanCard) >= 1.5f)
    }

    @Test
    fun lightPaletteKeepsTheOriginalColours() {
        val l = StatusPalette.Light
        assertEquals(IccColors.Navy, l.selectedBg)
        assertEquals(IccColors.Navy, l.chartAccent)
        assertEquals(Color(0xFFE7F4EC), l.successBg)
        assertEquals(Color(0xFFFDECEA), l.dangerBg)
        assertSame(StatusPalette.Light, StatusPalette.of(dark = false))
        assertSame(StatusPalette.Dark, StatusPalette.of(dark = true))
    }
}
