package com.kevin.icc.domain.model

import kotlinx.serialization.Serializable

/** Server-computed attendance stats (GET /stats/attendance). */
@Serializable
data class AttendanceStatsResponse(
    val sunday: StatSeriesGroup = StatSeriesGroup(),
    val weekday: StatSeries = StatSeries(),
    val cultes: Map<String, CulteAverage> = emptyMap(),
    val lastSunday: LastSundayStat? = null,
    val uniqueAttendees: Int? = null
) {
    val isEmpty: Boolean get() = sunday.data.isEmpty() && weekday.data.isEmpty()
}

@Serializable
data class StatSeriesGroup(
    val labels: List<String> = emptyList(),
    val data: List<Int> = emptyList(),
    /** Per-service breakdown, keyed "all" / "first" / "second" / "ejp". */
    val series: Map<String, StatSeries> = emptyMap()
)

@Serializable
data class StatSeries(
    val label: String = "",
    val labels: List<String> = emptyList(),
    val data: List<Int> = emptyList()
)

@Serializable
data class CulteAverage(
    val label: String = "",
    val average: Double = 0.0,
    val trend: StatTrend? = null
)

@Serializable
data class StatTrend(
    val label: String = "",
    val colorClass: String = "",
    val icon: String = ""
)

@Serializable
data class LastSundayStat(
    val date: String = "",
    val total: Int = 0
)
