package com.example.webview

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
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
        "pagead2",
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
        "adnxs",
        "criteo",
        "pubmatic",
        "rubiconproject",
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

    private val blockedVideoAdKeywords = listOf(
        "imasdk.googleapis.com",
        "ima3.js",
        "pubads.g.doubleclick",
        "amazon-adsystem",
        "smartadserver",
        "adform.net",
        "openx.net",
        "casalemedia",
        "spotxchange",
        "spotx.tv",
        "springserve",
        "connatix",
        "teads.tv",
        "adsrvr.org",
        "serving-sys",
        "moatads",
        "innovid.com",
        "fwmrm.net",
        "adap.tv",
        "brightroll",
        "tremorhub",
        "unruly",
        "vidazoo",
        "aniview",
        "jwpltx.com",
        "videojs-ima",
        "/gpt.js",
        "/vast",
        "/vmap",
        "vast.xml",
        "vmap.xml",
        "adtag=",
        "ad_tag=",
        "preroll",
        "midroll",
        "ad-delivery",
        "adunit",
        "dm-event.net"
    )

    private val videoStreamExtensions = listOf(".m3u8", ".mpd", ".ts", ".mp4", ".webm", ".mkv", ".vtt", ".srt")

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

    private fun buildEarlyCleanupScript(enableAdShield: Boolean): String {
        return """
        (function() {
          try {
            if (location.pathname && location.pathname.indexOf('/cdn-cgi/') === 0) return;
            var host = (location.hostname || '').toLowerCase();
            if (host.indexOf('cloudflare') !== -1) return;

            var adEnabled = $enableAdShield;
            window.__anichinAdShieldEnabled = adEnabled;

            function ensureStyles() {
              var root = document.head || document.documentElement;
              if (!root) return false;

              if (!document.getElementById('anichin-layout-clean')) {
                var layoutStyle = document.createElement('style');
                layoutStyle.id = 'anichin-layout-clean';
                layoutStyle.textContent =
                  '.releases.blog,.bloglist,.bixbox:has(.releases.blog),.bixbox:has(.bloglist),' +
                  '#sidebar,.sidebar,aside#sidebar,aside.sidebar{display:none!important;}' +
                  '.postbody{width:100%!important;max-width:100%!important;float:none!important;margin-right:0!important;}';
                root.appendChild(layoutStyle);
              }

              if (adEnabled && !document.getElementById('anichin-ad-clean')) {
                var adStyle = document.createElement('style');
                adStyle.id = 'anichin-ad-clean';
                adStyle.textContent =
                  '.kln,.blox,.bixbox.ads,.floatads,#floatads,.float-ad,.floating-ad,' +
                  '.sticky-ads,.sticky-ad,.overlay-ad,.popup-ad,.popunder,.ad-banner,' +
                  '.top-ad,.bottom-ad,.adsbox,.adblock-notice,.iklan,#overplay,' +
                  'ins.adsbygoogle,[id*="adsterra"],[id*="google_ads"],[id*="histats"],' +
                  '[class*="popunder"],[class*="floating-ad"],[class*="sticky-ad"],' +
                  '[class*="popup-ad"],[class*="ad-overlay"],[class*="ads-float"],' +
                  '[class*="kln"],[id*="kln"],iframe[src*="adsterra"],iframe[src*="popads"],' +
                  'iframe[src*="exoclick"],iframe[src*="propellerads"],iframe[src*="doubleclick"],' +
                  'iframe[src*="googlesyndication"],iframe[src*="adnxs"],iframe[src*="mgid"]' +
                  '{display:none!important;visibility:hidden!important;pointer-events:none!important;width:0!important;height:0!important;}';
                root.appendChild(adStyle);
              }
              return true;
            }

            // Pasang blokir window.open sebelum skrip halaman sempat berjalan
            if (adEnabled && !window.__anichinPopupShieldInstalled) {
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

            var layoutSelectors = '.releases.blog,.bloglist,#sidebar,.sidebar,aside#sidebar,aside.sidebar';
            var adSelectors =
              '.kln,.blox,.bixbox.ads,.floatads,#floatads,.float-ad,.floating-ad,' +
              '.sticky-ads,.sticky-ad,.overlay-ad,.popup-ad,.popunder,.ad-banner,' +
              '.top-ad,.bottom-ad,.iklan,#overplay,ins.adsbygoogle,' +
              '[id*="adsterra"],[id*="google_ads"],[id*="histats"],' +
              '[class*="popunder"],[class*="floating-ad"],[class*="ad-overlay"],[class*="ads-float"]';

            function purgeNodes() {
              try {
                if ((document.title || '').toLowerCase().indexOf('just a moment') !== -1) return;
                ensureStyles();

                document.querySelectorAll(layoutSelectors).forEach(function(el) {
                  if (el.matches('.releases.blog,.bloglist')) {
                    var box = el.closest('.bixbox');
                    if (box) { box.remove(); return; }
                  }
                  el.remove();
                });

                if (!window.__anichinAdShieldEnabled) return;

                document.querySelectorAll(adSelectors).forEach(function(el) {
                  el.remove();
                });

                // Hapus overlay klik transparan layar penuh yang memicu pop-up saat mengetuk layar
                var vw = window.innerWidth || 0;
                var vh = window.innerHeight || 0;
                if (vw > 0 && vh > 0) {
                  document.querySelectorAll('a, div').forEach(function(el) {
                    var st = window.getComputedStyle(el);
                    if ((st.position === 'fixed' || st.position === 'absolute') &&
                        parseInt(st.zIndex || '0', 10) >= 9000) {
                      var rect = el.getBoundingClientRect();
                      var isFull = rect.width >= vw * 0.65 && rect.height >= vh * 0.55;
                      var isClear = st.opacity === '0' ||
                        st.backgroundColor === 'rgba(0, 0, 0, 0)' ||
                        st.backgroundColor === 'transparent';
                      var hasPlayer = !!el.querySelector(
                        'video, iframe[src*="ok.ru"], iframe[src*="dailymotion"], iframe[src*="youtube"], iframe[src*="rumble"]'
                      );
                      if (isFull && isClear && !hasPlayer && (el.textContent || '').trim().length < 24) {
                        el.remove();
                      }
                    }
                  });
                }
              } catch (e) {}
            }

            ensureStyles();
            purgeNodes();

            if (!window.__anichinEarlyObserver) {
              var timer = null;
              var attach = function() {
                if (window.__anichinEarlyObserver || !document.documentElement) return;
                window.__anichinEarlyObserver = new MutationObserver(function() {
                  if (timer) return;
                  timer = setTimeout(function() {
                    timer = null;
                    purgeNodes();
                  }, 80);
                });
                window.__anichinEarlyObserver.observe(document.documentElement, {
                  childList: true,
                  subtree: true
                });
                purgeNodes();
              };
              if (document.documentElement) {
                attach();
              } else {
                document.addEventListener('DOMContentLoaded', attach, { once: true });
              }
              document.addEventListener('DOMContentLoaded', purgeNodes, { once: true });
            }
          } catch (e) {}
        })();
        """.trimIndent()
    }

    private fun buildVideoPlayerShieldScript(enableAdShield: Boolean): String {
        return """
        (function() {
          try {
            if (!($enableAdShield)) return;
            var host = (location.hostname || '').toLowerCase();
            if (!host || host.indexOf('anichin.moe') !== -1) return;
            if (host.indexOf('cloudflare') !== -1 || host.indexOf('turnstile') !== -1) return;
            if (location.pathname && location.pathname.indexOf('/cdn-cgi/') === 0) return;

            var isEmbedded = false;
            try { isEmbedded = (window.self !== window.top); } catch (e) { isEmbedded = true; }
            if (!isEmbedded) return;

            // Blokir pop-up window.open dari dalam iframe pemutar video
            if (!window.__anichinPlayerPopupBlocked) {
              window.__anichinPlayerPopupBlocked = true;
              window.open = function() { return null; };
            }

            var styleId = 'anichin-player-ad-clean';
            function ensurePlayerStyles() {
              var root = document.head || document.documentElement;
              if (!root || document.getElementById(styleId)) return;
              var st = document.createElement('style');
              st.id = styleId;
              st.textContent =
                '.video-ads,.ytp-ad-module,.ytp-ad-overlay-container,.ytp-ad-player-overlay,' +
                '.vjs-ad-overlay,.jw-plugin-googima,.jw-ad,.ima-ad-container,.ad-overlay,' +
                '.pause-ad,.player-ad,.preroll,.midroll,[class*="preroll"],[class*="midroll"],' +
                '[class*="vast-"],[class*="ad-overlay"],[class*="pause-ad"],[class*="popunder"],' +
                '[id*="ima_"],[id*="floatads"],.floatads,.floating-ad,.sticky-ad' +
                '{display:none!important;visibility:hidden!important;pointer-events:none!important;width:0!important;height:0!important;}';
              root.appendChild(st);
            }

            var skipSelectors =
              '.ytp-ad-skip-button,.ytp-skip-ad-button,.videoAdUiSkipButton,' +
              '.jw-skip,.skip-ad,.skip-button,[class*="skip-ad"],[class*="skipad"]';

            var overlaySelectors =
              '.video-ads,.ytp-ad-overlay-container,.ima-ad-container,.ad-overlay,' +
              '.pause-ad,.player-ad,.preroll,.midroll,[class*="ad-overlay"],' +
              '[class*="pause-ad"],[class*="popunder"],#floatads,.floatads';

            function cleanPlayer() {
              try {
                if ((document.title || '').toLowerCase().indexOf('just a moment') !== -1) return;
                ensurePlayerStyles();

                // Klik tombol skip iklan jika muncul
                document.querySelectorAll(skipSelectors).forEach(function(btn) {
                  if (btn.offsetParent !== null) {
                    btn.click();
                  }
                });

                // Hapus overlay iklan di atas pemutar video
                document.querySelectorAll(overlaySelectors).forEach(function(el) {
                  el.remove();
                });

                // Lewati cepat video iklan hanya jika container secara eksplisit menandai mode iklan
                var adPlaying = document.querySelector(
                  '.ad-showing,.vjs-ad-playing,.jw-flag-ads,[data-is-ad="true"]'
                );
                if (adPlaying) {
                  adPlaying.querySelectorAll('video').forEach(function(v) {
                    v.muted = true;
                    if (isFinite(v.duration) && v.duration > 0 && v.currentTime < v.duration - 0.1) {
                      v.currentTime = v.duration;
                    }
                  });
                }

                // Hapus overlay klik transparan layar penuh yang membajak ketukan tombol Play
                var vw = window.innerWidth || 0;
                var vh = window.innerHeight || 0;
                if (vw > 0 && vh > 0) {
                  document.querySelectorAll('a, div').forEach(function(el) {
                    if (el.tagName === 'DIV' && el.querySelector('video, button, iframe, [role="button"], .vjs-play-control, .jw-icon-playback')) {
                      return;
                    }
                    var st = window.getComputedStyle(el);
                    if ((st.position === 'fixed' || st.position === 'absolute') &&
                        parseInt(st.zIndex || '0', 10) >= 90) {
                      var rect = el.getBoundingClientRect();
                      var isFull = rect.width >= vw * 0.6 && rect.height >= vh * 0.55;
                      var isClear = st.opacity === '0' ||
                        st.backgroundColor === 'rgba(0, 0, 0, 0)' ||
                        st.backgroundColor === 'transparent';
                      if (isFull && isClear && (el.textContent || '').trim().length < 16) {
                        el.remove();
                      }
                    }
                  });
                }
              } catch (e) {}
            }

            ensurePlayerStyles();
            cleanPlayer();

            if (!window.__anichinPlayerObserver) {
              var timer = null;
              var attach = function() {
                if (window.__anichinPlayerObserver || !document.documentElement) return;
                window.__anichinPlayerObserver = new MutationObserver(function() {
                  if (timer) return;
                  timer = setTimeout(function() {
                    timer = null;
                    cleanPlayer();
                  }, 150);
                });
                window.__anichinPlayerObserver.observe(document.documentElement, {
                  childList: true,
                  subtree: true,
                  attributes: true,
                  attributeFilter: ['class', 'style']
                });
              };
              if (document.documentElement) {
                attach();
              } else {
                document.addEventListener('DOMContentLoaded', attach, { once: true });
              }
              document.addEventListener('DOMContentLoaded', cleanPlayer, { once: true });
            }
          } catch (e) {}
        })();
        """.trimIndent()
    }

    fun installDocumentStartShield(webView: WebView, adShieldEnabled: Boolean) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val siteScript = buildEarlyCleanupScript(adShieldEnabled)
        val rules = setOf("https://anichin.moe", "https://*.anichin.moe")
        runCatching {
            WebViewCompat.addDocumentStartJavaScript(webView, siteScript, rules)
        }.onFailure {
            runCatching {
                WebViewCompat.addDocumentStartJavaScript(webView, siteScript, setOf("https://anichin.moe"))
            }
        }

        // Pasang perisai iklan ringan juga ke dalam iframe pemutar video lintas-domain
        if (adShieldEnabled) {
            val playerScript = buildVideoPlayerShieldScript(true)
            runCatching {
                WebViewCompat.addDocumentStartJavaScript(webView, playerScript, setOf("https://*"))
            }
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
        webView.evaluateJavascript(buildEarlyCleanupScript(true), null)
    }

    fun injectLayoutCleanup(webView: WebView) {
        webView.evaluateJavascript(buildEarlyCleanupScript(false), null)
    }

    fun setLiveAdShieldState(webView: WebView, adShieldEnabled: Boolean) {
        val js = """
        (function() {
          try {
            window.__anichinAdShieldEnabled = $adShieldEnabled;
            if (!$adShieldEnabled) {
              var s = document.getElementById('anichin-ad-clean');
              if (s) s.remove();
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
        val path = runCatching { Uri.parse(lower).path.orEmpty() }.getOrDefault("")
        if (lower.contains("/cdn-cgi/")) return false
        if (securityVerificationHosts.any { host.contains(it) }) return false
        // Jangan pernah memblokir file streaming video atau subtitle asli
        if (videoStreamExtensions.any { path.endsWith(it) }) return false
        if (host.endsWith("anichin.moe")) {
            return path.contains("/ads/") || path.contains("popunder")
        }
        return blockedPopupKeywords.any { lower.contains(it) } ||
            blockedVideoAdKeywords.any { lower.contains(it) }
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
