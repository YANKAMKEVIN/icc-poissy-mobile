package com.kevin.icc.ui.navette.passenger

import com.kevin.icc.data.repository.StationWait
import com.kevin.icc.domain.model.StopPlace
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * What the passenger screen shows for one station, in the same order as the web page /navette
 * so both say the same thing: inactive → parked → at quay / en route → per-card times.
 */
sealed interface StationDisplay {
    data object Inactive : StationDisplay

    /** Parked at [place]: no time card at all. */
    data class Parked(val place: StopPlace?) : StationDisplay

    /**
     * Running. [atQuay] = badge "à quai" (null = "en route"). [stale] = last update older than
     * [STALE_AFTER_SECONDS]: show a warning instead of the times.
     */
    data class Live(val atQuay: StopPlace?, val cards: List<WaitCard>, val stale: Boolean) : StationDisplay
}

/** One time card: next passage at the station, or next departure from the church. */
data class WaitCard(val place: StopPlace, val next: String, val following: String?)

const val STALE_AFTER_SECONDS = 30

@OptIn(ExperimentalTime::class)
fun StationWait.display(now: Instant = Clock.System.now()): StationDisplay {
    if (!active) return StationDisplay.Inactive
    parkedAt?.let { return StationDisplay.Parked(it) }
    val cards = buildList {
        if (showStation) add(WaitCard(StopPlace.Station, nextPassage(waitSeconds, StopPlace.Station, atQuay), followingPassage(followingSeconds)))
        if (showChurch) add(WaitCard(StopPlace.Church, nextPassage(churchSeconds, StopPlace.Church, atQuay), followingPassage(churchFollowingSeconds)))
    }
    return StationDisplay.Live(atQuay, cards, stale = isStale(updatedAt, now))
}

/** Rules of the web page: null "—", the at-quay stop "À quai", ≤ 5 s, ≤ 30 s, then rounded minutes (≥ 1). */
fun nextPassage(seconds: Int?, place: StopPlace, atQuay: StopPlace?): String = when {
    place == atQuay -> "À quai"
    seconds == null -> "—"
    seconds <= 5 -> if (place == StopPlace.Church) "Immédiat" else "Arrivée imminente"
    seconds <= 30 -> "À l'approche"
    else -> "${roundedMinutes(seconds)} min"
}

private fun followingPassage(seconds: Int?): String? = seconds?.let { "${roundedMinutes(it)} min" }

private fun roundedMinutes(seconds: Int): Int = maxOf(1, (seconds + 30) / 60)

@OptIn(ExperimentalTime::class)
internal fun isStale(updatedAt: String?, now: Instant): Boolean {
    val updated = updatedAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return false
    return (now - updated).inWholeSeconds > STALE_AFTER_SECONDS
}

/** Card titles. */
fun WaitCard.title(): String = when (place) {
    StopPlace.Station -> "Prochain passage en gare"
    StopPlace.Church -> "Prochain départ de l'église"
}

/** One-line summary for the station list. */
fun StationDisplay.summary(): String = when (this) {
    StationDisplay.Inactive -> "Navette inactive"
    is StationDisplay.Parked -> "Navette en stationnement" + (place?.let { " à ${it.label}" } ?: "")
    is StationDisplay.Live -> when {
        stale -> "Données non mises à jour depuis plus de 30 s"
        atQuay != null -> "Navette à quai à ${atQuay.label}"
        else -> "Navette en route"
    }
}
