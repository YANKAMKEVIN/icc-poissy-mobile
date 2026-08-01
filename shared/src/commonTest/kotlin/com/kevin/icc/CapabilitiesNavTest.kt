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
    fun plainUserOnlySeesPassenger() {
        val tabs = availableTabs(session())
        assertEquals(listOf(AppTab.Passenger), tabs)
    }

    @Test
    fun usherSeesAttendance() {
        val tabs = availableTabs(session(roles = listOf(Roles.STAR), capabilities = Capabilities(scan = true)))
        assertTrue(AppTab.Attendance in tabs)
        assertFalse(AppTab.Driver in tabs)
    }

    @Test
    fun driverSeesDriveTab() {
        val tabs = availableTabs(session(capabilities = Capabilities(navetteDrive = true)))
        assertTrue(AppTab.Driver in tabs)
    }

    @Test
    fun adminSeesSupervision() {
        val tabs = availableTabs(session(roles = listOf(Roles.USER, Roles.ADMIN)))
        assertTrue(AppTab.AdminShuttles in tabs)
    }

    @Test
    fun viewerSeesAttendanceWithoutScan() {
        val tabs = availableTabs(session(capabilities = Capabilities(affluenceView = true)))
        assertTrue(AppTab.Attendance in tabs)
    }
}
