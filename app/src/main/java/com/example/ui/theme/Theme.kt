package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ObservatoryPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceCard: Color,
    val border: Color,
    val gridLine: Color,
    val altLaneBg: Color,
    val triggeredRailBg: Color,
    val tickLine: Color,
    val cyan: Color,
    val blue: Color,
    val emerald: Color,
    val amber: Color,
    val coral: Color,
    val gapShade: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color
)

private val DarkPalette = ObservatoryPalette(
    isDark = true,
    bg = ObservatoryBg,
    surface = ObservatorySurface,
    surfaceElevated = ObservatorySurfaceElevated,
    surfaceCard = ObservatorySurfaceCard,
    border = ObservatoryBorder,
    gridLine = ObservatoryGridLine,
    altLaneBg = ObservatoryAltLaneBg,
    triggeredRailBg = ObservatoryTriggeredRailBg,
    tickLine = Color(0xFF475569),
    cyan = SeismicCyan,
    blue = SeismicBlue,
    emerald = SeismicEmerald,
    amber = SeismicAmber,
    coral = SeismicCoral,
    gapShade = SeismicGapShade,
    textPrimary = TextPrimary,
    textSecondary = TextSecondary,
    textMuted = TextMuted
)

private val LightPalette = ObservatoryPalette(
    isDark = false,
    bg = LightObservatoryBg,
    surface = LightObservatorySurface,
    surfaceElevated = LightObservatorySurfaceElevated,
    surfaceCard = LightObservatorySurfaceCard,
    border = LightObservatoryBorder,
    gridLine = LightObservatoryGridLine,
    altLaneBg = LightObservatoryAltLaneBg,
    triggeredRailBg = LightObservatoryTriggeredRailBg,
    tickLine = Color(0xFF94A3B8),
    cyan = LightSeismicCyan,
    blue = LightSeismicBlue,
    emerald = LightSeismicEmerald,
    amber = LightSeismicAmber,
    coral = LightSeismicCoral,
    gapShade = LightSeismicGapShade,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textMuted = LightTextMuted
)

val LocalObservatoryPalette = staticCompositionLocalOf { DarkPalette }

val MaterialTheme.observatoryPalette: ObservatoryPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalObservatoryPalette.current

private val DarkObservatoryColorScheme = darkColorScheme(
    primary = SeismicCyan,
    onPrimary = ObservatoryBg,
    primaryContainer = ObservatorySurfaceCard,
    onPrimaryContainer = SeismicCyan,
    secondary = SeismicEmerald,
    onSecondary = ObservatoryBg,
    secondaryContainer = ObservatorySurfaceElevated,
    onSecondaryContainer = SeismicEmerald,
    tertiary = SeismicAmber,
    error = SeismicCoral,
    background = ObservatoryBg,
    onBackground = TextPrimary,
    surface = ObservatorySurface,
    onSurface = TextPrimary,
    surfaceVariant = ObservatorySurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = ObservatoryBorder
)

private val LightObservatoryColorScheme = lightColorScheme(
    primary = LightSeismicCyan,
    onPrimary = Color.White,
    primaryContainer = LightObservatorySurfaceCard,
    onPrimaryContainer = LightTextPrimary,
    secondary = LightSeismicEmerald,
    onSecondary = Color.White,
    secondaryContainer = LightObservatorySurfaceElevated,
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = LightSeismicAmber,
    error = LightSeismicCoral,
    background = LightObservatoryBg,
    onBackground = LightTextPrimary,
    surface = LightObservatorySurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightObservatorySurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightObservatoryBorder
)

@Composable
fun SeisRttvTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkObservatoryColorScheme else LightObservatoryColorScheme
    val palette = if (darkTheme) DarkPalette else LightPalette

    CompositionLocalProvider(LocalObservatoryPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
