package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.example.data.UserSettings
import com.example.webview.AnichinWebViewHelpers
import java.io.ByteArrayInputStream

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AnichinWebViewContainer(
    modifier: Modifier = Modifier,
    initialUrl: String,
    settings: UserSettings,
    isDarkTheme: Boolean,
    isOnline: Boolean,
    isRefreshing: Boolean,
    refreshIndicatorColor: Int,
    refreshBackgroundColor: Int,
    webBackgroundColor: Int,
    onWebViewCreated: (WebView) -> Unit,
    onPageStarted: (url: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onPageFinished: (url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onTitleReceived: (String) -> Unit,
    onPageError: (String) -> Unit,
    onPullToRefresh: () -> Unit,
    onPopupBlocked: () -> Unit,
    onRendererGone: () -> Unit = {},
    onShowCustomView: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onHideCustomView: () -> Unit
) {
    val context = LocalContext.current
    val currentSettings = remember { arrayOf(settings) }.also { it[0] = settings }
    val currentDarkTheme = remember { booleanArrayOf(isDarkTheme) }.also { it[0] = isDarkTheme }
    val currentOnline = remember { booleanArrayOf(isOnline) }.also { it[0] = isOnline }

    val webViewHolder = remember { arrayOfNulls<WebView>(1) }
    val lastAppliedDark = remember { arrayOfNulls<Boolean>(1) }
    val lastAppliedDesktop = remember { arrayOfNulls<Boolean>(1) }
    val lastAppliedAdShield = remember { arrayOfNulls<Boolean>(1) }

    DisposableEffect(Unit) {
        onDispose {
            webViewHolder[0]?.let { wv ->
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.stopLoading()
                wv.destroy()
            }
            webViewHolder[0] = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val swipeRefresh = SwipeRefreshLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setColorSchemeColors(refreshIndicatorColor)
                setProgressBackgroundColorSchemeColor(refreshBackgroundColor)
                setOnRefreshListener { onPullToRefresh() }
            }

            val webView = WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(webBackgroundColor)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER

                AnichinWebViewHelpers.configureWebViewSettings(
                    webView = this,
                    settings = currentSettings[0],
                    isDarkTheme = currentDarkTheme[0],
                    isOnline = currentOnline[0]
                )

                // Pasang perisai iklan, pop-up & layout sebelum halaman mulai dimuat
                AnichinWebViewHelpers.installDocumentStartShield(
                    webView = this,
                    adShieldEnabled = currentSettings[0].adShieldEnabled
                )

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val reqUrl = request?.url?.toString() ?: return false
                        val adShield = currentSettings[0].adShieldEnabled

                        if (AnichinWebViewHelpers.isBlockedPopupUrl(reqUrl, adShield)) {
                            onPopupBlocked()
                            return true
                        }

                        if (!AnichinWebViewHelpers.isAllowedWebScheme(reqUrl)) {
                            if (adShield && !request.hasGesture()) {
                                onPopupBlocked()
                                return true
                            }
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(reqUrl))
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                ctx.startActivity(intent)
                            }
                            return true
                        }

                        // Blokir pengalihan otomatis / pop-up ke domain asing yang tidak tepercaya
                        if (adShield &&
                            request.isForMainFrame &&
                            !AnichinWebViewHelpers.isTrustedNavigationUrl(reqUrl) &&
                            (!request.hasGesture() || request.isRedirect)
                        ) {
                            onPopupBlocked()
                            return true
                        }
                        return false
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString().orEmpty()
                        if (reqUrl.isNotBlank() &&
                            !request!!.isForMainFrame &&
                            AnichinWebViewHelpers.isBlockedPopupUrl(reqUrl, currentSettings[0].adShieldEnabled)
                        ) {
                            return WebResourceResponse(
                                "text/plain",
                                "utf-8",
                                ByteArrayInputStream(ByteArray(0))
                            )
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    private var mainFrameUrl: String = initialUrl

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        if (url != null && view != null) {
                            mainFrameUrl = url
                            if (!AnichinWebViewHelpers.isSecurityVerificationPage(url, view.title)) {
                                AnichinWebViewHelpers.injectAdCleanup(view, currentSettings[0].adShieldEnabled)
                                AnichinWebViewHelpers.injectLayoutCleanup(view)
                            }
                            onPageStarted(url, view.canGoBack(), view.canGoForward())
                        }
                    }

                    override fun onPageCommitVisible(view: WebView?, url: String?) {
                        super.onPageCommitVisible(view, url)
                        if (view != null && !AnichinWebViewHelpers.isSecurityVerificationPage(url, view.title)) {
                            val enableDark = currentDarkTheme[0] && currentSettings[0].webDarkModeEnabled
                            AnichinWebViewHelpers.injectDarkModePolish(view, enableDark)
                            AnichinWebViewHelpers.injectAdCleanup(view, currentSettings[0].adShieldEnabled)
                            AnichinWebViewHelpers.injectLayoutCleanup(view)
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (view != null && url != null) {
                            val isVerifying = AnichinWebViewHelpers.isSecurityVerificationPage(url, view.title)
                            AnichinWebViewHelpers.flushCookies()
                            if (!isVerifying) {
                                val enableDark = currentDarkTheme[0] && currentSettings[0].webDarkModeEnabled
                                AnichinWebViewHelpers.injectDarkModePolish(view, enableDark)
                                AnichinWebViewHelpers.injectAdCleanup(view, currentSettings[0].adShieldEnabled)
                                AnichinWebViewHelpers.injectLayoutCleanup(view)
                            }
                            onPageFinished(url, view.title.orEmpty(), view.canGoBack(), view.canGoForward())
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request?.isForMainFrame == true) {
                            val desc = error?.description?.toString() ?: "Gagal memuat halaman"
                            onPageError(desc)
                        }
                    }

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: android.webkit.SslErrorHandler?,
                        error: android.net.http.SslError?
                    ) {
                        // Selalu batalkan koneksi dengan sertifikat SSL tidak valid demi keamanan.
                        handler?.cancel()
                        val failingUrl = error?.url.orEmpty()
                        val isMainFrame = failingUrl.isNotBlank() && (
                            failingUrl == mainFrameUrl ||
                                failingUrl.trimEnd('/') == mainFrameUrl.trimEnd('/')
                            )
                        if (isMainFrame) {
                            onPageError(
                                "Sertifikat keamanan SSL tidak dapat diverifikasi. Periksa tanggal/jam perangkat atau jaringan Anda."
                            )
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: android.webkit.RenderProcessGoneDetail?
                    ): Boolean {
                        view?.let { deadView ->
                            (deadView.parent as? ViewGroup)?.removeView(deadView)
                            runCatching { deadView.destroy() }
                        }
                        webViewHolder[0] = null
                        onRendererGone()
                        onPageError("Proses tampilan web terhenti. Ketuk Coba Lagi untuk memuat ulang.")
                        return true
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        super.onProgressChanged(view, newProgress)
                        onProgressChanged(newProgress)
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        super.onReceivedTitle(view, title)
                        if (!title.isNullOrBlank()) {
                            onTitleReceived(title)
                        }
                    }

                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        if (view != null && callback != null) {
                            onShowCustomView(view, callback)
                        }
                    }

                    override fun onHideCustomView() {
                        onHideCustomView()
                    }

                    override fun onCreateWindow(
                        view: WebView?,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: android.os.Message?
                    ): Boolean {
                        val adShield = currentSettings[0].adShieldEnabled
                        if (adShield) {
                            val hitUrl = view?.hitTestResult?.extra.orEmpty()
                            if (hitUrl.isNotBlank() &&
                                !AnichinWebViewHelpers.isBlockedPopupUrl(hitUrl, true) &&
                                AnichinWebViewHelpers.isTrustedNavigationUrl(hitUrl) &&
                                isUserGesture
                            ) {
                                view?.loadUrl(hitUrl)
                            } else {
                                onPopupBlocked()
                            }
                            return false
                        }
                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                        val tempWebView = WebView(ctx).apply {
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    popupView: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val targetUrl = request?.url?.toString()
                                    if (!targetUrl.isNullOrBlank()) {
                                        view?.loadUrl(targetUrl)
                                    }
                                    runCatching { popupView?.destroy() }
                                    return true
                                }
                            }
                        }
                        transport.webView = tempWebView
                        resultMsg.sendToTarget()
                        return true
                    }
                }

                setOnScrollChangeListener { v, _, scrollY, _, _ ->
                    val verifying = AnichinWebViewHelpers.isSecurityVerificationPage(url, title)
                    swipeRefresh.isEnabled = !verifying && scrollY == 0 && !v.canScrollVertically(-1)
                }

                loadUrl(initialUrl)
            }

            // Ensure SwipeRefreshLayout only triggers at the very top of WebView content
            swipeRefresh.setOnChildScrollUpCallback { _, _ ->
                webView.scrollY > 0 || webView.canScrollVertically(-1)
            }

            lastAppliedDark[0] = isDarkTheme && settings.webDarkModeEnabled
            lastAppliedDesktop[0] = settings.desktopModeEnabled
            lastAppliedAdShield[0] = settings.adShieldEnabled
            swipeRefresh.addView(webView)
            webViewHolder[0] = webView
            onWebViewCreated(webView)
            swipeRefresh
        },
        update = { swipeRefresh ->
            swipeRefresh.setColorSchemeColors(refreshIndicatorColor)
            swipeRefresh.setProgressBackgroundColorSchemeColor(refreshBackgroundColor)
            if (swipeRefresh.isRefreshing != isRefreshing) {
                swipeRefresh.isRefreshing = isRefreshing
            }
            val webView = webViewHolder[0] ?: return@AndroidView
            val isVerifying = AnichinWebViewHelpers.isSecurityVerificationPage(webView.url, webView.title)
            swipeRefresh.isEnabled = !isVerifying && webView.scrollY == 0 && !webView.canScrollVertically(-1)
            webView.setBackgroundColor(webBackgroundColor)
            AnichinWebViewHelpers.applyCacheStrategy(
                webView.settings,
                settings.cacheStrategy,
                isOnline
            )
            val enableDark = isDarkTheme && settings.webDarkModeEnabled
            if (!isVerifying && lastAppliedDark[0] != enableDark) {
                lastAppliedDark[0] = enableDark
                AnichinWebViewHelpers.applyDarkModeSupport(webView.settings, enableDark)
                AnichinWebViewHelpers.injectDarkModePolish(webView, enableDark)
            }
            val desiredAdShield = settings.adShieldEnabled
            if (lastAppliedAdShield[0] != desiredAdShield) {
                lastAppliedAdShield[0] = desiredAdShield
                AnichinWebViewHelpers.setLiveAdShieldState(webView, desiredAdShield)
                if (desiredAdShield && !isVerifying) {
                    AnichinWebViewHelpers.injectAdCleanup(webView, true)
                }
            }
            val desiredDesktop = settings.desktopModeEnabled
            if (lastAppliedDesktop[0] != desiredDesktop) {
                lastAppliedDesktop[0] = desiredDesktop
                AnichinWebViewHelpers.configureWebViewSettings(
                    webView = webView,
                    settings = settings,
                    isDarkTheme = isDarkTheme,
                    isOnline = isOnline
                )
                webView.reload()
            }
        }
    )
}
