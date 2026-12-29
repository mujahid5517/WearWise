package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.local.AppFontSize
import com.example.data.local.AppFontType

private val editorialShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp)
)

private val lightScheme = lightColorScheme(
    primary = Color(0xFF141518), onPrimary = Color.White, primaryContainer = Color(0xFF5C5349), onPrimaryContainer = Color.White,
    secondary = Color(0xFFB45309), onSecondary = Color.White, secondaryContainer = Color(0xFFFEF3C7), onSecondaryContainer = Color(0xFF78350F),
    tertiary = Color(0xFF464039), onTertiary = Color.White, background = Color(0xFFF8F7F4), onBackground = Color(0xFF141518),
    surface = Color(0xFFF8F7F4), onSurface = Color(0xFF141518), surfaceVariant = Color(0xFFF1EFEA), onSurfaceVariant = Color(0xFF575550),
    outline = Color(0xFF78756E), outlineVariant = Color(0xFFE2DFD7), error = Color(0xFFBE123C), onError = Color.White
)
private val darkScheme = darkColorScheme(
    primary = Color(0xFFD6C9DE), onPrimary = Color(0xFF141017), primaryContainer = Color(0xFF7A5F87), onPrimaryContainer = Color.White,
    secondary = Color(0xFFD6C9DE), onSecondary = Color(0xFF141017), secondaryContainer = Color(0xFF4A3C54), onSecondaryContainer = Color(0xFFF4EFF6),
    background = Color(0xFF141017), onBackground = Color(0xFFF4EFF6), surface = Color(0xFF141017), onSurface = Color(0xFFF4EFF6),
    surfaceVariant = Color(0xFF201926), onSurfaceVariant = Color(0xFFD6C9DE), outline = Color(0xFF8B7898), outlineVariant = Color(0xFF4A3C54),
    error = Color(0xFFFB7185), onError = Color(0xFF141017)
)

@Composable
fun WearWiseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
    fontType: AppFontType = AppFontType.MODERN_SANS,
    fontSize: AppFontSize = AppFontSize.DEFAULT
) {
    SideEffect { WearWisePalette.update(darkTheme) }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = density.density,
            fontScale = density.fontScale * fontSize.scale
        )
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) darkScheme else lightScheme,
            typography = wearWiseTypography(fontType),
            shapes = editorialShapes,
            content = content
        )
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) = WearWiseTheme(darkTheme, content)
