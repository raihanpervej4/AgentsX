package com.raihan.aiagent.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.raihan.aiagent.domain.model.ThemeMode

data class RaihanGlassColors(
    val isDark: Boolean,
    val background: Color,
    val surfaceGlass: Color,
    val borderGlass: Color,
    val accentCyan: Color,
    val accentViolet: Color,
    val accentMagenta: Color,
    val accentEmerald: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

val LocalGlassColors = staticCompositionLocalOf {
    RaihanGlassColors(
        isDark = true,
        background = DeepSpaceBg,
        surfaceGlass = GlassCardDark,
        borderGlass = GlassBorderDark,
        accentCyan = NeonCyan,
        accentViolet = ElectricViolet,
        accentMagenta = PulseMagenta,
        accentEmerald = CyberEmerald,
        textPrimary = TextPrimaryDark,
        textSecondary = TextSecondaryDark
    )
}

private val DarkScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = DeepSpaceBg,
    secondary = ElectricViolet,
    onSecondary = TextPrimaryDark,
    tertiary = PulseMagenta,
    background = DeepSpaceBg,
    onBackground = TextPrimaryDark,
    surface = MidnightSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = Color(0xFF141E38),
    onSurfaceVariant = TextSecondaryDark,
    error = ErrorRose
)

private val LightScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    secondary = LightSecondary,
    onSecondary = Color.White,
    tertiary = PulseMagenta,
    background = LightCanvasBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = Color(0xFFE0E9F8),
    onSurfaceVariant = TextSecondaryLight,
    error = Color(0xFFC81E45)
)

@Composable
fun RaihanTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val glass = if (isDark) {
        RaihanGlassColors(
            isDark = true,
            background = DeepSpaceBg,
            surfaceGlass = GlassCardDark,
            borderGlass = GlassBorderDark,
            accentCyan = NeonCyan,
            accentViolet = ElectricViolet,
            accentMagenta = PulseMagenta,
            accentEmerald = CyberEmerald,
            textPrimary = TextPrimaryDark,
            textSecondary = TextSecondaryDark
        )
    } else {
        RaihanGlassColors(
            isDark = false,
            background = LightCanvasBg,
            surfaceGlass = GlassCardLight,
            borderGlass = Color(0x33006D9E),
            accentCyan = LightPrimary,
            accentViolet = LightSecondary,
            accentMagenta = Color(0xFFD91F84),
            accentEmerald = Color(0xFF008F63),
            textPrimary = TextPrimaryLight,
            textSecondary = TextSecondaryLight
        )
    }

    CompositionLocalProvider(LocalGlassColors provides glass) {
        MaterialTheme(
            colorScheme = if (isDark) DarkScheme else LightScheme,
            content = content
        )
    }
}
