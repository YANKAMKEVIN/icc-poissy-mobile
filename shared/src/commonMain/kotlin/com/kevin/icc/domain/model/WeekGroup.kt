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

private val frenchDays = listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")

/**
 * When a culte happens, as said aloud: "Dimanche 19 juil. · 9 h 30" (or "· 10 h" on the hour).
 * Falls back to the raw date / time when they cannot be parsed.
 */
fun serviceMomentLabel(service: Service): String {
    val day = runCatching { LocalDate.parse(service.date) }.getOrNull()?.let { date ->
        val name = frenchDays[date.dayOfWeek.isoDayNumber - 1].replaceFirstChar { it.uppercase() }
        "$name ${date.dayOfMonth} ${frenchMonthsShort[date.monthNumber - 1]}"
    } ?: service.date
    val time = service.time?.let(::frenchTime)
    return listOfNotNull(day, time).joinToString(" · ")
}

/** "09:30" → "9 h 30", "10:00" → "10 h"; anything else is returned as is. */
fun frenchTime(time: String): String {
    val parts = time.split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull() ?: return time
    val minute = parts.getOrNull(1)?.toIntOrNull() ?: return time
    return if (minute == 0) "$hour h" else "$hour h ${minute.toString().padStart(2, '0')}"
}
