package com.example.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Exact palette from Stitch's WearWise Editorial Atelier specification. */
internal object WearWisePalette {
    var isLight by mutableStateOf(false)
        private set
    fun update(darkTheme: Boolean) { isLight = !darkTheme }
}

object WearWiseTokens {
    const val GutterXs = 4
    const val GutterSm = 8
    const val GutterMd = 12
    const val GutterLg = 16
    const val GutterXl = 20
    const val Section = 24
    const val MinimumTouchTarget = 48
}

private val lightBackground = Color(0xFFF8F7F4)
private val lightCard = Color(0xFFFFFFFF)
private val lightLow = Color(0xFFF1EFEA)
private val lightOutline = Color(0xFFE2DFD7)
private val lightInk = Color(0xFF141518)
private val lightTaupe = Color(0xFF5C5349)
private val darkBackground = Color(0xFF141017)
private val darkCard = Color(0xFF3A2F42)
private val darkLow = Color(0xFF201926)
private val darkContainer = Color(0xFF4A3C54)
private val darkText = Color(0xFFF4EFF6)
private val darkLavender = Color(0xFFD6C9DE)
private val darkTaupe = Color(0xFF7A5F87)

val ObsidianBlack = lightInk
val DarkNavyBg: Color get() = if (WearWisePalette.isLight) lightBackground else darkBackground
val CardElevated: Color get() = if (WearWisePalette.isLight) lightCard else darkCard
val CardBorder: Color get() = if (WearWisePalette.isLight) lightOutline else darkContainer
val CardSelected: Color get() = if (WearWisePalette.isLight) lightLow else darkContainer

/** Stitch primary-container, retained under this name to avoid rewriting feature logic. */
val RoyalElectricViolet: Color get() = if (WearWisePalette.isLight) lightTaupe else darkTaupe
val RoyalElectricVioletBright: Color get() = if (WearWisePalette.isLight) lightTaupe else Color(0xFF8D6EA0)
val RoyalVioletDark: Color get() = if (WearWisePalette.isLight) lightInk else darkLow
val VioletGlow: Color get() = RoyalElectricViolet.copy(alpha = 0.18f)
val CoutureAmber: Color get() = if (WearWisePalette.isLight) Color(0xFFB45309) else darkLavender
val CoutureAmberLight: Color get() = if (WearWisePalette.isLight) Color(0xFFFEF3C7) else darkLavender
val CoutureEmerald: Color get() = if (WearWisePalette.isLight) Color(0xFF047857) else Color(0xFF34D399)
val CoutureRose: Color get() = if (WearWisePalette.isLight) Color(0xFFBE123C) else Color(0xFFFB7185)
val TextPrimary: Color get() = if (WearWisePalette.isLight) lightInk else darkText
val TextSecondary: Color get() = if (WearWisePalette.isLight) Color(0xFF575550) else darkLavender
val TextMuted: Color get() = if (WearWisePalette.isLight) Color(0xFF78756E) else Color(0xFFBDAFC5)
val ChipActiveBg: Color get() = if (WearWisePalette.isLight) lightInk else darkLavender
val ChipActiveBorder: Color get() = ChipActiveBg
val ChipInactiveBg: Color get() = if (WearWisePalette.isLight) lightLow else darkLow
val ChipInactiveBorder: Color get() = if (WearWisePalette.isLight) lightOutline else darkContainer
val WarningContainer: Color get() = if (WearWisePalette.isLight) Color(0xFFFEF3C7) else darkContainer
val InfoContainer: Color get() = if (WearWisePalette.isLight) lightLow else darkLow
val SuccessContainer: Color get() = if (WearWisePalette.isLight) Color(0xFFD1FAE5) else Color(0xFF064E3B)
val DangerContainer: Color get() = if (WearWisePalette.isLight) Color(0xFFFFE4E6) else Color(0xFF4C0519)
val DangerBorder: Color get() = if (WearWisePalette.isLight) Color(0xFFFFB6C4) else Color(0xFFFB7185)
