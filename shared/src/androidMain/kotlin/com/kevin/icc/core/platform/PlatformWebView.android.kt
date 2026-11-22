package com.kevin.icc.core.platform

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import io.github.aakira.napier.Napier

@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun PlatformWebView(
    url: String,
    state: WebViewState,
    shouldIntercept: (String) -> Boolean,
    modifier: Modifier
) {
    val intercept by rememberUpdatedState(shouldIntercept)
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                val cookies = CookieManager.getInstance()
                cookies.setAcceptCookie(true)
                cookies.setAcceptThirdPartyCookies(this, false)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                        request.isForMainFrame && intercept(request.url.toString())

                    override fun onPageStarted(view: WebView, pageUrl: String?, favicon: Bitmap?) {
                        state.isLoading = true
                        state.errorMessage = null
                        state.currentUrl = pageUrl
                    }

                    override fun onPageFinished(view: WebView, pageUrl: String?) {
                        state.isLoading = false
                        state.canGoBack = view.canGoBack()
                        state.pageTitle = view.title
                        state.currentUrl = pageUrl
                        state.finishedLoads++
                        // Persist the session cookie right away (the process may be killed later).
                        CookieManager.getInstance().flush()
                    }

                    override fun doUpdateVisitedHistory(view: WebView, pageUrl: String?, isReload: Boolean) {
                        state.canGoBack = view.canGoBack()
                        state.currentUrl = pageUrl
                    }

                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                        if (request.isForMainFrame) {
                            Napier.w("web error ${error.errorCode} ${error.description}", tag = "WebView")
                            state.errorMessage = error.description?.toString().orEmpty()
                            state.isLoading = false
                        }
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView, newProgress: Int) {
                        state.progress = newProgress / 100f
                    }

                    override fun onReceivedTitle(view: WebView, title: String?) {
                        state.pageTitle = title
                    }
                }
                // WebView can't render PDFs (service exports): hand them to DownloadManager with the
                // site cookies so the download is authenticated, then Android opens it.
                setDownloadListener { fileUrl, userAgent, contentDisposition, mimeType, _ ->
                    enqueueDownload(context, fileUrl, userAgent, contentDisposition, mimeType)
                }
                state.navigator = object : WebNavigator {
                    override fun goBack() = this@apply.goBack()
                    override fun reload() = this@apply.reload()
                    override fun evaluateJavascript(script: String) = this@apply.evaluateJavascript(script, null)
                }
                loadUrl(url)
            }
        },
        onRelease = { webView ->
            CookieManager.getInstance().flush()
            state.navigator = null
            webView.stopLoading()
            webView.destroy()
        },
        modifier = modifier
    )
}

private fun enqueueDownload(
    context: Context,
    url: String,
    userAgent: String?,
    contentDisposition: String?,
    mimeType: String?
) {
    runCatching {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) }
            userAgent?.let { addRequestHeader("User-Agent", it) }
            mimeType?.let { setMimeType(it) }
            setTitle(fileName)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            } else {
                // No storage permission needed for the app-specific folder on older versions.
                setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
            }
        }
        (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
        Toast.makeText(context, "Téléchargement : $fileName", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Napier.w("download failed", it, tag = "WebView")
        Toast.makeText(context, "Téléchargement impossible", Toast.LENGTH_SHORT).show()
    }
}

actual fun clearWebSession() {
    // Logout can come from a network thread (refresh failure): WebView APIs need the main thread.
    android.os.Handler(android.os.Looper.getMainLooper()).post {
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }.onFailure { Napier.w("clearWebSession failed", it, tag = "WebView") }
    }
}
