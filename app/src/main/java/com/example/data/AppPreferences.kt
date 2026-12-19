package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "anichin_settings")

enum class ThemeMode(val label: String) {
    SYSTEM("Otomatis"),
    DARK("Gelap"),
    LIGHT("Terang")
}

enum class CacheStrategy(val label: String, val subtitle: String) {
    OPTIMAL("Optimal", "Cepat online & fallback cache saat offline"),
    DATA_SAVER("Hemat Data", "Prioritaskan cache lokal untuk menghemat kuota"),
    ALWAYS_FRESH("Selalu Segar", "Selalu muat halaman terbaru dari server")
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val webDarkModeEnabled: Boolean = true,
    val cacheStrategy: CacheStrategy = CacheStrategy.OPTIMAL,
    val notificationsEnabled: Boolean = true,
    val checkIntervalMinutes: Long = 60L,
    val adShieldEnabled: Boolean = true,
    val desktopModeEnabled: Boolean = false,
    val keepScreenOnEnabled: Boolean = true,
    val hasAskedNotificationPermission: Boolean = false,
    val lastCheckedTimestamp: Long = 0L
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WEB_DARK_MODE = booleanPreferencesKey("web_dark_mode")
        val CACHE_STRATEGY = stringPreferencesKey("cache_strategy")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val CHECK_INTERVAL_MINUTES = longPreferencesKey("check_interval_minutes")
        val AD_SHIELD_ENABLED = booleanPreferencesKey("ad_shield_enabled")
        val DESKTOP_MODE_ENABLED = booleanPreferencesKey("desktop_mode_enabled")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val ASKED_NOTIF_PERMISSION = booleanPreferencesKey("asked_notif_permission")
        val LAST_CHECKED_TIMESTAMP = longPreferencesKey("last_checked_timestamp")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            webDarkModeEnabled = prefs[Keys.WEB_DARK_MODE] ?: true,
            cacheStrategy = runCatching {
                CacheStrategy.valueOf(prefs[Keys.CACHE_STRATEGY] ?: CacheStrategy.OPTIMAL.name)
            }.getOrDefault(CacheStrategy.OPTIMAL),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            checkIntervalMinutes = prefs[Keys.CHECK_INTERVAL_MINUTES] ?: 60L,
            adShieldEnabled = prefs[Keys.AD_SHIELD_ENABLED] ?: true,
            desktopModeEnabled = prefs[Keys.DESKTOP_MODE_ENABLED] ?: false,
            keepScreenOnEnabled = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            hasAskedNotificationPermission = prefs[Keys.ASKED_NOTIF_PERMISSION] ?: false,
            lastCheckedTimestamp = prefs[Keys.LAST_CHECKED_TIMESTAMP] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setWebDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WEB_DARK_MODE] = enabled }
    }

    suspend fun setCacheStrategy(strategy: CacheStrategy) {
        context.dataStore.edit { it[Keys.CACHE_STRATEGY] = strategy.name }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setCheckIntervalMinutes(minutes: Long) {
        context.dataStore.edit { it[Keys.CHECK_INTERVAL_MINUTES] = minutes }
    }

    suspend fun setAdShieldEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AD_SHIELD_ENABLED] = enabled }
    }

    suspend fun setDesktopModeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DESKTOP_MODE_ENABLED] = enabled }
    }

    suspend fun setKeepScreenOnEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setAskedNotificationPermission() {
        context.dataStore.edit { it[Keys.ASKED_NOTIF_PERMISSION] = true }
    }

    suspend fun setLastCheckedTimestamp(timestamp: Long) {
        context.dataStore.edit { it[Keys.LAST_CHECKED_TIMESTAMP] = timestamp }
    }
}
