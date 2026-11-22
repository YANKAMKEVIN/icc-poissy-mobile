package com.kevin.icc.ui.church

import com.kevin.icc.ui.navigation.AppTab

/** What to do with a link the user follows inside the site's web view. */
sealed interface WebLinkAction {
    /** A page of the site: let the web view load it. */
    data object Load : WebLinkAction
    /** Another site or app (tel:, mailto:, WhatsApp…): hand it to the system. */
    data object External : WebLinkAction
    /** The app already has this screen natively: switch to its tab instead. */
    data class Native(val tab: AppTab) : WebLinkAction
}

object WebLinkPolicy {
    private val siteHosts = setOf("iccpoissy.fr", "www.iccpoissy.fr")

    /** Site routes that the app covers natively. */
    private val nativeRoutes = listOf(
        "/qr/scan" to AppTab.Attendance,
        "/navette/conducteur" to AppTab.Driver
    )

    /** [nativeTabs] = the tabs this user has; a native route they can't open stays on the web. */
    fun decide(url: String, nativeTabs: Collection<AppTab>): WebLinkAction {
        val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase()
        if (scheme == "about" || scheme == "data" || scheme == "blob") return WebLinkAction.Load
        if (scheme != "http" && scheme != "https") return WebLinkAction.External

        val rest = url.substringAfter("://")
        val authority = rest.substringBefore('/').substringBefore('?').substringBefore('#')
        val host = authority.substringAfterLast('@').substringBefore(':').lowercase()
        if (host !in siteHosts) return WebLinkAction.External

        val path = "/" + rest.substringAfter('/', missingDelimiterValue = "")
            .substringBefore('?').substringBefore('#')
        val native = nativeRoutes.firstOrNull { (route, tab) ->
            (path == route || path.startsWith("$route/")) && tab in nativeTabs
        }
        return native?.let { WebLinkAction.Native(it.second) } ?: WebLinkAction.Load
    }
}
