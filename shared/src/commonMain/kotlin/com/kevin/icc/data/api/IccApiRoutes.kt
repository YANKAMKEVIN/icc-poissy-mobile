package com.kevin.icc.data.api

/** Centralised endpoint paths (see api-doc.yaml). */
object IccApiRoutes {
    const val API = "/api/v1"

    // Auth
    const val LOGIN = "$API/auth/login"
    const val REFRESH = "$API/auth/refresh"
    const val LOGOUT = "$API/auth/logout"
    const val ME = "$API/me"
    const val ME_AVATAR = "$API/me/avatar"
    const val ME_PASSWORD = "$API/me/password"

    // Navette
    const val NAVETTE_CONFIG = "$API/navette/config"
    const val NAVETTE_ME = "$API/navette/me"
    const val NAVETTE_ACTIVE = "$API/navette/active"
    const val NAVETTE_POSITION = "$API/navette/position"
    const val NAVETTE_STOP = "$API/navette/stop"
    const val NAVETTE_STATUS = "$API/navette/status"

    // Affluence
    const val SERVICES = "$API/services"
    const val STATS_ATTENDANCE = "$API/stats/attendance"
    const val ATTENDANCE_SCAN = "$API/attendance/scan"
    const val ATTENDANCE_SEARCH = "$API/attendance/search"
    const val ATTENDANCE_MANUAL = "$API/attendance/manual"
    const val ATTENDANCE_GUEST = "$API/attendance/guest"
    const val ATTENDANCE_CHILD = "$API/attendance/child"
    fun attendanceCount(serviceId: Int) = "$API/attendance/count/$serviceId"
    fun attendanceMonitoring(serviceId: Int) = "$API/attendance/monitoring/$serviceId"
    // Proposed (not yet implemented server-side): arrivals bucketed by time, for the affluence graph.
    fun attendanceTimeline(serviceId: Int) = "$API/attendance/$serviceId/timeline"
    fun attendanceLink(id: Int, userId: Int) = "$API/attendance/$id/link/$userId"
    fun attendanceDelete(id: Int) = "$API/attendance/$id"
    fun attendanceList(serviceId: Int) = "$API/attendance/$serviceId/list"
}
