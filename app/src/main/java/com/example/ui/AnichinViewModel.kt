package com.example.ui

import android.app.Application
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferences
import com.example.data.CacheStrategy
import com.example.data.CacheUtils
import com.example.data.ThemeMode
import com.example.data.UserSettings
import com.example.data.local.AppDatabase
import com.example.data.local.BookmarkEntity
import com.example.data.local.EpisodeUpdateEntity
import com.example.data.local.WatchHistoryEntity
import com.example.network.NetworkMonitor
import com.example.notifications.EpisodeFeedFetcher
import com.example.notifications.EpisodeNotificationHelper
import com.example.notifications.NotificationScheduler
import com.example.webview.AnichinWebViewHelpers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed class UpdateCheckState {
    data object Idle : UpdateCheckState()
    data object Checking : UpdateCheckState()
    data class Success(val message: String) : UpdateCheckState()
    data class Error(val message: String) : UpdateCheckState()
}

data class BrowserUiState(
    val currentUrl: String = AnichinWebViewHelpers.HOME_URL,
    val pageTitle: String = "Anichin",
    val progress: Int = 0,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isVerifyingSecurity: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = true,
    val hasError: Boolean = false,
    val errorDescription: String = "",
    val isFullscreenVideo: Boolean = false,
    val activeCategoryId: String = "home"
)

class AnichinViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val preferences = AppPreferences(context)
    private val database = AppDatabase.getInstance(context)
    private val bookmarkDao = database.bookmarkDao()
    private val historyDao = database.watchHistoryDao()
    private val episodeDao = database.episodeUpdateDao()

    val settings: StateFlow<UserSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val isOnline: StateFlow<Boolean> = NetworkMonitor.observeOnline(context)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            NetworkMonitor.isCurrentlyOnline(context)
        )

    val bookmarks: StateFlow<List<BookmarkEntity>> = bookmarkDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchHistory: StateFlow<List<WatchHistoryEntity>> = historyDao.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val episodeUpdates: StateFlow<List<EpisodeUpdateEntity>> = episodeDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadUpdatesCount: StateFlow<Int> = episodeDao.observeUnreadCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _browserState = MutableStateFlow(BrowserUiState())
    val browserState: StateFlow<BrowserUiState> = _browserState.asStateFlow()

    val isCurrentPageBookmarked: StateFlow<Boolean> = combine(
        _browserState,
        bookmarks
    ) { state, saved ->
        saved.any { it.url == state.currentUrl }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _updateCheckState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateCheckState: StateFlow<UpdateCheckState> = _updateCheckState.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private val _pendingLoadUrl = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val pendingLoadUrl: SharedFlow<String> = _pendingLoadUrl.asSharedFlow()

    init {
        viewModelScope.launch {
            val initial = preferences.settingsFlow.first()
            NotificationScheduler.schedule(
                context = context,
                intervalMinutes = initial.checkIntervalMinutes,
                enabled = initial.notificationsEnabled
            )
            refreshCacheSize()
        }
    }

    fun requestLoadUrl(url: String) {
        val resolved = AnichinWebViewHelpers.resolveSearchOrUrl(url)
        val matchedCat = AnichinWebViewHelpers.quickCategories.firstOrNull { it.url == resolved }?.id
        _browserState.update {
            it.copy(
                hasError = false,
                errorDescription = "",
                isVerifyingSecurity = false,
                activeCategoryId = matchedCat ?: it.activeCategoryId
            )
        }
        _pendingLoadUrl.tryEmit(resolved)
    }

    fun onPageStarted(url: String, canGoBack: Boolean, canGoForward: Boolean) {
        val matchedCat = AnichinWebViewHelpers.quickCategories
            .firstOrNull { it.url != null && url.equals(it.url, ignoreCase = true) }?.id
        val verifying = AnichinWebViewHelpers.isSecurityVerificationPage(url, null)
        _browserState.update {
            it.copy(
                currentUrl = url,
                isLoading = true,
                hasError = false,
                errorDescription = "",
                isVerifyingSecurity = verifying,
                isSecure = url.startsWith("https://", ignoreCase = true),
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                activeCategoryId = matchedCat ?: it.activeCategoryId
            )
        }
    }

    fun onPageFinished(url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) {
        val cleanTitle = title.ifBlank { "Anichin" }
        val verifying = AnichinWebViewHelpers.isSecurityVerificationPage(url, cleanTitle)
        _browserState.update {
            it.copy(
                currentUrl = url,
                pageTitle = cleanTitle,
                isLoading = false,
                isRefreshing = false,
                isVerifyingSecurity = verifying,
                progress = 100,
                isSecure = url.startsWith("https://", ignoreCase = true),
                canGoBack = canGoBack,
                canGoForward = canGoForward
            )
        }
        if (!verifying && (url.startsWith("https://") || url.startsWith("http://"))) {
            viewModelScope.launch {
                historyDao.upsert(
                    WatchHistoryEntity(
                        url = url,
                        title = cleanTitle,
                        visitedAt = System.currentTimeMillis()
                    )
                )
            }
        }
        refreshCacheSize()
    }

    fun onProgressChanged(progress: Int) {
        _browserState.update {
            it.copy(
                progress = progress.coerceIn(0, 100),
                isLoading = progress in 1..99
            )
        }
    }

    fun onTitleReceived(title: String) {
        if (title.isNotBlank()) {
            _browserState.update { state ->
                val verifying = AnichinWebViewHelpers.isSecurityVerificationPage(state.currentUrl, title)
                state.copy(
                    pageTitle = title,
                    isVerifyingSecurity = verifying
                )
            }
        }
    }

    fun onRefreshingChanged(refreshing: Boolean) {
        _browserState.update { it.copy(isRefreshing = refreshing) }
    }

    fun onPageError(description: String) {
        _browserState.update {
            it.copy(
                isLoading = false,
                isRefreshing = false,
                hasError = true,
                errorDescription = description
            )
        }
    }

    fun clearError() {
        _browserState.update { it.copy(hasError = false, errorDescription = "") }
    }

    fun setFullscreenVideo(fullscreen: Boolean) {
        _browserState.update { it.copy(isFullscreenVideo = fullscreen) }
    }

    fun toggleCurrentBookmark() {
        val state = _browserState.value
        val url = state.currentUrl
        val title = state.pageTitle.ifBlank { AnichinWebViewHelpers.displayHostLabel(url) }
        viewModelScope.launch {
            if (isCurrentPageBookmarked.value) {
                bookmarkDao.deleteByUrl(url)
                _toastMessages.emit("Dihapus dari Bookmark")
            } else {
                bookmarkDao.insert(BookmarkEntity(url = url, title = title))
                _toastMessages.emit("Ditambahkan ke Bookmark")
            }
        }
    }

    fun removeBookmark(url: String) {
        viewModelScope.launch {
            bookmarkDao.deleteByUrl(url)
            _toastMessages.emit("Dihapus dari Bookmark")
        }
    }

    fun removeHistoryItem(url: String) {
        viewModelScope.launch {
            historyDao.deleteByUrl(url)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyDao.clearAll()
            _toastMessages.emit("Riwayat tontonan berhasil dihapus")
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSizeBytes.value = CacheUtils.getCacheSizeBytes(context)
        }
    }

    fun clearCache(webView: WebView?) {
        viewModelScope.launch {
            CacheUtils.clearLocalCache(context, webView)
            _cacheSizeBytes.value = CacheUtils.getCacheSizeBytes(context)
            _toastMessages.emit("Cache lokal berhasil dibersihkan")
        }
    }

    fun checkEpisodeUpdatesNow() {
        if (_updateCheckState.value is UpdateCheckState.Checking) return
        _updateCheckState.value = UpdateCheckState.Checking
        viewModelScope.launch {
            val existingUrls = episodeDao.getAllUrls().toSet()
            val result = EpisodeFeedFetcher.fetchLatestEpisodes()
            result.fold(
                onSuccess = { episodes ->
                    val newItems = episodes.filter { it.url !in existingUrls }
                    if (newItems.isNotEmpty()) {
                        episodeDao.insertAllIgnore(newItems)
                        if (existingUrls.isNotEmpty() && settings.value.notificationsEnabled) {
                            EpisodeNotificationHelper.showNewEpisodeNotification(
                                context = context,
                                episode = newItems.first(),
                                newCount = newItems.size
                            )
                        }
                        _updateCheckState.value = UpdateCheckState.Success(
                            "${newItems.size} episode baru ditemukan"
                        )
                    } else {
                        _updateCheckState.value = UpdateCheckState.Success(
                            "Semua daftar episode sudah terbaru"
                        )
                    }
                    preferences.setLastCheckedTimestamp(System.currentTimeMillis())
                },
                onFailure = { error ->
                    _updateCheckState.value = UpdateCheckState.Error(
                        error.message ?: "Gagal memeriksa anichin.moe"
                    )
                }
            )
        }
    }

    fun markEpisodeRead(url: String) {
        viewModelScope.launch { episodeDao.markRead(url) }
    }

    fun markAllUpdatesRead() {
        viewModelScope.launch { episodeDao.markAllRead() }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setWebDarkMode(enabled: Boolean) {
        viewModelScope.launch { preferences.setWebDarkMode(enabled) }
    }

    fun setCacheStrategy(strategy: CacheStrategy) {
        viewModelScope.launch { preferences.setCacheStrategy(strategy) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setNotificationsEnabled(enabled)
            NotificationScheduler.schedule(
                context = context,
                intervalMinutes = settings.value.checkIntervalMinutes,
                enabled = enabled
            )
        }
    }

    fun setCheckIntervalMinutes(minutes: Long) {
        viewModelScope.launch {
            preferences.setCheckIntervalMinutes(minutes)
            NotificationScheduler.schedule(
                context = context,
                intervalMinutes = minutes,
                enabled = settings.value.notificationsEnabled
            )
        }
    }

    fun setAdShieldEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAdShieldEnabled(enabled) }
    }

    fun setDesktopModeEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setDesktopModeEnabled(enabled) }
    }

    fun setKeepScreenOnEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setKeepScreenOnEnabled(enabled) }
    }

    fun markNotificationPermissionAsked() {
        viewModelScope.launch { preferences.setAskedNotificationPermission() }
    }

    fun notifyPopupBlocked() {
        _toastMessages.tryEmit("Pop-up mencurigakan diblokir")
    }
}
