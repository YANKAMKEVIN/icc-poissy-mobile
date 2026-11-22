package com.kevin.icc.core.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/** Observable state of a [PlatformWebView], updated by the platform implementation. */
@Stable
class WebViewState {
    var isLoading by mutableStateOf(true)
    /** 0..1; iOS only reports coarse steps. */
    var progress by mutableFloatStateOf(0f)
    var canGoBack by mutableStateOf(false)
    var pageTitle by mutableStateOf<String?>(null)
    var currentUrl by mutableStateOf<String?>(null)
    /** Set when the main page failed to load (offline, DNS…); cleared on the next load. */
    var errorMessage by mutableStateOf<String?>(null)
    /** Incremented each time a main page finishes loading (one event per load, unlike the URL). */
    var finishedLoads by mutableIntStateOf(0)

    internal var navigator: WebNavigator? = null

    fun goBack() { navigator?.goBack() }

    fun reload() {
        errorMessage = null
        navigator?.reload()
    }

    /** Runs a script in the current page (result ignored). */
    fun evaluateJavascript(script: String) { navigator?.evaluateJavascript(script) }
}

internal interface WebNavigator {
    fun goBack()
    fun reload()
    fun evaluateJavascript(script: String)
}

/**
 * Native web view (Android `WebView`, iOS `WKWebView`) with persistent cookies, so a login done on
 * the site is kept between launches (« Connexion auto. » on the site keeps it beyond the session).
 * Pages are shown as the site renders them: no CSS injection; the only script run is the login
 * form autofill (see `SiteAutofill`).
 *
 * [shouldIntercept] is called for each main-frame navigation; return true to cancel it (the caller
 * then handles the URL itself: native screen, external app…).
 */
@Composable
expect fun PlatformWebView(
    url: String,
    state: WebViewState,
    shouldIntercept: (String) -> Boolean,
    modifier: Modifier = Modifier
)

/** Drops the web session (cookies, storage), so the next app user doesn't inherit it. Main thread. */
expect fun clearWebSession()
