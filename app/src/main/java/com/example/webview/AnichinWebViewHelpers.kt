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

    private val blockedPopupKeywords = listOf(
        "popads",
        "popcash",
        "popmyads",
        "popunder",
        "propellerads",
        "adsterra",
        "highperformanceformat",
        "effectivegatecpm",
        "profitableratecpm",
        "exoclick",
        "clickadu",
        "clickadilla",
        "juicyads",
        "hilltopads",
        "monetag",
        "galaksion",
        "richads",
        "evadav",
        "pushub",
        "adcash",
        "admaven",
        "adskeeper",
        "bidgear",
        "yllix",
        "trafficjunky",
        "trafficstars",
        "plugrush",
        "bidvertiser",
        "mgid",
        "taboola",
        "outbrain",
        "revcontent",
        "doubleclick",
        "googlesyndication",
        "googleadservices",
        "realsrv",
        "magsrv",
        "pemsrv",
        "tsyndicate",
        "syndication",
        "acscdn",
        "alwingulla",
        "onmarshtompor",
        "directlink",
        "a-ads",
        "coinzilla",
        "bitmedia",
        "histats",
        "yandex.ru/ads",
        "bet365",
        "1xbet",
        "parimatch",
        "mostbet",
        "melbet",
        "sbobet",
        "slot",
        "gacor",
        "togel",
        "judol",
        "maxwin",
        "shorte.st",
        "adf.ly",
        "ouo.io",
        "shrinkme",
        "linkvertise",
        "sub2unlock",
        "bc.vc",
        "clk.sh",
        "exe.io",
        "cuty.io",
        "fc.lc",
        "safelinku"
    )

    private val trustedNavigationHosts = listOf(
        "anichin.moe",
        "challenges.cloudflare.com",
        "cloudflare.com",
        "ok.ru",
        "odnoklassniki.ru",
        "dailymotion.com",
        "youtube.com",
        "youtu.be",
        "rumble.com",
        "mega.nz",
        "drive.google.com",
        "blogger.com",
        "mediafire.com",
        "pixeldrain.com",
        "archive.org",
        "streamable.com",
        "vimeo.com"
    )

    private val securityVerificationHosts = listOf(
        "challenges.cloudflare.com",
        "cloudflare.com",
        "turnstile"
    )

    fun isTrustedNavigationUrl(url: String): Boolean {
        val lower = url.lowercase()
        val host = runCatching { Uri.parse(lower).host.orEmpty() }.getOrDefault("")
        if (host.isBlank()) return false
        return trustedNavigationHosts.any { trusted ->
            host == trusted || host.endsWith(".$trusted")
        }
    }

    private fun buildConsistentUserAgent(webView: WebView, desktopMode: Boolean): String {
        val systemUa = runCatching {
            WebSettings.getDefaultUserAgent(webView.context)
        }.getOrDefault("")
        if (systemUa.isBlank()) {
            return webView.settings.userAgentString.orEmpty()
        }
        if (desktopMode) {
            val chromeVersion = Regex("""Chrome/([0-9.]+)""")
                .find(systemUa)?.groupValues?.getOrNull(1) ?: "130.0.0.0"
            return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVersion Safari/537.36"
        }
        // Gunakan versi Chromium asli perangkat agar konsisten dengan TLS/Client Hints saat verifikasi otomatis.
        return systemUa
            .replace("; wv)", ")")
            .replace(Regex("""Version/[0-9.]+\s*"""), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }

    fun isSecurityVerificationPage(url: String?, title: String?): Boolean {
        val lowerUrl = url.orEmpty().lowercase()
        val lowerTitle = title.orEmpty().lowercase()
        return lowerUrl.contains("/cdn-cgi/challenge-platform") ||
            lowerUrl.contains("challenges.cloudflare.com") ||
            lowerUrl.contains("__cf_chl_") ||
            lowerTitle.contains("just a moment") ||
            lowerTitle.contains("performing security verification") ||
            lowerTitle.contains("attention required") ||
            lowerTitle.contains("checking your browser")
    }

    fun flushCookies() {
        runCatching { CookieManager.getInstance().flush() }
    }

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
        ws.setSupportMultipleWindows(true)
        ws.useWideViewPort = true
        ws.loadWithOverviewMode = true
        ws.builtInZoomControls = true
        ws.displayZoomControls = false
        ws.setSupportZoom(true)
        ws.allowFileAccess = false
        ws.allowContentAccess = false
        ws.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        ws.userAgentString = buildConsistentUserAgent(webView, settings.desktopModeEnabled)

        applyCacheStrategy(ws, settings.cacheStrategy, isOnline)
        applyDarkModeSupport(ws, isDarkTheme && settings.webDarkModeEnabled)

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
            flush()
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
            var styleId = 'anichin-ad-clean';
            if (!document.getElementById(styleId)) {
              var s = document.createElement('style');
              s.id = styleId;
              s.innerHTML = [
                '.kln, .blox, .bixbox.ads, .floatads, #floatads, .float-ad, .floating-ad,',
                '.sticky-ads, .sticky-ad, .overlay-ad, .popup-ad, .popunder, .ad-banner,',
                '.top-ad, .bottom-ad, .adsbox, .adblock-notice, .iklan, #overplay,',
                'ins.adsbygoogle, [id*="adsterra"], [id*="google_ads"], [id*="histats"],',
                '[class*="popunder"], [class*="floating-ad"], [class*="sticky-ad"],',
                '[class*="popup-ad"], [class*="ad-overlay"], [class*="ads-float"],',
                'iframe[src*="adsterra"], iframe[src*="popads"], iframe[src*="exoclick"],',
                'iframe[src*="propellerads"], iframe[src*="doubleclick"], iframe[src*="googlesyndication"] {',
                '  display: none !important;',
                '  visibility: hidden !important;',
                '  pointer-events: none !important;',
                '  width: 0 !important;',
                '  height: 0 !important;',
                '}'
              ].join('\n');
              (document.head || document.documentElement).appendChild(s);
            }

            if (!window.__anichinPopupShieldInstalled) {
              window.__anichinPopupShieldInstalled = true;
              var origOpen = window.open;
              window.open = function(url, target, features) {
                try {
                  if (!url) return null;
                  var u = String(url).toLowerCase();
                  if (u.indexOf('anichin.moe') !== -1 || u.indexOf('cloudflare') !== -1) {
                    return origOpen ? origOpen.call(window, url, target, features) : null;
                  }
                } catch (e) {}
                return null;
              };
            }

            var adSelectors = [
              '.kln', '.bixbox.ads', '.floatads', '#floatads', '.float-ad',
              '.floating-ad', '.sticky-ads', '.sticky-ad', '.overlay-ad',
              '.popup-ad', '.popunder', '.ad-banner', '.iklan', '#overplay',
              'ins.adsbygoogle', '[id*="adsterra"]', '[id*="google_ads"]',
              '[class*="popunder"]', '[class*="floating-ad"]', '[class*="ad-overlay"]'
            ].join(',');

            function cleanAds() {
              try {
                document.querySelectorAll(adSelectors).forEach(function(el) {
                  el.remove();
                });
                // Hapus overlay klik transparan layar penuh yang sering memicu iklan pop-up
                var vw = window.innerWidth || 0;
                var vh = window.innerHeight || 0;
                document.querySelectorAll('a, div').forEach(function(el) {
                  var st = window.getComputedStyle(el);
                  if ((st.position === 'fixed' || st.position === 'absolute') && parseInt(st.zIndex || '0', 10) >= 9999) {
                    var rect = el.getBoundingClientRect();
                    var looksFullscreen = rect.width >= vw * 0.7 && rect.height >= vh * 0.6;
                    var isTransparent = st.opacity === '0' || st.backgroundColor === 'rgba(0, 0, 0, 0)' || st.backgroundColor === 'transparent';
                    var hasNoVideo = !el.querySelector('video, iframe[src*="ok.ru"], iframe[src*="dailymotion"], iframe[src*="youtube"], iframe[src*="rumble"]');
                    if (looksFullscreen && isTransparent && hasNoVideo && el.textContent.trim().length < 20) {
                      el.remove();
                    }
                  }
                });
              } catch (e) {}
            }

            cleanAds();

            if (!window.__anichinAdObserver && document.documentElement) {
              var timer = null;
              window.__anichinAdObserver = new MutationObserver(function() {
                if (timer) return;
                timer = setTimeout(function() {
                  timer = null;
                  cleanAds();
                }, 250);
              });
              window.__anichinAdObserver.observe(document.documentElement, {
                childList: true,
                subtree: true
              });
            }
          } catch (e) {}
        })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun injectLayoutCleanup(webView: WebView) {
        val js = """
        (function() {
          try {
            var id = 'anichin-layout-clean';
            if (!document.getElementById(id)) {
              var s = document.createElement('style');
              s.id = id;
              s.innerHTML = [
                '.releases.blog,',
                '.bloglist,',
                '.bixbox:has(.releases.blog),',
                '.bixbox:has(.bloglist),',
                '#sidebar,',
                '.sidebar,',
                'aside#sidebar,',
                'aside.sidebar {',
                '  display: none !important;',
                '}',
                '.postbody {',
                '  width: 100% !important;',
                '  max-width: 100% !important;',
                '  float: none !important;',
                '  margin-right: 0 !important;',
                '}'
              ].join('\n');
              (document.head || document.documentElement).appendChild(s);
            }

            var selectors = ['.releases.blog', '.bloglist', '#sidebar', '.sidebar', 'aside#sidebar', 'aside.sidebar'];
            selectors.forEach(function(sel) {
              document.querySelectorAll(sel).forEach(function(el) {
                if (sel === '.releases.blog' || sel === '.bloglist') {
                  var box = el.closest('.bixbox');
                  if (box) {
                    box.remove();
                    return;
                  }
                }
                el.remove();
              });
            });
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
        if (lower.contains("/cdn-cgi/")) return false
        if (securityVerificationHosts.any { host.contains(it) }) return false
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
