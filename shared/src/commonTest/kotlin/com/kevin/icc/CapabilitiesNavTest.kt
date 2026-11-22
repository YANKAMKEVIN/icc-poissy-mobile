package com.kevin.icc

import com.kevin.icc.domain.model.AuthSession
import com.kevin.icc.domain.model.AuthTokens
import com.kevin.icc.domain.model.Capabilities
import com.kevin.icc.domain.model.Roles
import com.kevin.icc.domain.model.User
import com.kevin.icc.ui.navigation.AppTab
import com.kevin.icc.ui.navigation.availableTabs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

private fun session(
    roles: List<String> = listOf(Roles.USER),
    capabilities: Capabilities = Capabilities()
) = AuthSession(
    user = User(id = 1, username = "u", roles = roles),
    permissions = emptyList(),
    capabilities = capabilities,
    tokens = AuthTokens("a", "r")
)

class CapabilitiesNavTest {

    @Test
    fun debugPlainUserOnlySeesPassenger() {
        val tabs = availableTabs(session(), navetteEnabled = true)
        assertEquals(listOf(AppTab.Passenger), tabs)
    }

    @Test
    fun prodPlainUserHasNoTabs() {
        // Navette (Passenger) is hidden in prod; a user with no capability ends up with no tabs.
        val tabs = availableTabs(session(), navetteEnabled = false)
        assertTrue(tabs.isEmpty())
    }

    @Test
    fun prodHidesNavetteButKeepsAttendance() {
        val tabs = availableTabs(
            session(capabilities = Capabilities(scan = true)),
            navetteEnabled = false
        )
        assertFalse(AppTab.Passenger in tabs)
        assertTrue(AppTab.Attendance in tabs)
    }

    @Test
    fun usherSeesAttendance() {
        val tabs = availableTabs(
            session(roles = listOf(Roles.STAR), capabilities = Capabilities(scan = true)),
            navetteEnabled = true
        )
        assertTrue(AppTab.Attendance in tabs)
        assertFalse(AppTab.Driver in tabs)
    }

    @Test
    fun driverSeesDriveTab() {
        val tabs = availableTabs(session(capabilities = Capabilities(navetteDrive = true)), navetteEnabled = true)
        assertTrue(AppTab.Driver in tabs)
    }

    @Test
    fun adminSeesSupervision() {
        val tabs = availableTabs(session(roles = listOf(Roles.USER, Roles.ADMIN)), navetteEnabled = true)
        assertTrue(AppTab.AdminShuttles in tabs)
    }

    @Test
    fun servantsSeeChurchTab() {
        listOf(Roles.STAR, Roles.AIDE, Roles.ADMIN).forEach { role ->
            val tabs = availableTabs(session(roles = listOf(Roles.USER, role)), navetteEnabled = false)
            assertTrue(AppTab.Church in tabs, "role $role")
        }
    }

    @Test
    fun plainMemberDoesNotSeeChurchTab() {
        val tabs = availableTabs(
            session(roles = listOf(Roles.USER), capabilities = Capabilities(scan = true, affluenceView = true)),
            navetteEnabled = true
        )
        assertFalse(AppTab.Church in tabs)
    }

    @Test
    fun viewerSeesAttendanceWithoutScan() {
        val tabs = availableTabs(session(capabilities = Capabilities(affluenceView = true)), navetteEnabled = true)
        assertTrue(AppTab.Attendance in tabs)
    }
}
