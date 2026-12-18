package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StreetDarkColorScheme = darkColorScheme(
    primary = RacingAmber,
    onPrimary = AsphaltVoid,
    primaryContainer = CarbonElevated,
    onPrimaryContainer = RacingAmberGlow,
    secondary = NitroCyan,
    onSecondary = AsphaltVoid,
    secondaryContainer = CarbonSurface,
    onSecondaryContainer = NitroCyan,
    tertiary = ApexEmerald,
    onTertiary = AsphaltVoid,
    background = AsphaltVoid,
    onBackground = TextPrimary,
    surface = AsphaltDark,
    onSurface = TextPrimary,
    surfaceVariant = CarbonSurface,
    onSurfaceVariant = TextSecondary,
    outline = CarbonOutline,
    error = BrakeRed,
    onError = TextPrimary,
)

@Composable
fun StreetLegendsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StreetDarkColorScheme,
        typography = StreetTypography,
        content = content,
    )
}
