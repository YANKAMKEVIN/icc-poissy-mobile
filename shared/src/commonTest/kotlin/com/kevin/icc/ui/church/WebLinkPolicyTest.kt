package com.kevin.icc.ui.church

import com.kevin.icc.ui.navigation.AppTab
import kotlin.test.Test
import kotlin.test.assertEquals

class WebLinkPolicyTest {
    private val allTabs = AppTab.entries

    @Test
    fun sitePagesLoadInTheWebView() {
        assertEquals(WebLinkAction.Load, WebLinkPolicy.decide("https://www.iccpoissy.fr/admin/users/12", allTabs))
        assertEquals(WebLinkAction.Load, WebLinkPolicy.decide("https://iccpoissy.fr/login?x=1", allTabs))
        assertEquals(WebLinkAction.Load, WebLinkPolicy.decide("https://WWW.ICCPOISSY.FR", allTabs))
        assertEquals(WebLinkAction.Load, WebLinkPolicy.decide("about:blank", allTabs))
    }

    @Test
    fun otherSitesAndAppsOpenExternally() {
        assertEquals(WebLinkAction.External, WebLinkPolicy.decide("tel:+33612345678", allTabs))
        assertEquals(WebLinkAction.External, WebLinkPolicy.decide("mailto:a@b.fr", allTabs))
        assertEquals(WebLinkAction.External, WebLinkPolicy.decide("https://wa.me/33612345678", allTabs))
        // Look-alike host must not be treated as the site.
        assertEquals(WebLinkAction.External, WebLinkPolicy.decide("https://iccpoissy.fr.evil.com/admin", allTabs))
        assertEquals(WebLinkAction.External, WebLinkPolicy.decide("https://www.iccpoissy.fr@evil.com/", allTabs))
    }

    @Test
    fun nativeRoutesSwitchTabWhenTheUserHasIt() {
        assertEquals(WebLinkAction.Native(AppTab.Attendance), WebLinkPolicy.decide("https://www.iccpoissy.fr/qr/scan", allTabs))
        assertEquals(WebLinkAction.Native(AppTab.Driver), WebLinkPolicy.decide("https://www.iccpoissy.fr/navette/conducteur?s=1", allTabs))
    }

    @Test
    fun nativeRoutesStayOnTheWebWithoutTheTab() {
        assertEquals(WebLinkAction.Load, WebLinkPolicy.decide("https://www.iccpoissy.fr/qr/scan", listOf(AppTab.Church)))
        assertEquals(WebLinkAction.Load, WebLinkPolicy.decide("https://www.iccpoissy.fr/qr/scanner-old", allTabs))
    }
}
