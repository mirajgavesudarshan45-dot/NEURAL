package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VaultColorScheme = darkColorScheme(
    primary = NeuralTeal,
    onPrimary = OnNeuralTeal,
    primaryContainer = NeuralTealContainer,
    onPrimaryContainer = NeuralTeal,
    secondary = OpticalCyan,
    onSecondary = OnOpticalCyan,
    secondaryContainer = OpticalCyanContainer,
    onSecondaryContainer = OpticalCyan,
    tertiary = CortexIndigo,
    onTertiary = OnCortexIndigo,
    tertiaryContainer = CortexIndigoContainer,
    onTertiaryContainer = CortexIndigo,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceContainer,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianBorderBright,
    outlineVariant = ObsidianBorder,
    error = StatusCrimson,
    onError = ObsidianVoid,
    errorContainer = StatusCrimsonContainer,
    onErrorContainer = StatusCrimson
)

private val VaultShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TeamNeuralForageTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VaultColorScheme,
        typography = Typography,
        shapes = VaultShapes,
        content = content
    )
}
