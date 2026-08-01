package com.kevin.icc.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

/** One Sunday's cumulative participation (sum of that day's cultes — may double-count). */
data class SundayBar(val label: String, val total: Int)

/** One service point for the "affluence par service" time series. */
data class ServicePoint(val label: String, val count: Int)

/**
 * Affluence statistics computed client-side from per-culte counts.
 *
 * IMPORTANT: totals are *cumulative* — a person attending both the 1er and 2e culte is counted
 * twice. A de-duplicated (distinct) total requires a backend endpoint; see
 * [distinctAvailable] which stays false until the server provides it.
 */
data class StatsData(
    val weekLabel: String,
    val twoFirstCultesTotal: Int,
    val weekTotalCumulative: Int,
    val sundays: List<SundayBar>,
    val perService: List<ServicePoint> = emptyList(),
    val distinctAvailable: Boolean = false
)

/** Cumulative totals for a single week (shown at the top of that week in Affluence). */
data class WeekSummary(
    val twoFirstCultesTotal: Int,
    val weekTotalCumulative: Int,
    val distinctAvailable: Boolean = false
)

/** Récap for one week's services (2 first Sunday cultes + all cultes of the week). Cumulative. */
fun computeWeekSummary(weekServices: List<Service>, counts: Map<Int, Int>): WeekSummary {
    val sundayCultes = weekServices.filter { isSunday(it.date) }.sortedBy { it.time ?: "" }
    return WeekSummary(
        twoFirstCultesTotal = sundayCultes.take(2).sumOf { counts[it.id] ?: 0 },
        weekTotalCumulative = weekServices.sumOf { counts[it.id] ?: 0 }
    )
}

/** Cultes of the most recent Sunday (for the live monitoring day view); falls back to the latest week. */
fun latestSundayCultes(services: List<Service>): List<Service> {
    val latest = groupServicesByWeek(services).firstOrNull()?.services.orEmpty()
    val sundays = latest.filter { isSunday(it.date) }
    return (if (sundays.isNotEmpty()) sundays else latest).sortedBy { it.time ?: "" }
}

private fun isSunday(dateIso: String): Boolean =
    runCatching { LocalDate.parse(dateIso).dayOfWeek.isoDayNumber == 7 }.getOrDefault(false)

private fun dayMonth(dateIso: String): String =
    runCatching {
        val d = LocalDate.parse(dateIso)
        val dd = d.dayOfMonth.toString().padStart(2, '0')
        val mm = d.monthNumber.toString().padStart(2, '0')
        "$dd/$mm"
    }.getOrDefault(dateIso)

/**
 * Builds affluence stats from the services list and a map of serviceId -> present count.
 * `counts` missing a service is treated as 0.
 */
fun computeAttendanceStats(services: List<Service>, counts: Map<Int, Int>): StatsData {
    val weeks = groupServicesByWeek(services)
    val latest = weeks.firstOrNull()
    val latestServices = latest?.services.orEmpty()

    val latestSundayCultes = latestServices
        .filter { isSunday(it.date) }
        .sortedBy { it.time ?: "" }

    val twoFirst = latestSundayCultes.take(2).sumOf { counts[it.id] ?: 0 }
    val weekTotal = latestServices.sumOf { counts[it.id] ?: 0 }

    val sundays = services
        .filter { isSunday(it.date) }
        .groupBy { it.date }
        .map { (date, list) -> date to list.sumOf { counts[it.id] ?: 0 } }
        .sortedBy { it.first }
        .map { (date, total) -> SundayBar(dayMonth(date), total) }

    // Per-service time series (chronological, last 12) for the area chart.
    val perService = services
        .sortedWith(compareBy({ it.date }, { it.time ?: "" }))
        .takeLast(12)
        .map { ServicePoint(label = dayMonth(it.date), count = counts[it.id] ?: 0) }

    return StatsData(
        weekLabel = latest?.label ?: "—",
        twoFirstCultesTotal = twoFirst,
        weekTotalCumulative = weekTotal,
        sundays = sundays,
        perService = perService
    )
}
