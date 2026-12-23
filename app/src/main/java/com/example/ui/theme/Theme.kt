package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = BiometricCyan,
    onPrimary = BiometricCyanDeep,
    primaryContainer = BiometricCyanContainer,
    onPrimaryContainer = OnBiometricCyanContainer,
    secondary = VaultAmber,
    onSecondary = VaultAmberDeep,
    secondaryContainer = VaultAmberContainer,
    onSecondaryContainer = OnVaultAmberContainer,
    tertiary = FrostIndigo,
    onTertiary = Color(0xFF0A1F44),
    tertiaryContainer = FrostIndigoContainer,
    onTertiaryContainer = OnFrostIndigoContainer,
    background = ObsidianCanvas,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF243649),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = ShieldError,
    onError = Color(0xFF3E040C),
    errorContainer = ShieldErrorContainer,
    onErrorContainer = OnShieldErrorContainer
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = Color(0xFF9C6000),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE0B2),
    onSecondaryContainer = Color(0xFF331D00),
    tertiary = Color(0xFF2B59C3),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCE7FF),
    onTertiaryContainer = Color(0xFF0A1F44),
    background = LightCanvas,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightOutline,
    outlineVariant = Color(0xFFDCE4ED),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

val PrivacyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun PrivacyScreenTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = PrivacyShapes,
            content = content
        )
    }
}
