package com.kevin.icc

import com.kevin.icc.domain.model.Service
import com.kevin.icc.domain.model.groupServicesByWeek
import com.kevin.icc.domain.model.serviceMomentLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WeekGroupTest {

    private fun svc(id: Int, date: String) = Service(id = id, name = "Culte $id", date = date)

    @Test
    fun groupsSameWeekTogether() {
        // 2026-07-14 (Tue) and 2026-07-19 (Sun) are the same ISO week (Mon 13 → Sun 19).
        val weeks = groupServicesByWeek(listOf(svc(1, "2026-07-14"), svc(2, "2026-07-19")))
        assertEquals(1, weeks.size)
        assertEquals(2, weeks.first().services.size)
    }

    @Test
    fun separatesDifferentWeeks() {
        val weeks = groupServicesByWeek(listOf(svc(1, "2026-07-12"), svc(2, "2026-07-19")))
        assertEquals(2, weeks.size)
    }

    @Test
    fun mostRecentWeekFirst() {
        val weeks = groupServicesByWeek(listOf(svc(1, "2026-07-05"), svc(2, "2026-07-19")))
        assertTrue(weeks.first().services.any { it.id == 2 })
    }

    @Test
    fun dropsUnparseableDates() {
        val weeks = groupServicesByWeek(listOf(svc(1, "not-a-date"), svc(2, "2026-07-19")))
        assertEquals(1, weeks.size)
        assertEquals(2, weeks.first().services.first().id)
    }

    @Test
    fun serviceMomentReadsLikeSpokenFrench() {
        assertEquals(
            "Dimanche 19 juil. · 9 h 30",
            serviceMomentLabel(Service(id = 1, name = "1er culte", date = "2026-07-19", time = "09:30"))
        )
        assertEquals(
            "Vendredi 17 juil. · 20 h",
            serviceMomentLabel(Service(id = 2, name = "Soirée", date = "2026-07-17", time = "20:00"))
        )
        assertEquals("Dimanche 19 juil.", serviceMomentLabel(Service(id = 3, name = "Culte", date = "2026-07-19")))
    }

    @Test
    fun serviceMomentKeepsUnparseableValues() {
        assertEquals("bientôt · le soir", serviceMomentLabel(Service(id = 1, name = "Culte", date = "bientôt", time = "le soir")))
    }
}

