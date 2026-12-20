package com.kevin.icc.data.repository

import com.kevin.icc.data.api.GuestRequest
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.core.util.isoNowSeconds
import com.kevin.icc.core.util.newIdempotencyKey
import com.kevin.icc.domain.model.AttendanceEntry
import com.kevin.icc.domain.model.Gender
import com.kevin.icc.domain.model.LinkResult
import com.kevin.icc.domain.model.Monitoring
import com.kevin.icc.domain.model.ScanResult
import com.kevin.icc.domain.model.Service
import com.kevin.icc.domain.model.UserSummary

open class AttendanceRepository(private val remote: IccRemoteDataSource) {

    data class Services(val services: List<Service>, val closestId: Int?)

    suspend fun services(): Services {
        val response = remote.services()
        return Services(response.services, response.closestId)
    }

    suspend fun attendanceStats(): com.kevin.icc.domain.model.AttendanceStatsResponse =
        remote.attendanceStats()

    open suspend fun scan(token: String, serviceId: Int, scannedAt: String = isoNowSeconds()): ScanResult =
        remote.scan(token, serviceId, scannedAt)

    /** Search members by name. Enforces the API's 2-char minimum client-side. */
    open suspend fun search(query: String): List<UserSummary> {
        val trimmed = query.trim()
        if (trimmed.length < MIN_QUERY) return emptyList()
        return remote.search(trimmed)
    }

    open suspend fun checkInMember(userId: Int, serviceId: Int, scannedAt: String = isoNowSeconds()): ScanResult =
        remote.manual(userId, serviceId, scannedAt)

    suspend fun checkInGuest(
        serviceId: Int,
        firstname: String,
        lastname: String,
        gender: Gender?,
        firstVisit: Boolean,
        scannedAt: String = isoNowSeconds(),
        idempotencyKey: String = newIdempotencyKey()
    ): ScanResult = remote.guest(
        GuestRequest(
            serviceId = serviceId,
            firstname = firstname.ifBlank { null },
            lastname = lastname.ifBlank { null },
            gender = gender?.wire,
            firstVisit = firstVisit,
            scannedAt = scannedAt
        ),
        idempotencyKey
    )

    open suspend fun checkInChild(
        serviceId: Int,
        scannedAt: String = isoNowSeconds(),
        idempotencyKey: String = newIdempotencyKey()
    ): ScanResult = remote.child(serviceId, scannedAt, idempotencyKey)

    /** Everyone present at a service, for the management screen (needs attendance.manage). */
    open suspend fun attendanceList(serviceId: Int): List<AttendanceEntry> = remote.attendanceList(serviceId)

    suspend fun count(serviceId: Int): Int = remote.count(serviceId).count

    suspend fun monitoring(serviceId: Int): Monitoring = remote.monitoring(serviceId)

    /**
     * Arrival buckets for the affluence graph. Returns null when the timeline endpoint is not
     * (yet) available server-side, so the UI can degrade gracefully.
     */
    suspend fun timeline(serviceId: Int): List<com.kevin.icc.domain.model.ArrivalBucket>? =
        try {
            remote.timeline(serviceId).buckets
        } catch (e: com.kevin.icc.domain.model.IccApiException) {
            null
        }

    suspend fun linkGuestToMember(attendanceId: Int, userId: Int): LinkResult =
        remote.link(attendanceId, userId)

    open suspend fun deleteAttendance(attendanceId: Int) = remote.delete(attendanceId)

    companion object {
        const val MIN_QUERY = 2
    }
}
