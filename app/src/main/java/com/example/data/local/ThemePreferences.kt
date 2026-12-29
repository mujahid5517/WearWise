package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppFontType(val label: String) {
    MODERN_SANS("Modern Sans"),
    EDITORIAL_SERIF("Editorial Serif"),
    CLEAN_MONO("Clean Mono")
}

enum class AppFontSize(val label: String, val scale: Float) {
    DEFAULT("Default", 1f),
    LARGE("Large", 1.125f),
    SMALL("Small", 0.875f)
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark");

    fun resolvesToDark(systemIsDark: Boolean = true): Boolean {
        return when (this) {
            SYSTEM -> systemIsDark
            LIGHT -> false
            DARK -> true
        }
    }
}

class ThemePreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()
    private val _fontType = MutableStateFlow(loadEnum(FONT_TYPE_KEY, AppFontType.MODERN_SANS))
    val fontType: StateFlow<AppFontType> = _fontType.asStateFlow()
    private val _fontSize = MutableStateFlow(loadEnum(FONT_SIZE_KEY, AppFontSize.DEFAULT))
    val fontSize: StateFlow<AppFontSize> = _fontSize.asStateFlow()

    private fun loadThemeMode(): AppThemeMode {
        val storedMode = when {
            prefs.contains(MAIN_THEME_MODE_KEY) -> prefs.getString(MAIN_THEME_MODE_KEY, null)
            prefs.contains(FEATURE_THEME_MODE_KEY) -> prefs.getString(FEATURE_THEME_MODE_KEY, null)
            else -> null
        }
        return runCatching {
            AppThemeMode.valueOf(storedMode ?: AppThemeMode.DARK.name)
        }.getOrDefault(AppThemeMode.DARK)
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit()
            .putString(MAIN_THEME_MODE_KEY, mode.name)
            .putString(FEATURE_THEME_MODE_KEY, mode.name)
            .apply()
        _themeMode.value = mode
    }

    fun setFontType(fontType: AppFontType) {
        prefs.edit().putString(FONT_TYPE_KEY, fontType.name).apply()
        _fontType.value = fontType
    }

    fun setFontSize(fontSize: AppFontSize) {
        prefs.edit().putString(FONT_SIZE_KEY, fontSize.name).apply()
        _fontSize.value = fontSize
    }

    private inline fun <reified T : Enum<T>> loadEnum(key: String, default: T): T =
        runCatching { enumValueOf<T>(prefs.getString(key, null) ?: default.name) }.getOrDefault(default)

    companion object {
        private const val PREFERENCES_NAME = "wearwise_theme_prefs"
        private const val MAIN_THEME_MODE_KEY = "theme_mode"
        private const val FEATURE_THEME_MODE_KEY = "key_theme_mode"
        private const val FONT_TYPE_KEY = "font_type"
        private const val FONT_SIZE_KEY = "font_size"
    }
}
