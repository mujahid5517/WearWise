package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

    companion object {
        private const val PREFERENCES_NAME = "wearwise_theme_prefs"
        private const val MAIN_THEME_MODE_KEY = "theme_mode"
        private const val FEATURE_THEME_MODE_KEY = "key_theme_mode"
    }
}
