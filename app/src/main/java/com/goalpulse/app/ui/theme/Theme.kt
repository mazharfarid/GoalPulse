package com.goalpulse.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.goalpulse.app.core.model.AppLanguage
import com.goalpulse.app.core.model.AppThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = ElectricEmerald,
    onPrimary = Color(0xFF042110),
    secondary = SkyInfo,
    onSecondary = Color(0xFF041C2B),
    tertiary = TrophyGold,
    onTertiary = Color(0xFF281A00),
    error = LiveCoral,
    onError = Color.White,
    background = PitchBackground,
    onBackground = PitchTextPrimary,
    surface = PitchSurface,
    onSurface = PitchTextPrimary,
    surfaceVariant = PitchSurfaceElevated,
    onSurfaceVariant = PitchTextSecondary,
    outline = PitchBorder
)

private val LightColorScheme = lightColorScheme(
    primary = RichEmerald,
    onPrimary = Color.White,
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    tertiary = TrophyGoldLight,
    onTertiary = Color.White,
    error = LiveCoralLight,
    onError = Color.White,
    background = DaylightBackground,
    onBackground = DaylightTextPrimary,
    surface = DaylightSurface,
    onSurface = DaylightTextPrimary,
    surfaceVariant = DaylightSurfaceElevated,
    onSurfaceVariant = DaylightTextSecondary,
    outline = DaylightBorder
)

@Composable
fun GoalPulseTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    language: AppLanguage = AppLanguage.EN_GB,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = if (useDark) DarkColorScheme else LightColorScheme,
            typography = GoalPulseTypography,
            content = content
        )
    }
}

