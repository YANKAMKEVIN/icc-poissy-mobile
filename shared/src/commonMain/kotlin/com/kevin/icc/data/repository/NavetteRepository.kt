package com.kevin.icc.data.repository

import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.api.PositionRequest
import com.kevin.icc.domain.model.BusPosition
import com.kevin.icc.domain.model.ShuttleConfig
import com.kevin.icc.domain.model.ShuttleDirection
import com.kevin.icc.domain.model.ShuttleFeed
import com.kevin.icc.domain.model.ShuttlePhase
import com.kevin.icc.domain.model.ShuttleStatus
import com.kevin.icc.domain.model.haversineMeters
import com.kevin.icc.data.api.defaultJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class PassengerFeed(
    val config: ShuttleConfig,
    val stations: List<StationWait>,
    val buses: List<BusPosition>
)

data class StationWait(
    val stationId: Int,
    val active: Boolean,
    val waitSeconds: Int?,
    val followingSeconds: Int? = null,
    val busDistanceMeters: Int? = null,
    val updatedAt: String? = null
)

class NavetteRepository(private val remote: IccRemoteDataSource) {

    private var cachedConfig: ShuttleConfig? = null

    suspend fun config(): ShuttleConfig =
        cachedConfig ?: remote.navetteConfig().also { cachedConfig = it }

    /** Passenger feed with tolerant parsing of the `shuttles` map (inactive = `{"active":false}`). */
    suspend fun passengerFeed(): PassengerFeed {
        val feed: ShuttleFeed = remote.navetteStatus()
        cachedConfig = feed.config
        val stations = parsePassengerStations(feed.shuttles).map { st ->
            // Attach the live distance between the station's bus and the station itself.
            val bus = feed.buses.firstOrNull { it.stationId == st.stationId }
            val point = when (st.stationId) {
                1 -> feed.config.station1
                2 -> feed.config.station2
                else -> null
            }
            if (bus != null && point != null) {
                st.copy(busDistanceMeters = haversineMeters(bus.lat, bus.lng, point.lat, point.lng).toInt())
            } else st
        }
        return PassengerFeed(config = feed.config, stations = stations, buses = feed.buses)
    }

    suspend fun myShuttle(): ShuttleStatus = remote.navetteMe()

    /** True between the first accepted position and [stop]: this device is driving a shuttle. */
    var isDriving: Boolean = false
        private set

    suspend fun sendPosition(
        lat: Double,
        lng: Double,
        stationId: Int,
        phase: ShuttlePhase?,
        direction: ShuttleDirection?
    ): ShuttleStatus = remote.sendPosition(
        PositionRequest(
            lat = lat,
            lng = lng,
            stationId = stationId,
            phase = phase?.wire,
            direction = direction?.wire
        )
    ).also { isDriving = true }

    suspend fun stop() = remote.stopShuttle().also { isDriving = false }

    /** Ends the shuttle server-side if this device is driving (logout / screen torn down). */
    suspend fun stopIfDriving() {
        if (!isDriving) return
        try {
            stop()
        } finally {
            isDriving = false
        }
    }

    /** Admin supervision: list of active shuttles (each may carry driver + health). */
    suspend fun activeShuttles(): List<ShuttleStatus> {
        val root: JsonObject = remote.navetteActive()
        val shuttles = root["shuttles"] ?: return emptyList()
        return runCatching {
            defaultJson.decodeFromJsonElement(
                kotlinx.serialization.builtins.ListSerializer(ShuttleStatus.serializer()),
                shuttles
            )
        }.getOrDefault(emptyList())
    }

}

/**
 * Tolerant parsing of the `shuttles` map from GET /navette/status. Inactive stations arrive as
 * `{"active": false}`, active ones as a fuller object — both are handled.
 */
fun parsePassengerStations(shuttles: JsonObject): List<StationWait> =
    shuttles.mapNotNull { (key, value) ->
        val stationId = key.toIntOrNull() ?: return@mapNotNull null
        val obj = value as? JsonObject ?: return@mapNotNull null
        val active = obj["active"]?.jsonPrimitive?.booleanOrNull
            ?: obj["isActive"]?.jsonPrimitive?.booleanOrNull ?: false
        // When a shuttle is active the wait time lives in `stationNextSeconds`; keep the older
        // field names as fallbacks.
        val wait = obj["stationNextSeconds"]?.jsonPrimitive?.intOrNull
            ?: obj["etaSeconds"]?.jsonPrimitive?.intOrNull
            ?: obj["waitSeconds"]?.jsonPrimitive?.intOrNull
        val following = obj["stationFollowingSeconds"]?.jsonPrimitive?.intOrNull
        val updatedAt = obj["updatedAt"]?.jsonPrimitive?.contentOrNull
        StationWait(stationId, active, wait, following, updatedAt = updatedAt)
    }.sortedBy { it.stationId }
