package com.kevin.icc.domain.model

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.isoDayNumber

/** A calendar week (Mon–Sun) with the cultes that fall inside it. */
data class WeekGroup(
    val weekStartIso: String,
    val label: String,
    val services: List<Service>
)

private val frenchMonthsShort = listOf(
    "janv.", "févr.", "mars", "avr.", "mai", "juin",
    "juil.", "août", "sept.", "oct.", "nov.", "déc."
)

/**
 * Groups cultes by ISO week (Monday start), most recent week first. Cultes with an unparseable
 * date are dropped from grouping.
 */
fun groupServicesByWeek(services: List<Service>): List<WeekGroup> =
    services
        .mapNotNull { service -> mondayOf(service.date)?.let { it to service } }
        .groupBy({ it.first }, { it.second })
        .map { (monday, list) ->
            WeekGroup(
                weekStartIso = monday.toString(),
                label = weekLabel(monday),
                services = list.sortedWith(compareBy({ it.date }, { it.time ?: "" }))
            )
        }
        .sortedByDescending { it.weekStartIso }

private fun mondayOf(dateIso: String): LocalDate? =
    runCatching {
        val date = LocalDate.parse(dateIso)
        date.minus(DatePeriod(days = date.dayOfWeek.isoDayNumber - 1))
    }.getOrNull()

private fun weekLabel(monday: LocalDate): String {
    val sunday = monday.plus(DatePeriod(days = 6))
    val startMonth = frenchMonthsShort[monday.monthNumber - 1]
    val endMonth = frenchMonthsShort[sunday.monthNumber - 1]
    return if (monday.monthNumber == sunday.monthNumber) {
        "Semaine du ${monday.dayOfMonth} au ${sunday.dayOfMonth} $endMonth ${sunday.year}"
    } else {
        "Semaine du ${monday.dayOfMonth} $startMonth au ${sunday.dayOfMonth} $endMonth ${sunday.year}"
    }
}
