package com.kevin.icc.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class GeoPoint(
    val label: String = "",
    val lat: Double,
    val lng: Double
)

@Serializable
data class ShuttleConfig(
    val church: GeoPoint,
    val station1: GeoPoint,
    val station2: GeoPoint,
    val layoverMinutes: Int = 0
)

enum class ShuttlePhase(val wire: String) {
    Morning("morning"),
    InterService("inter_service"),
    AfterService("after_service");

    companion object {
        fun fromWire(value: String?): ShuttlePhase? = entries.firstOrNull { it.wire == value }
    }
}

enum class ShuttleDirection(val wire: String) {
    ChurchToStation("church_to_station"),
    StationToChurch("station_to_church"),
    Waiting("waiting");

    companion object {
        fun fromWire(value: String?): ShuttleDirection? = entries.firstOrNull { it.wire == value }
    }
}

/** Full driver/admin shuttle state (GET /navette/me, POST /navette/position, GET /navette/active). */
@Serializable
data class ShuttleStatus(
    val id: Int? = null,
    val stationId: Int = 1,
    val isActive: Boolean = false,
    val phase: String? = null,
    val direction: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val etaSeconds: Int? = null,
    val returnEtaSeconds: Int? = null,
    val distanceMeters: Int? = null,
    val updatedAt: String? = null,
    val health: ShuttleHealth? = null,
    // Only present on the admin supervision feed.
    val driver: String? = null
)

/** Auto-stop diagnostic for an active shuttle. */
@Serializable
data class ShuttleHealth(
    val suspect: Boolean = false,
    val far: Boolean = false,
    val stale: Boolean = false,
    val shouldAutoStop: Boolean = false,
    val distanceMeters: Int? = null,
    val secondsSinceUpdate: Int? = null,
    val reasons: List<String> = emptyList()
)

@Serializable
data class BusPosition(
    val id: Int,
    val stationId: Int,
    val lat: Double,
    val lng: Double
)

/**
 * Passenger feed (GET /navette/status).
 *
 * `shuttles` is intentionally kept as a raw JSON map: when a shuttle is inactive the backend
 * returns `{"active": false}` instead of a full ShuttleStatus, so we parse it tolerantly via
 * [ShuttleFeed.stationStates] rather than forcing a strict shape.
 */
@Serializable
data class ShuttleFeed(
    val config: ShuttleConfig,
    val shuttles: JsonObject = JsonObject(emptyMap()),
    val buses: List<BusPosition> = emptyList()
)

/** Human-friendly per-station state derived from the tolerant [ShuttleFeed.shuttles] map. */
data class StationState(
    val stationId: Int,
    val active: Boolean,
    val waitSeconds: Int?
)
