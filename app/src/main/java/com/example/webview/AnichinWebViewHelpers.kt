package com.example.webview

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.example.data.CacheStrategy
import com.example.data.UserSettings
import java.net.URLEncoder

object AnichinWebViewHelpers {

    const val HOME_URL = "https://anichin.moe/"

    data class QuickCategory(
        val id: String,
        val label: String,
        val url: String? // null opens local bookmarks sheet
    )

    val quickCategories = listOf(
        QuickCategory("home", "Beranda", "https://anichin.moe/"),
        QuickCategory("latest", "Terbaru", "https://anichin.moe/anime/?status=&type=&order=update"),
        QuickCategory("donghua", "Donghua", "https://anichin.moe/anime/?type=Donghua&order=popular"),
        QuickCategory("series", "Daftar", "https://anichin.moe/anime/"),
        QuickCategory("schedule", "Jadwal", "https://anichin.moe/schedule/"),
        QuickCategory("bookmarks", "Bookmark", null)
    )

    private val defaultMobileUserAgent =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val desktopUserAgent =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private val blockedPopupKeywords = listOf(
        "popads",
        "popcash",
        "propellerads",
        "adsterra",
        "highperformanceformat",
        "exoclick",
        "clickadu",
        "juicyads",
        "bet365",
        "1xbet",
        "slot",
        "gacor",
        "togel",
        "shorte.st",
        "adf.ly",
        "ouo.io",
        "effectivegatecpm",
        "profitableratecpm",
        "realsrv",
        "syndication.realsrv",
        "directlink"
    )

    @SuppressLint("SetJavaScriptEnabled")
    fun configureWebViewSettings(
        webView: WebView,
        settings: UserSettings,
        isDarkTheme: Boolean,
        isOnline: Boolean
    ) {
        val ws = webView.settings
        ws.javaScriptEnabled = true
        ws.domStorageEnabled = true
        ws.loadsImagesAutomatically = true
        ws.mediaPlaybackRequiresUserGesture = false
        ws.javaScriptCanOpenWindowsAutomatically = false
        ws.setSupportMultipleWindows(false)
        ws.useWideViewPort = true
        ws.loadWithOverviewMode = true
        ws.builtInZoomControls = true
        ws.displayZoomControls = false
        ws.setSupportZoom(true)
        ws.allowFileAccess = false
        ws.allowContentAccess = false
        ws.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        ws.userAgentString = if (settings.desktopModeEnabled) desktopUserAgent else defaultMobileUserAgent

        applyCacheStrategy(ws, settings.cacheStrategy, isOnline)
        applyDarkModeSupport(ws, isDarkTheme && settings.webDarkModeEnabled)

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
    }

    fun applyCacheStrategy(
        ws: WebSettings,
        strategy: CacheStrategy,
        isOnline: Boolean
    ) {
        ws.cacheMode = when {
            !isOnline -> WebSettings.LOAD_CACHE_ELSE_NETWORK
            strategy == CacheStrategy.OPTIMAL -> WebSettings.LOAD_DEFAULT
            strategy == CacheStrategy.DATA_SAVER -> WebSettings.LOAD_CACHE_ELSE_NETWORK
            strategy == CacheStrategy.ALWAYS_FRESH -> WebSettings.LOAD_NO_CACHE
            else -> WebSettings.LOAD_DEFAULT
        }
    }

    @Suppress("DEPRECATION")
    fun applyDarkModeSupport(ws: WebSettings, enableDark: Boolean) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(ws, enableDark)
        } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK) &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        ) {
            val mode = if (enableDark) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF
            WebSettingsCompat.setForceDark(ws, mode)
        }
    }

    fun injectDarkModePolish(webView: WebView, enableDark: Boolean) {
        val js = if (enableDark) {
            """
            (function() {
              try {
                var id = 'anichin-app-dark-style';
                var existing = document.getElementById(id);
                if (!existing) {
                  var style = document.createElement('style');
                  style.id = id;
                  style.innerHTML = ':root { color-scheme: dark !important; } html, body { background-color: #0E0F14 !important; } ::-webkit-scrollbar { display: none; }';
                  (document.head || document.documentElement).appendChild(style);
                }
                document.documentElement.style.colorScheme = 'dark';
              } catch (e) {}
            })();
            """.trimIndent()
        } else {
            """
            (function() {
              try {
                var existing = document.getElementById('anichin-app-dark-style');
                if (existing) existing.remove();
                document.documentElement.style.colorScheme = 'light';
              } catch (e) {}
            })();
            """.trimIndent()
        }
        webView.evaluateJavascript(js, null)
    }

    fun injectAdCleanup(webView: WebView, adShieldEnabled: Boolean) {
        if (!adShieldEnabled) return
        val js = """
        (function() {
          try {
            var id = 'anichin-ad-clean';
            if (!document.getElementById(id)) {
              var s = document.createElement('style');
              s.id = id;
              s.innerHTML = '.kln, .bixbox.ads, [id*="adsterra"], [class*="popunder"], .floating-ad, .sticky-ads { display: none !important; }';
              (document.head || document.documentElement).appendChild(s);
            }
          } catch (e) {}
        })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun isBlockedPopupUrl(url: String, adShieldEnabled: Boolean): Boolean {
        if (!adShieldEnabled) return false
        val lower = url.lowercase()
        val host = runCatching { Uri.parse(lower).host.orEmpty() }.getOrDefault("")
        if (host.endsWith("anichin.moe")) return false
        return blockedPopupKeywords.any { lower.contains(it) }
    }

    fun isAllowedWebScheme(url: String): Boolean {
        val scheme = runCatching { Uri.parse(url).scheme?.lowercase().orEmpty() }.getOrDefault("")
        return scheme == "https" || scheme == "http" || scheme == "about" || scheme == "blob"
    }

    fun resolveSearchOrUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return HOME_URL
        if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            return trimmed
        }
        if (trimmed.contains('.') && !trimmed.contains(' ')) {
            return "https://$trimmed"
        }
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        return "https://anichin.moe/?s=$encoded"
    }

    fun displayHostLabel(url: String): String {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return "anichin.moe"
        val host = uri.host?.removePrefix("www.") ?: "anichin.moe"
        val query = uri.getQueryParameter("s")
        return if (!query.isNullOrBlank()) {
            "Cari: $query"
        } else {
            host
        }
    }
}
