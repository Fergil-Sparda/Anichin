package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ThemeMode
import com.example.notifications.EpisodeNotificationHelper
import com.example.ui.AnichinViewModel
import com.example.ui.components.AnichinWebViewContainer
import com.example.ui.components.BookmarksSheet
import com.example.ui.components.OfflineErrorView
import com.example.ui.components.SecurityVerificationBanner
import com.example.ui.components.SettingsSheet
import com.example.ui.components.TopNavHeader
import com.example.ui.components.UpdatesSheet
import com.example.ui.theme.AnichinTheme
import com.example.webview.AnichinWebViewHelpers
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {

    private val viewModel: AnichinViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialTargetUrl = intent
            ?.getStringExtra(EpisodeNotificationHelper.EXTRA_OPEN_URL)
            ?.takeIf { it.startsWith("http") }
            ?: AnichinWebViewHelpers.HOME_URL

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            SideEffect {
                val barStyle = if (useDarkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            AnichinTheme(darkTheme = useDarkTheme) {
                AnichinMainScreen(
                    initialUrl = initialTargetUrl,
                    isDarkTheme = useDarkTheme,
                    viewModel = viewModel,
                    onEnterFullscreen = { enterImmersiveFullscreen() },
                    onExitFullscreen = { exitImmersiveFullscreen() },
                    onKeepScreenOn = { keepOn ->
                        if (keepOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val deepLinkUrl = intent.getStringExtra(EpisodeNotificationHelper.EXTRA_OPEN_URL)
        if (!deepLinkUrl.isNullOrBlank() && deepLinkUrl.startsWith("http")) {
            viewModel.requestLoadUrl(deepLinkUrl)
        }
    }

    private fun enterImmersiveFullscreen() {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun exitImmersiveFullscreen() {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun AnichinMainScreen(
    initialUrl: String,
    isDarkTheme: Boolean,
    viewModel: AnichinViewModel,
    onEnterFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onKeepScreenOn: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val browserState by viewModel.browserState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.watchHistory.collectAsStateWithLifecycle()
    val episodeUpdates by viewModel.episodeUpdates.collectAsStateWithLifecycle()
    val unreadUpdatesCount by viewModel.unreadUpdatesCount.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isCurrentPageBookmarked.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val updateCheckState by viewModel.updateCheckState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewKey by remember { mutableStateOf(0) }
    var needsWebViewRecreate by remember { mutableStateOf(false) }

    var isSearchMode by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showUpdatesSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customVideoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    var hasNotifPermission by remember {
        mutableStateOf(EpisodeNotificationHelper.hasNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            viewModel.setNotificationsEnabled(true)
        }
    }

    // Request notification permission once gently on Android 13+ when enabled
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasNotifPermission &&
            !settings.hasAskedNotificationPermission
        ) {
            viewModel.markNotificationPermissionAsked()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Keep screen awake during fullscreen playback if enabled
    LaunchedEffect(customVideoView, settings.keepScreenOnEnabled) {
        onKeepScreenOn(customVideoView != null && settings.keepScreenOnEnabled)
    }

    // Listen for ViewModel toast messages
    LaunchedEffect(Unit) {
        viewModel.toastMessages.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Listen for explicit load URL commands (deep links, bookmarks, category taps, search)
    LaunchedEffect(Unit) {
        viewModel.pendingLoadUrl.collectLatest { url ->
            webViewRef?.loadUrl(url)
        }
    }

    // Clean up fullscreen orientation if destroyed
    DisposableEffect(Unit) {
        onDispose {
            if (customVideoView != null) {
                onExitFullscreen()
                onKeepScreenOn(false)
            }
        }
    }

    fun hideCustomVideoView() {
        customVideoCallback?.onCustomViewHidden()
        customVideoCallback = null
        customVideoView = null
        viewModel.setFullscreenVideo(false)
        onExitFullscreen()
    }

    BackHandler(
        enabled = customVideoView != null || isSearchMode || browserState.canGoBack
    ) {
        when {
            customVideoView != null -> hideCustomVideoView()
            isSearchMode -> isSearchMode = false
            webViewRef?.canGoBack() == true -> webViewRef?.goBack()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                AnimatedVisibility(
                    visible = customVideoView == null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    TopNavHeader(
                        browserState = browserState,
                        isOnline = isOnline,
                        isBookmarked = isBookmarked,
                        unreadUpdatesCount = unreadUpdatesCount,
                        isSearchMode = isSearchMode,
                        onSearchModeChange = { isSearchMode = it },
                        onSubmitSearchOrUrl = { query -> viewModel.requestLoadUrl(query) },
                        onBackClick = {
                            if (webViewRef?.canGoBack() == true) {
                                webViewRef?.goBack()
                            }
                        },
                        onForwardClick = {
                            if (webViewRef?.canGoForward() == true) {
                                webViewRef?.goForward()
                            }
                        },
                        onRefreshOrStopClick = {
                            val wv = webViewRef ?: return@TopNavHeader
                            if (browserState.isLoading) {
                                wv.stopLoading()
                                viewModel.onProgressChanged(100)
                                viewModel.onRefreshingChanged(false)
                            } else {
                                viewModel.clearError()
                                wv.reload()
                            }
                        },
                        onBookmarkToggle = { viewModel.toggleCurrentBookmark() },
                        onNotificationsClick = {
                            hasNotifPermission = EpisodeNotificationHelper.hasNotificationPermission(context)
                            showUpdatesSheet = true
                        },
                        onSettingsClick = {
                            viewModel.refreshCacheSize()
                            showSettingsSheet = true
                        },
                        onCategoryClick = { category ->
                            if (category.url != null) {
                                viewModel.requestLoadUrl(category.url)
                            } else {
                                showBookmarksSheet = true
                            }
                        }
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    androidx.compose.runtime.key(webViewKey) {
                        AnichinWebViewContainer(
                            modifier = Modifier.fillMaxSize(),
                            initialUrl = if (webViewKey == 0) initialUrl else browserState.currentUrl,
                            settings = settings,
                            isDarkTheme = isDarkTheme,
                            isOnline = isOnline,
                            isRefreshing = browserState.isRefreshing,
                            refreshIndicatorColor = colors.primary.toArgb(),
                            refreshBackgroundColor = colors.surfaceContainerHigh.toArgb(),
                            webBackgroundColor = colors.background.toArgb(),
                            onWebViewCreated = { webViewRef = it },
                            onPageStarted = { url, back, fwd ->
                                viewModel.onPageStarted(url, back, fwd)
                            },
                            onPageFinished = { url, title, back, fwd ->
                                viewModel.onPageFinished(url, title, back, fwd)
                            },
                            onProgressChanged = { viewModel.onProgressChanged(it) },
                            onTitleReceived = { viewModel.onTitleReceived(it) },
                            onPageError = { viewModel.onPageError(it) },
                            onPullToRefresh = {
                                viewModel.onRefreshingChanged(true)
                                viewModel.clearError()
                                webViewRef?.reload()
                            },
                            onPopupBlocked = { viewModel.notifyPopupBlocked() },
                            onRendererGone = {
                                webViewRef = null
                                needsWebViewRecreate = true
                            },
                            onShowCustomView = { view, callback ->
                                customVideoView = view
                                customVideoCallback = callback
                                viewModel.setFullscreenVideo(true)
                                onEnterFullscreen()
                            },
                            onHideCustomView = { hideCustomVideoView() }
                        )
                    }

                    // Friendly illustrated offline / error overlay
                    if (browserState.hasError) {
                        OfflineErrorView(
                            errorDescription = browserState.errorDescription,
                            onRetry = {
                                viewModel.clearError()
                                if (needsWebViewRecreate || webViewRef == null) {
                                    needsWebViewRecreate = false
                                    webViewKey++
                                } else {
                                    webViewRef?.settings?.cacheMode = WebSettings.LOAD_DEFAULT
                                    webViewRef?.reload()
                                }
                            },
                            onLoadFromCache = {
                                viewModel.clearError()
                                if (needsWebViewRecreate || webViewRef == null) {
                                    needsWebViewRecreate = false
                                    webViewKey++
                                } else {
                                    webViewRef?.settings?.cacheMode = WebSettings.LOAD_CACHE_ONLY
                                    webViewRef?.reload()
                                }
                            },
                            onOpenBookmarks = { showBookmarksSheet = true }
                        )
                    } else {
                        SecurityVerificationBanner(
                            visible = browserState.isVerifyingSecurity && customVideoView == null,
                            onRetry = {
                                webViewRef?.settings?.cacheMode = WebSettings.LOAD_DEFAULT
                                webViewRef?.reload()
                            },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }

            // Fullscreen HTML5 video container overlay
            customVideoView?.let { videoView ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                (videoView.parent as? ViewGroup)?.removeView(videoView)
                                addView(videoView)
                            }
                        }
                    )
                }
            }
        }
    }

    if (showBookmarksSheet) {
        BookmarksSheet(
            bookmarks = bookmarks,
            history = history,
            onOpenUrl = { url -> viewModel.requestLoadUrl(url) },
            onDeleteBookmark = { url -> viewModel.removeBookmark(url) },
            onDeleteHistoryItem = { url -> viewModel.removeHistoryItem(url) },
            onClearHistory = { viewModel.clearHistory() },
            onDismiss = { showBookmarksSheet = false }
        )
    }

    if (showUpdatesSheet) {
        UpdatesSheet(
            updates = episodeUpdates,
            unreadCount = unreadUpdatesCount,
            lastCheckedTimestamp = settings.lastCheckedTimestamp,
            checkState = updateCheckState,
            hasNotificationPermission = hasNotifPermission,
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onCheckNow = { viewModel.checkEpisodeUpdatesNow() },
            onMarkAllRead = { viewModel.markAllUpdatesRead() },
            onOpenEpisode = { episode ->
                viewModel.markEpisodeRead(episode.url)
                viewModel.requestLoadUrl(episode.url)
            },
            onDismiss = { showUpdatesSheet = false }
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            settings = settings,
            cacheSizeBytes = cacheSizeBytes,
            onThemeModeChange = { viewModel.setThemeMode(it) },
            onWebDarkModeChange = { viewModel.setWebDarkMode(it) },
            onCacheStrategyChange = { viewModel.setCacheStrategy(it) },
            onClearCache = { viewModel.clearCache(webViewRef) },
            onNotificationsEnabledChange = { viewModel.setNotificationsEnabled(it) },
            onCheckIntervalChange = { viewModel.setCheckIntervalMinutes(it) },
            onAdShieldChange = { viewModel.setAdShieldEnabled(it) },
            onDesktopModeChange = { viewModel.setDesktopModeEnabled(it) },
            onKeepScreenOnChange = { viewModel.setKeepScreenOnEnabled(it) },
            onShareCurrentPage = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, browserState.pageTitle)
                    putExtra(Intent.EXTRA_TEXT, "${browserState.pageTitle}\n${browserState.currentUrl}")
                }
                context.startActivity(Intent.createChooser(shareIntent, "Bagikan tautan"))
            },
            onOpenInExternalBrowser = {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(browserState.currentUrl))
                    context.startActivity(intent)
                }
            },
            onDismiss = { showSettingsSheet = false }
        )
    }
}
