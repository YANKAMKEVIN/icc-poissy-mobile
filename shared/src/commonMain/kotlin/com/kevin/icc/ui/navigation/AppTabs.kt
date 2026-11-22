package com.kevin.icc.ui.navigation

import com.kevin.icc.core.platform.AppBuildConfig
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
    Stats(Res.string.nav_stats),
    Church(Res.string.nav_church)
}

/**
 * Computes the tabs an authenticated user may see.
 *  - Passenger (Navette): debug builds only — WIP, hidden in prod.
 *  - Driver: capability navetteDrive.
 *  - AdminShuttles: ROLE_ADMIN.
 *  - Attendance: capability scan OR affluenceView.
 *  - Church (site sections in a web view): ROLE_ADMIN for now; the site enforces finer rights.
 *
 * May return an empty list (e.g. a prod user with no capabilities); callers must handle it.
 * [navetteEnabled] defaults to the dev environment (flavor); injectable for tests.
 */
fun availableTabs(
    session: AuthSession,
    navetteEnabled: Boolean = AppBuildConfig.isDevEnvironment
): List<AppTab> = buildList {
    if (navetteEnabled) add(AppTab.Passenger)
    if (session.capabilities.navetteDrive) add(AppTab.Driver)
    if (session.user.roles.hasRole(Roles.ADMIN)) add(AppTab.AdminShuttles)
    if (session.capabilities.scan || session.capabilities.affluenceView) add(AppTab.Attendance)
    if (session.capabilities.affluenceView) add(AppTab.Stats)
    if (session.user.roles.hasRole(Roles.ADMIN)) add(AppTab.Church)
}
