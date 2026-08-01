package com.kevin.icc

import com.kevin.icc.data.repository.parsePassengerStations
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShuttleFeedParsingTest {

    private fun shuttles(json: String) = Json.parseToJsonElement(json).jsonObject

    @Test
    fun parsesInactiveShuttlesShape() {
        // The real backend returns this compact shape when nothing is running.
        val stations = parsePassengerStations(shuttles("""{"1":{"active":false},"2":{"active":false}}"""))
        assertEquals(2, stations.size)
        assertFalse(stations[0].active)
        assertNull(stations[0].waitSeconds)
    }

    @Test
    fun parsesActiveShuttleWithEta() {
        val stations = parsePassengerStations(
            shuttles("""{"1":{"active":true,"etaSeconds":180},"2":{"active":false}}""")
        )
        assertTrue(stations.first { it.stationId == 1 }.active)
        assertEquals(180, stations.first { it.stationId == 1 }.waitSeconds)
    }

    @Test
    fun parsesRealActiveShapeWithStationNextSeconds() {
        // Exact shape returned by the live backend for an active shuttle.
        val stations = parsePassengerStations(
            shuttles(
                """{"1":{"stationNextSeconds":1120,"stationFollowingSeconds":2065,""" +
                    """"active":true,"showStation":true,"showChurch":false},"2":{"active":false}}"""
            )
        )
        val s1 = stations.first { it.stationId == 1 }
        assertTrue(s1.active)
        assertEquals(1120, s1.waitSeconds)
    }

    @Test
    fun sortsByStationId() {
        val stations = parsePassengerStations(shuttles("""{"2":{"active":false},"1":{"active":false}}"""))
        assertEquals(listOf(1, 2), stations.map { it.stationId })
    }
}
