package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TypeCDarkColorScheme = darkColorScheme(
    primary = CyanElectric,
    onPrimary = ObsidianBg,
    primaryContainer = CyanMuted,
    onPrimaryContainer = CyanElectric,
    secondary = EmeraldVolt,
    onSecondary = ObsidianBg,
    secondaryContainer = EmeraldMuted,
    onSecondaryContainer = EmeraldVolt,
    tertiary = AmberThermal,
    onTertiary = ObsidianBg,
    tertiaryContainer = AmberMuted,
    onTertiaryContainer = AmberThermal,
    error = CoralAlert,
    onError = ObsidianBg,
    errorContainer = CoralMuted,
    onErrorContainer = CoralAlert,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutline
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun TypeCVoiceTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TypeCDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
