package com.kevin.icc

import com.kevin.icc.data.repository.parsePassengerStations
import com.kevin.icc.domain.model.StopPlace
import com.kevin.icc.domain.model.directionLabel
import com.kevin.icc.ui.navette.passenger.StationDisplay
import com.kevin.icc.ui.navette.passenger.WaitCard
import com.kevin.icc.ui.navette.passenger.display
import com.kevin.icc.ui.navette.passenger.nextPassage
import com.kevin.icc.ui.navette.passenger.summary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** Passenger rendering of the automatic shuttle feed (back migration note, 28/10/2026). */
@OptIn(ExperimentalTime::class)
class PassengerDisplayTest {

    private val now = Instant.parse("2026-11-01T12:31:20+01:00")

    private fun station(json: String) =
        parsePassengerStations(Json.parseToJsonElement("""{"1":$json}""").jsonObject).single()

    @Test
    fun atQuayAtStation_showsBothCardsWithTheOtherStopTime() {
        // Example from the back's note.
        val st = station(
            """{"active":true,"stationNextSeconds":0,"stationFollowingSeconds":1240,
               "churchDepartureSeconds":590,"churchFollowingDepartureSeconds":1830,
               "showStation":true,"showChurch":true,"parkedAt":null,"atQuay":"station",
               "updatedAt":"2026-11-01T12:31:10+01:00"}"""
        )
        val d = st.display(now)
        assertEquals(
            StationDisplay.Live(
                atQuay = StopPlace.Station,
                cards = listOf(
                    WaitCard(StopPlace.Station, "À quai", "21 min"),
                    WaitCard(StopPlace.Church, "10 min", "31 min")
                ),
                stale = false
            ),
            d
        )
        assertEquals("Navette à quai à la gare", d.summary())
    }

    @Test
    fun parked_hidesEveryTime() {
        val d = station("""{"active":true,"parkedAt":"church","stationNextSeconds":null,"showStation":true}""").display(now)
        assertEquals(StationDisplay.Parked(StopPlace.Church), d)
        assertEquals("Navette en stationnement à l'église", d.summary())
    }

    @Test
    fun inactive_winsOverEverything() {
        assertEquals(StationDisplay.Inactive, station("""{"active":false}""").display(now))
    }

    @Test
    fun oldUpdate_isStale() {
        val d = station("""{"active":true,"stationNextSeconds":300,"updatedAt":"2026-11-01T12:30:00+01:00"}""").display(now)
        assertTrue((d as StationDisplay.Live).stale)
        assertEquals("Données non mises à jour depuis plus de 30 s", d.summary())
    }

    @Test
    fun nextPassageRules() {
        assertEquals("—", nextPassage(null, StopPlace.Station, null))
        assertEquals("Arrivée imminente", nextPassage(5, StopPlace.Station, null))
        assertEquals("Immédiat", nextPassage(3, StopPlace.Church, null))
        assertEquals("À l'approche", nextPassage(30, StopPlace.Station, null))
        assertEquals("1 min", nextPassage(31, StopPlace.Station, null))
        assertEquals("3 min", nextPassage(170, StopPlace.Church, null))
        assertEquals("À quai", nextPassage(400, StopPlace.Church, StopPlace.Church))
    }

    @Test
    fun legacyFeed_withoutShowFlags_stillShowsTheStationCard() {
        val d = station("""{"active":true,"stationNextSeconds":120}""").display(now) as StationDisplay.Live
        assertEquals(listOf(WaitCard(StopPlace.Station, "2 min", null)), d.cards)
    }

    @Test
    fun driverDirectionLabels() {
        assertEquals("Église → Gare", directionLabel("church_to_station", null))
        assertEquals("À quai à la gare", directionLabel("waiting", "station"))
        assertEquals("En stationnement à l'église", directionLabel("parked", "church"))
        assertEquals(null, directionLabel(null, null))
    }
}
