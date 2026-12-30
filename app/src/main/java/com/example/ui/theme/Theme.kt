package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HackerGptDarkColorScheme = darkColorScheme(
    primary = MatrixEmerald,
    onPrimary = OnMatrixEmerald,
    primaryContainer = MatrixEmeraldContainer,
    onPrimaryContainer = MatrixEmerald,
    secondary = ElectricCyan,
    onSecondary = OnElectricCyan,
    secondaryContainer = ElectricCyanContainer,
    onSecondaryContainer = ElectricCyan,
    tertiary = CyberAmber,
    onTertiary = ObsidianVoid,
    tertiaryContainer = CyberAmberContainer,
    onTertiaryContainer = CyberAmber,
    error = AlertCrimson,
    onError = ObsidianVoid,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimson,
    background = ObsidianVoid,
    onBackground = TerminalWhite,
    surface = CarbonSurface,
    onSurface = TerminalWhite,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = TerminalMuted,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = ElevatedSlate,
    surfaceContainerHigh = CardSlateHigh,
    outline = BorderHairline,
    outlineVariant = ElevatedSlate
)

private val HackerGptShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HackerGptTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HackerGptDarkColorScheme,
        typography = HackerGptTypography,
        shapes = HackerGptShapes,
        content = content
    )
}
