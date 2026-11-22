package com.kevin.icc.core.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import io.github.aakira.napier.Napier
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSDate
import platform.Foundation.distantPast
import platform.Foundation.NSError
import platform.Foundation.NSURL
import platform.Foundation.NSURLErrorCancelled
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.NSURLRequest
import platform.WebKit.WKNavigation
import platform.WebKit.WKNavigationAction
import platform.WebKit.WKNavigationActionPolicy
import platform.WebKit.WKNavigationDelegateProtocol
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.WebKit.WKWebsiteDataStore
import platform.darwin.NSObject

/** WKWebView embedded via UIKitView; cookies live in the persistent default data store. */
@OptIn(ExperimentalForeignApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
actual fun PlatformWebView(
    url: String,
    state: WebViewState,
    shouldIntercept: (String) -> Boolean,
    modifier: Modifier
) {
    val intercept by rememberUpdatedState(shouldIntercept)
    // WKWebView.navigationDelegate is weak: keep a strong reference for the composable's lifetime.
    val delegate = remember(state) { WebNavigationDelegate(state) { intercept(it) } }
    UIKitView(
        factory = {
            val configuration = WKWebViewConfiguration().apply {
                websiteDataStore = WKWebsiteDataStore.defaultDataStore()
            }
            WKWebView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0), configuration = configuration).apply {
                navigationDelegate = delegate
                allowsBackForwardNavigationGestures = true
                state.navigator = object : WebNavigator {
                    override fun goBack() { this@apply.goBack() }
                    override fun reload() { this@apply.reload() }
                    override fun evaluateJavascript(script: String) {
                        this@apply.evaluateJavaScript(script, completionHandler = null)
                    }
                }
                NSURL.URLWithString(url)?.let { loadRequest(NSURLRequest.requestWithURL(it)) }
            }
        },
        onRelease = { webView ->
            state.navigator = null
            webView.stopLoading()
            webView.navigationDelegate = null
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalForeignApi::class)
private class WebNavigationDelegate(
    private val state: WebViewState,
    private val intercept: (String) -> Boolean
) : NSObject(), WKNavigationDelegateProtocol {

    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationAction: WKNavigationAction,
        decisionHandler: (WKNavigationActionPolicy) -> Unit
    ) {
        val action = decidePolicyForNavigationAction
        val targetFrame = action.targetFrame
        val requestUrl = action.request.URL?.absoluteString
        // Sub-frame loads (iframes) are never intercepted.
        if (targetFrame != null && !targetFrame.mainFrame) {
            decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyAllow)
            return
        }
        if (requestUrl != null && intercept(requestUrl)) {
            decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyCancel)
            return
        }
        if (targetFrame == null) {
            // target="_blank": no new window in the app, open it in place.
            decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyCancel)
            webView.loadRequest(action.request)
            return
        }
        decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyAllow)
    }

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didStartProvisionalNavigation: WKNavigation?) {
        state.isLoading = true
        state.errorMessage = null
        state.progress = 0.1f
    }

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didCommitNavigation: WKNavigation?) {
        state.progress = 0.6f
        state.currentUrl = webView.URL?.absoluteString
        state.canGoBack = webView.canGoBack
    }

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didFinishNavigation: WKNavigation?) {
        state.isLoading = false
        state.progress = 1f
        state.canGoBack = webView.canGoBack
        state.pageTitle = webView.title
        state.currentUrl = webView.URL?.absoluteString
        state.finishedLoads++
    }

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didFailProvisionalNavigation: WKNavigation?, withError: NSError) =
        onFailure(withError)

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didFailNavigation: WKNavigation?, withError: NSError) =
        onFailure(withError)

    private fun onFailure(error: NSError) {
        state.isLoading = false
        // Cancelled = our own interception or a redirect superseding the load: not an error.
        if (error.domain == NSURLErrorDomain && error.code == NSURLErrorCancelled) return
        Napier.w("web error ${error.code} ${error.localizedDescription}", tag = "WebView")
        state.errorMessage = error.localizedDescription
    }
}

actual fun clearWebSession() {
    // WebKit data store APIs must run on the main thread; logout may come from elsewhere.
    platform.darwin.dispatch_async(platform.darwin.dispatch_get_main_queue()) {
        WKWebsiteDataStore.defaultDataStore().removeDataOfTypes(
            WKWebsiteDataStore.allWebsiteDataTypes(),
            modifiedSince = NSDate.distantPast(),
            completionHandler = {}
        )
    }
}
