package com.kevin.icc.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Service(
    val id: Int,
    val name: String,
    val date: String,
    val time: String? = null,
    val location: String? = null,
    val capacity: Int? = null,
    /** Scans so far, from GET /services (no extra call per service). */
    val count: Int? = null
)

@Serializable
data class ServicesResponse(
    val services: List<Service> = emptyList(),
    val closestId: Int? = null
)

@Serializable
data class UserSummary(
    val id: Int,
    val name: String
)

/** Result of a check-in (scan / manual / guest / child). */
@Serializable
data class ScanResult(
    val status: String,
    val user: String? = null,
    /** Id of the attendance row, used to cancel it (DELETE /attendance/{id}). */
    val attendanceId: Int? = null,
    val scannedAt: String? = null
) {
    val alreadyPresent: Boolean get() = status == "already"
}

@Serializable
data class CountResponse(val count: Int = 0)

@Serializable
data class RecentScan(
    val name: String,
    val time: String? = null
)

/** Live attendance totals for a service (GET /attendance/monitoring/{id}). */
@Serializable
data class Monitoring(
    val service: Service,
    val total: Int = 0,
    val capacity: Int? = null,
    val pct: Int? = null,
    val unique: Int = 0,
    val adults: Int = 0,
    val children: Int = 0,
    val recent: Int = 0,
    val firstVisit: Int = 0,
    val lastScanTime: String? = null,
    val recentScans: List<RecentScan> = emptyList()
)

@Serializable
data class LinkResult(
    val status: String,
    val user: String? = null
)

enum class Gender(val wire: String) { Male("M"), Female("F") }

/** One time bucket of arrivals for the affluence graph (proposed timeline endpoint). */
@Serializable
data class ArrivalBucket(
    val time: String,
    val count: Int
)

@Serializable
data class TimelineResponse(
    val buckets: List<ArrivalBucket> = emptyList()
)

/** One line of GET /attendance/{serviceId}/list: a present person, in arrival order. */
@Serializable
data class AttendanceEntry(
    val id: Int,
    val name: String,
    /** "HH:mm" in Paris time; null for a person added after the service. */
    val time: String? = null,
    val type: String = "member"
)
