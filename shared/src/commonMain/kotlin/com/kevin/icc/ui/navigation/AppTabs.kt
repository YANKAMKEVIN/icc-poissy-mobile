package com.kevin.icc.ui.navigation

import com.kevin.icc.domain.model.AuthSession
import com.kevin.icc.domain.model.Roles
import com.kevin.icc.domain.model.hasRole

import iccmobile.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource

/** Top-level destinations. Availability is derived purely from the session's capabilities/roles. */
enum class AppTab(val labelRes: StringResource) {
    Passenger(Res.string.nav_shuttle),
    Driver(Res.string.nav_drive),
    AdminShuttles(Res.string.nav_supervision),
    Attendance(Res.string.nav_attendance),
    Stats(Res.string.nav_stats)
}

/**
 * Computes the tabs an authenticated user may see.
 *  - Passenger: always (any signed-in user).
 *  - Driver: capability navetteDrive.
 *  - AdminShuttles: ROLE_ADMIN.
 *  - Attendance: capability scan OR affluenceView.
 */
fun availableTabs(session: AuthSession): List<AppTab> = buildList {
    add(AppTab.Passenger)
    if (session.capabilities.navetteDrive) add(AppTab.Driver)
    if (session.user.roles.hasRole(Roles.ADMIN)) add(AppTab.AdminShuttles)
    if (session.capabilities.scan || session.capabilities.affluenceView) add(AppTab.Attendance)
    if (session.capabilities.affluenceView) add(AppTab.Stats)
}
