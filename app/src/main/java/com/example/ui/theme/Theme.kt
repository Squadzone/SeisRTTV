package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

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
    primary = Color(0xFF0891B2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE2E8F0),
    onPrimaryContainer = Color(0xFF0F172A),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFD97706),
    error = Color(0xFFDC2626),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1)
)

@Composable
fun SeisRttvTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkObservatoryColorScheme else LightObservatoryColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
