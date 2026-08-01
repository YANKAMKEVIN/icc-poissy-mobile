package com.kevin.icc

import com.kevin.icc.domain.model.Service
import com.kevin.icc.domain.model.computeAttendanceStats
import kotlin.test.Test
import kotlin.test.assertEquals

class AttendanceStatsTest {

    // 2026-07-19 is a Sunday; 2026-07-17 a Friday; 2026-07-12 the previous Sunday.
    private val services = listOf(
        Service(id = 22, name = "1er culte", date = "2026-07-19", time = "09:30"),
        Service(id = 23, name = "2e culte", date = "2026-07-19", time = "12:30"),
        Service(id = 24, name = "Culte EJP", date = "2026-07-19", time = "15:00"),
        Service(id = 25, name = "Vendredi des Assoiffés", date = "2026-07-17", time = "20:00"),
        Service(id = 19, name = "1er culte", date = "2026-07-12", time = "09:30")
    )
    private val counts = mapOf(22 to 86, 23 to 58, 24 to 16, 25 to 16, 19 to 70)

    @Test
    fun twoFirstCultesIsSumOfFirstTwoSundayCultes() {
        val stats = computeAttendanceStats(services, counts)
        assertEquals(86 + 58, stats.twoFirstCultesTotal)
    }

    @Test
    fun weekTotalIncludesAllCultesOfLatestWeek() {
        val stats = computeAttendanceStats(services, counts)
        // Latest week (13–19 Jul): 22+23+24 (Sun) + 25 (Fri) = 86+58+16+16
        assertEquals(86 + 58 + 16 + 16, stats.weekTotalCumulative)
    }

    @Test
    fun sundaySeriesHasOneBarPerSunday() {
        val stats = computeAttendanceStats(services, counts)
        // Two Sundays: 12 Jul (70) and 19 Jul (86+58+16=160), chronological.
        assertEquals(2, stats.sundays.size)
        assertEquals(70, stats.sundays.first().total)
        assertEquals(160, stats.sundays.last().total)
    }

    @Test
    fun distinctNotAvailableClientSide() {
        assertEquals(false, computeAttendanceStats(services, counts).distinctAvailable)
    }
}
