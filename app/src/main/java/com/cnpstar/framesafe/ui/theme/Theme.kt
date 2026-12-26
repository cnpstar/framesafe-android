package com.cnpstar.framesafe.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FrameSafeDarkColorScheme = darkColorScheme(
    primary = SafeZoneMint,
    onPrimary = StudioOnPrimary,
    primaryContainer = SafeZoneMintDim,
    onPrimaryContainer = SafeZoneMint,
    secondary = CenterAxisIce,
    onSecondary = ObsidianBackground,
    secondaryContainer = StudioSurfaceElevated,
    onSecondaryContainer = StudioOnSurface,
    tertiary = CropAmber,
    onTertiary = ObsidianBackground,
    background = ObsidianBackground,
    onBackground = StudioOnSurface,
    surface = StudioSurface,
    onSurface = StudioOnSurface,
    surfaceVariant = StudioSurfaceContainer,
    onSurfaceVariant = StudioOnSurfaceVariant,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceContainer,
    surfaceContainerHigh = StudioSurfaceElevated,
    surfaceContainerHighest = StudioBorder,
    outline = StudioBorder,
    outlineVariant = StudioSurfaceElevated,
    error = DangerCoral,
    onError = ObsidianBackground,
    errorContainer = DangerCoralDim,
    onErrorContainer = DangerCoral,
)

private val FrameSafeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FrameSafeTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = FrameSafeDarkColorScheme,
        typography = FrameSafeTypography,
        shapes = FrameSafeShapes,
        content = content,
    )
}
