package com.smbbrowser.app.data.storage

import android.content.Context
import android.net.Uri
import com.smbbrowser.app.data.model.BrowserViewMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    AUTO_FLOW("昼夜流转"),
    LIGHT("浅色"),
    DARK("深色"),
}

enum class MiniPlayerSide(val label: String) {
    LEFT("靠左"),
    RIGHT("靠右"),
}

data class AppSettings(
    val customDownloadTreeUri: String? = null,
    val customDownloadLabel: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val autoDayStartMinute: Int = AppSettingsRepository.DEFAULT_AUTO_DAY_START_MINUTE,
    val autoNightStartMinute: Int = AppSettingsRepository.DEFAULT_AUTO_NIGHT_START_MINUTE,
    val dynamicColor: Boolean = false,
    val reduceMotion: Boolean = false,
    val plumSnowBackdrop: Boolean = true,
    val hasCompletedOnboarding: Boolean = false,
    val hasSeenHomeFabHint: Boolean = false,
    val backgroundKeepAlive: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val defaultViewMode: BrowserViewMode = BrowserViewMode.LIST,
    val enableThumbnails: Boolean = true,
    val homeSearchExpandedByDefault: Boolean = true,
    val miniPlayerDefaultSide: MiniPlayerSide = MiniPlayerSide.LEFT,
    val favoriteBackToHome: Boolean = true,
    val autoCheckUpdate: Boolean = true,
    val ignoredUpdateVersion: String = "",
    val lastUpdateCheckMillis: Long = 0L,
) {
    val effectiveDownloadLabel: String
        get() = customDownloadLabel?.takeIf { it.isNotBlank() } ?: "Download / Qingzhou（默认）"
}

class AppSettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings {
        val modeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        val themeMode = ThemeMode.entries.firstOrNull { it.name == modeName } ?: ThemeMode.SYSTEM
        val viewModeName = prefs.getString(KEY_DEFAULT_VIEW_MODE, BrowserViewMode.LIST.name)
        val defaultViewMode = BrowserViewMode.entries.firstOrNull { it.name == viewModeName } ?: BrowserViewMode.LIST
        val sideName = prefs.getString(KEY_MINI_PLAYER_SIDE, MiniPlayerSide.LEFT.name)
        val miniPlayerSide = MiniPlayerSide.entries.firstOrNull { it.name == sideName } ?: MiniPlayerSide.LEFT
        return AppSettings(
            customDownloadTreeUri = prefs.getString(KEY_DOWNLOAD_URI, null),
            customDownloadLabel = prefs.getString(KEY_DOWNLOAD_LABEL, null),
            themeMode = themeMode,
            autoDayStartMinute = prefs.getInt(KEY_AUTO_DAY_START_MIN, DEFAULT_AUTO_DAY_START_MINUTE).coerceIn(0, 1439),
            autoNightStartMinute = prefs.getInt(KEY_AUTO_NIGHT_START_MIN, DEFAULT_AUTO_NIGHT_START_MINUTE).coerceIn(0, 1439),
            dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false),
            reduceMotion = prefs.getBoolean(KEY_REDUCE_MOTION, false),
            plumSnowBackdrop = prefs.getBoolean(KEY_PLUM_SNOW_BACKDROP, true),
            hasCompletedOnboarding = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false),
            hasSeenHomeFabHint = prefs.getBoolean(KEY_HOME_FAB_HINT_SEEN, false),
            backgroundKeepAlive = prefs.getBoolean(KEY_BACKGROUND_KEEP_ALIVE, true),
            showHiddenFiles = prefs.getBoolean(KEY_SHOW_HIDDEN_FILES, false),
            defaultViewMode = defaultViewMode,
            enableThumbnails = prefs.getBoolean(KEY_ENABLE_THUMBNAILS, true),
            homeSearchExpandedByDefault = prefs.getBoolean(KEY_HOME_SEARCH_EXPANDED, true),
            miniPlayerDefaultSide = miniPlayerSide,
            favoriteBackToHome = prefs.getBoolean(KEY_FAVORITE_BACK_TO_HOME, true),
            autoCheckUpdate = prefs.getBoolean(KEY_AUTO_CHECK_UPDATE, true),
            ignoredUpdateVersion = prefs.getString(KEY_IGNORED_UPDATE_VERSION, "").orEmpty(),
            lastUpdateCheckMillis = prefs.getLong(KEY_LAST_UPDATE_CHECK_MILLIS, 0L),
        )
    }

    fun setCustomDownloadTree(uri: Uri) {
        val label = formatTreeUriLabel(uri)
        prefs.edit()
            .putString(KEY_DOWNLOAD_URI, uri.toString())
            .putString(KEY_DOWNLOAD_LABEL, label)
            .apply()
        _settings.value = _settings.value.copy(
            customDownloadTreeUri = uri.toString(),
            customDownloadLabel = label,
        )
    }

    fun resetDownloadDir() {
        prefs.edit()
            .remove(KEY_DOWNLOAD_URI)
            .remove(KEY_DOWNLOAD_LABEL)
            .apply()
        _settings.value = _settings.value.copy(
            customDownloadTreeUri = null,
            customDownloadLabel = null,
        )
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun setAutoDayNightSchedule(dayStartMinute: Int, nightStartMinute: Int) {
        val safeDay = dayStartMinute.coerceIn(0, 1439)
        val safeNight = nightStartMinute.coerceIn(0, 1439)
        prefs.edit()
            .putInt(KEY_AUTO_DAY_START_MIN, safeDay)
            .putInt(KEY_AUTO_NIGHT_START_MIN, safeNight)
            .apply()
        _settings.value = _settings.value.copy(
            autoDayStartMinute = safeDay,
            autoNightStartMinute = safeNight,
        )
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
        _settings.value = _settings.value.copy(dynamicColor = enabled)
    }

    fun setReduceMotion(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCE_MOTION, enabled).apply()
        _settings.value = _settings.value.copy(reduceMotion = enabled)
    }

    fun setPlumSnowBackdrop(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PLUM_SNOW_BACKDROP, enabled).apply()
        _settings.value = _settings.value.copy(plumSnowBackdrop = enabled)
    }

    fun setOnboardingCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, completed).apply()
        _settings.value = _settings.value.copy(hasCompletedOnboarding = completed)
    }

    fun setHomeFabHintSeen(seen: Boolean) {
        prefs.edit().putBoolean(KEY_HOME_FAB_HINT_SEEN, seen).apply()
        _settings.value = _settings.value.copy(hasSeenHomeFabHint = seen)
    }

    fun setBackgroundKeepAlive(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BACKGROUND_KEEP_ALIVE, enabled).apply()
        _settings.value = _settings.value.copy(backgroundKeepAlive = enabled)
    }

    fun setShowHiddenFiles(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_HIDDEN_FILES, show).apply()
        _settings.value = _settings.value.copy(showHiddenFiles = show)
    }

    fun setDefaultViewMode(mode: BrowserViewMode) {
        prefs.edit().putString(KEY_DEFAULT_VIEW_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(defaultViewMode = mode)
    }

    fun setEnableThumbnails(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLE_THUMBNAILS, enabled).apply()
        _settings.value = _settings.value.copy(enableThumbnails = enabled)
    }

    fun setHomeSearchExpandedByDefault(expanded: Boolean) {
        prefs.edit().putBoolean(KEY_HOME_SEARCH_EXPANDED, expanded).apply()
        _settings.value = _settings.value.copy(homeSearchExpandedByDefault = expanded)
    }

    fun setMiniPlayerDefaultSide(side: MiniPlayerSide) {
        prefs.edit().putString(KEY_MINI_PLAYER_SIDE, side.name).apply()
        _settings.value = _settings.value.copy(miniPlayerDefaultSide = side)
    }

    fun setFavoriteBackToHome(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FAVORITE_BACK_TO_HOME, enabled).apply()
        _settings.value = _settings.value.copy(favoriteBackToHome = enabled)
    }

    fun setAutoCheckUpdate(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK_UPDATE, enabled).apply()
        _settings.value = _settings.value.copy(autoCheckUpdate = enabled)
    }

    fun setIgnoredUpdateVersion(version: String) {
        prefs.edit().putString(KEY_IGNORED_UPDATE_VERSION, version).apply()
        _settings.value = _settings.value.copy(ignoredUpdateVersion = version)
    }

    fun setLastUpdateCheckMillis(millis: Long) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK_MILLIS, millis).apply()
        _settings.value = _settings.value.copy(lastUpdateCheckMillis = millis)
    }

    companion object {
        private const val PREFS_NAME = "smb_browser_settings_v1"
        private const val KEY_DOWNLOAD_URI = "custom_download_tree_uri"
        private const val KEY_DOWNLOAD_LABEL = "custom_download_label"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_AUTO_DAY_START_MIN = "auto_day_start_minute"
        private const val KEY_AUTO_NIGHT_START_MIN = "auto_night_start_minute"
        const val DEFAULT_AUTO_DAY_START_MINUTE = 6 * 60 + 30
        const val DEFAULT_AUTO_NIGHT_START_MINUTE = 18 * 60 + 30
        private const val KEY_AUTO_CHECK_UPDATE = "auto_check_update"
        private const val KEY_IGNORED_UPDATE_VERSION = "ignored_update_version"
        private const val KEY_LAST_UPDATE_CHECK_MILLIS = "last_update_check_millis"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_REDUCE_MOTION = "reduce_motion"
        private const val KEY_PLUM_SNOW_BACKDROP = "plum_snow_backdrop"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_HOME_FAB_HINT_SEEN = "home_fab_hint_seen"
        private const val KEY_BACKGROUND_KEEP_ALIVE = "background_keep_alive"
        private const val KEY_SHOW_HIDDEN_FILES = "show_hidden_files"
        private const val KEY_DEFAULT_VIEW_MODE = "default_view_mode"
        private const val KEY_ENABLE_THUMBNAILS = "enable_thumbnails"
        private const val KEY_HOME_SEARCH_EXPANDED = "home_search_expanded"
        private const val KEY_MINI_PLAYER_SIDE = "mini_player_side"
        private const val KEY_FAVORITE_BACK_TO_HOME = "favorite_back_to_home"

        internal fun formatTreeUriLabel(uri: Uri): String {
            val decoded = Uri.decode(uri.lastPathSegment ?: uri.toString())
            return when {
                decoded.startsWith("primary:") -> {
                    val rel = decoded.removePrefix("primary:").trim('/')
                    if (rel.isEmpty()) "内部存储根目录" else "内部存储 / $rel"
                }
                decoded.contains(":") -> {
                    val parts = decoded.split(":", limit = 2)
                    val rel = parts[1].trim('/')
                    if (rel.isEmpty()) parts[0] else "${parts[0]} / $rel"
                }
                else -> decoded
            }
        }
    }
}
