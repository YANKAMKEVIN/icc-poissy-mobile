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
    val layoverMinutes: Int = 0,
    // Automatic shuttle (server-side detection), defaults = backend defaults.
    /** Radius of the stop zones around the church and each station. */
    val stopRadiusMeters: Int = 150,
    /** Time inside a zone before the shuttle is considered parked. */
    val parkedAfterMinutes: Int = 10,
    /** Paris time "HH:mm" switching morning → inter_service, then inter_service → after_service. */
    val morningEndsAt: String = "11:00",
    val interServiceEndsAt: String = "14:00"
)

/** A stop zone: the church or the shuttle's station (`stopAt`, `parkedAt`, `atQuay`). */
enum class StopPlace(val wire: String, val label: String) {
    Church("church", "l'église"),
    Station("station", "la gare");

    companion object {
        fun fromWire(value: String?): StopPlace? = entries.firstOrNull { it.wire == value }
    }
}

/** Computed by the server from the Paris time (the driver no longer picks it). */
enum class ShuttlePhase(val wire: String, val label: String) {
    Morning("morning", "Matin"),
    InterService("inter_service", "Inter-culte"),
    AfterService("after_service", "Fin de culte");

    companion object {
        fun fromWire(value: String?): ShuttlePhase? = entries.firstOrNull { it.wire == value }
    }
}

/**
 * Computed by the server from the GPS track. `null` on the wire = not known yet (startup outside a
 * zone, or just after a departure without a clear trend) — not an error.
 */
enum class ShuttleDirection(val wire: String) {
    ChurchToStation("church_to_station"),
    StationToChurch("station_to_church"),
    /** At quay in a stop zone, see `stopAt`. */
    Waiting("waiting"),
    /** More than `parkedAfterMinutes` in a stop zone: no departure announced. */
    Parked("parked");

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
    /** `church` | `station` while waiting/parked in a stop zone, null en route. */
    val stopAt: String? = null,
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

/** Display label of the server-detected direction, or null when not known yet. */
fun directionLabel(direction: String?, stopAt: String?): String? {
    val at = StopPlace.fromWire(stopAt)?.let { " à ${it.label}" }.orEmpty()
    return when (ShuttleDirection.fromWire(direction)) {
        ShuttleDirection.ChurchToStation -> "Église → Gare"
        ShuttleDirection.StationToChurch -> "Gare → Église"
        ShuttleDirection.Waiting -> "À quai$at"
        ShuttleDirection.Parked -> "En stationnement$at"
        null -> null
    }
}
