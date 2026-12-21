package com.example.data.local

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLanguage(val code: String, val nativeName: String) {
    ENGLISH("en", "English"),
    SPANISH("es", "Español"),
    FRENCH("fr", "Français"),
    AMHARIC("am", "አማርኛ")
}

class LanguageManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val _currentLanguage = MutableStateFlow(
        AppLanguage.entries.firstOrNull { it.code == prefs.getString(KEY_LANGUAGE, null) }
            ?: AppLanguage.ENGLISH
    )
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    fun setLanguage(lang: AppLanguage) {
        _currentLanguage.value = lang
        prefs.edit().putString(KEY_LANGUAGE, lang.code).apply()
    }

    fun toggleLanguage() {
        val languages = AppLanguage.entries
        val next = (languages.indexOf(_currentLanguage.value) + 1) % languages.size
        setLanguage(languages[next])
    }

    fun getString(key: String, lang: AppLanguage = _currentLanguage.value): String {
        val english = when (key) {
            "app_title" -> "WEARWISE"
            "app_subtitle" -> "AI COUTURE"
            "nav_outfits" -> "Outfits"
            "nav_closet" -> "Closet"
            "nav_avatar" -> "Avatar"
            "nav_planner" -> "Planner"
            "nav_shop" -> "Shop"
            "nav_profile" -> "Profile"
            else -> return key
        }
        return translations[lang]?.get(key) ?: english
    }

    companion object {
        private const val PREFERENCES_NAME = "wearwise_lang_prefs"
        private const val KEY_LANGUAGE = "lang"

        private val translations = mapOf(
            AppLanguage.SPANISH to mapOf(
                "app_subtitle" to "MODA CON IA",
                "nav_outfits" to "Conjuntos",
                "nav_closet" to "Armario",
                "nav_avatar" to "Avatar",
                "nav_planner" to "Planificador",
                "nav_shop" to "Tienda",
                "nav_profile" to "Perfil"
            ),
            AppLanguage.FRENCH to mapOf(
                "app_subtitle" to "MODE IA",
                "nav_outfits" to "Tenues",
                "nav_closet" to "Garde-robe",
                "nav_avatar" to "Avatar",
                "nav_planner" to "Planning",
                "nav_shop" to "Boutique",
                "nav_profile" to "Profil"
            ),
            AppLanguage.AMHARIC to mapOf(
                "app_subtitle" to "አውቶሜትድ የውበት ጥበብ",
                "nav_outfits" to "አልባሳት",
                "nav_closet" to "ቁም ሳጥን",
                "nav_avatar" to "አቫታር",
                "nav_planner" to "መርሃ ግብር",
                "nav_shop" to "ግብይት",
                "nav_profile" to "መገለጫ"
            )
        )
    }
}

val LocalAppLanguage = compositionLocalOf { AppLanguage.ENGLISH }
val LocalLanguageManager = compositionLocalOf<LanguageManager?> { null }
