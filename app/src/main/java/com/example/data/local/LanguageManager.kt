package com.example.data.local

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLanguage(val code: String, val nativeName: String) {
    ENGLISH("en", "English"),
    AMHARIC("am", "አማርኛ")
}

val LocalAppLanguage = compositionLocalOf { AppLanguage.ENGLISH }
val LocalLanguageManager = compositionLocalOf<LanguageManager?> { null }

class LanguageManager(context: Context) {
    private val prefs = context.getSharedPreferences("wearwise_lang_prefs", Context.MODE_PRIVATE)
    private val _currentLanguage = MutableStateFlow(
        when (prefs.getString("lang", "en")) {
            "am" -> AppLanguage.AMHARIC
            else -> AppLanguage.ENGLISH
        }
    )
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    fun setLanguage(lang: AppLanguage) {
        _currentLanguage.value = lang
        prefs.edit().putString("lang", lang.code).apply()
    }

    fun toggleLanguage() {
        val next = if (_currentLanguage.value == AppLanguage.ENGLISH) AppLanguage.AMHARIC else AppLanguage.ENGLISH
        setLanguage(next)
    }

    fun getString(key: String, lang: AppLanguage = _currentLanguage.value): String {
        return when (key) {
            "app_title" -> "WEARWISE"
            "app_subtitle" -> if (lang == AppLanguage.AMHARIC) "አውቶሜትድ የውበት ጥበብ" else "AI COUTURE"
            "nav_outfits" -> if (lang == AppLanguage.AMHARIC) "አልባሳት" else "Outfits"
            "nav_closet" -> if (lang == AppLanguage.AMHARIC) "ቁም ሳጥን" else "Closet"
            "nav_avatar" -> if (lang == AppLanguage.AMHARIC) "አቫታር" else "Avatar"
            "nav_planner" -> if (lang == AppLanguage.AMHARIC) "መርሃ ግብር" else "Planner"
            "nav_shop" -> if (lang == AppLanguage.AMHARIC) "ግብይት" else "Shop"
            "nav_profile" -> if (lang == AppLanguage.AMHARIC) "መገለጫ" else "Profile"
            else -> key
        }
    }
}
