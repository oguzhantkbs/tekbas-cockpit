package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.CockpitAccentTheme
import com.example.data.CockpitBackgroundTheme

data class CockpitPalette(
    val accent: Color,
    val accentSecondary: Color,
    val accentGlow: Color,
    val background: Color,
    val rail: Color,
    val surface: Color,
    val elevated: Color,
    val border: Color,
    val isLight: Boolean = false,
    val textPrimary: Color = TextPrimaryDark,
    val textSecondary: Color = TextSecondaryDark,
    val textMuted: Color = TextMutedDark,
    val onAccent: Color = Color(0xFFFFFFFF),
    val speedCardSurface: Color = DarkSurface,
    val speedCardSurfaceEnd: Color = DarkSurface,
    val speedCardBorder: Color = DarkBorder
)

data class BackgroundColors(
    val background: Color,
    val rail: Color,
    val surface: Color,
    val elevated: Color,
    val border: Color,
    val isLight: Boolean = false,
    val textPrimary: Color = TextPrimaryDark,
    val textSecondary: Color = TextSecondaryDark,
    val textMuted: Color = TextMutedDark
)

fun CockpitBackgroundTheme.colors(): BackgroundColors = when (this) {
    CockpitBackgroundTheme.LIGHT_BLUE,
    CockpitBackgroundTheme.ICE_DAYLIGHT -> BackgroundColors(
        background = LightBg,
        rail = LightRail,
        surface = LightSurface,
        elevated = LightElevated,
        border = LightBorder,
        isLight = true,
        textPrimary = TextPrimaryLight,
        textSecondary = TextSecondaryLight,
        textMuted = TextMutedLight
    )
    else -> BackgroundColors(
        background = DarkBg,
        rail = DarkRail,
        surface = DarkSurface,
        elevated = DarkElevated,
        border = DarkBorder,
        isLight = false,
        textPrimary = TextPrimaryDark,
        textSecondary = TextSecondaryDark,
        textMuted = TextMutedDark
    )
}

val LocalCockpitPalette = staticCompositionLocalOf {
    val bg = CockpitBackgroundTheme.OBSIDIAN.colors()
    CockpitPalette(
        accent = AccentDark,
        accentSecondary = AccentDark,
        accentGlow = AccentDark.copy(alpha = 0.14f),
        background = bg.background,
        rail = bg.rail,
        surface = bg.surface,
        elevated = bg.elevated,
        border = bg.border,
        isLight = bg.isLight,
        textPrimary = bg.textPrimary,
        textSecondary = bg.textSecondary,
        textMuted = bg.textMuted,
        onAccent = Color.White
    )
}

val TekbasShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun TekbasCarTheme(
    accentTheme: CockpitAccentTheme = CockpitAccentTheme.CYAN,
    backgroundTheme: CockpitBackgroundTheme = CockpitBackgroundTheme.OBSIDIAN,
    content: @Composable () -> Unit
) {
    val bg = backgroundTheme.colors()
    val accent = when (accentTheme) {
        CockpitAccentTheme.CYAN -> if (bg.isLight) AccentLight else AccentDark
        CockpitAccentTheme.AMBER -> WarningAmber
        CockpitAccentTheme.EMERALD -> SuccessGreen
        CockpitAccentTheme.CRIMSON -> ErrorRed
    }

    val colorScheme = if (bg.isLight) {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            background = bg.background,
            onBackground = bg.textPrimary,
            surface = bg.surface,
            onSurface = bg.textPrimary,
            surfaceVariant = bg.elevated,
            onSurfaceVariant = bg.textSecondary,
            outline = bg.border,
            error = ErrorRed,
            onError = Color.White
        )
    } else {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            background = bg.background,
            onBackground = bg.textPrimary,
            surface = bg.surface,
            onSurface = bg.textPrimary,
            surfaceVariant = bg.elevated,
            onSurfaceVariant = bg.textSecondary,
            outline = bg.border,
            error = ErrorRed,
            onError = Color.White
        )
    }

    val palette = CockpitPalette(
        accent = accent,
        accentSecondary = accent,
        accentGlow = accent.copy(alpha = 0.14f),
        background = bg.background,
        rail = bg.rail,
        surface = bg.surface,
        elevated = bg.elevated,
        border = bg.border,
        isLight = bg.isLight,
        textPrimary = bg.textPrimary,
        textSecondary = bg.textSecondary,
        textMuted = bg.textMuted,
        onAccent = Color.White,
        speedCardSurface = bg.surface,
        speedCardSurfaceEnd = bg.surface,
        speedCardBorder = bg.border
    )

    CompositionLocalProvider(LocalCockpitPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TekbasTypography,
            shapes = TekbasShapes,
            content = content
        )
    }
}