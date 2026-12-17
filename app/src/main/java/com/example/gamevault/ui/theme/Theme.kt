package com.example.gamevault.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val GameVaultDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = OnNeonCyan,
    primaryContainer = NeonCyanContainer,
    onPrimaryContainer = OnNeonCyanContainer,
    secondary = CyberViolet,
    onSecondary = OnCyberViolet,
    secondaryContainer = CyberVioletContainer,
    onSecondaryContainer = OnCyberVioletContainer,
    tertiary = RatingGold,
    onTertiary = OnRatingGold,
    tertiaryContainer = RatingGoldContainer,
    onTertiaryContainer = TextPrimary,
    background = VaultObsidian,
    onBackground = TextPrimary,
    surface = VaultSurface,
    onSurface = TextPrimary,
    surfaceVariant = VaultSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VaultObsidian,
    surfaceContainerLow = VaultSurface,
    surfaceContainer = VaultSurfaceElevated,
    surfaceContainerHigh = VaultSurfaceHigh,
    surfaceContainerHighest = VaultSurfaceHigh,
    outline = VaultOutline,
    outlineVariant = VaultOutlineVariant,
    error = CrimsonError,
    onError = OnCrimsonError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = TextPrimary
)

private val GameVaultLightColorScheme = lightColorScheme(
    primary = TacticalTeal,
    onPrimary = LightSurface,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF134E4A),
    secondary = Color(0xFF0F172A),
    onSecondary = LightSurface,
    secondaryContainer = LightChip,
    onSecondaryContainer = LightTextPrimary,
    tertiary = PriorityMedium,
    onTertiary = LightSurface,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = LightChip,
    surfaceContainerHighest = LightChip,
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = PriorityHigh,
    onError = LightSurface
)

@Composable
fun GameVaultTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        GameVaultDarkColorScheme
    } else {
        GameVaultLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GameVaultTypography,
        content = content
    )
}
