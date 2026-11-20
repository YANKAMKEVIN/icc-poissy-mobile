package com.kevin.icc.core.util

import kotlin.test.Test
import kotlin.test.assertEquals

class DistanceFormatTest {

    @Test
    fun metresUnderAKilometre() {
        assertEquals("0 m", formatDistanceFr(0))
        assertEquals("850 m", formatDistanceFr(850))
        assertEquals("999 m", formatDistanceFr(999))
    }

    @Test
    fun kilometresWithAFrenchDecimalComma() {
        assertEquals("1,2 km", formatDistanceFr(1234))
        assertEquals("1 km", formatDistanceFr(1000))
        assertEquals("2 km", formatDistanceFr(1960))
        assertEquals("12,5 km", formatDistanceFr(12_480))
    }

    @Test
    fun etaInWholeMinutes() {
        assertEquals("< 1 min", formatEtaFr(30))
        assertEquals("1 min", formatEtaFr(60))
        assertEquals("7 min", formatEtaFr(7 * 60 + 40))
    }
}
