package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SilencioColorScheme = darkColorScheme(
    primary = AmberKey,
    onPrimary = VoidNight,
    primaryContainer = TealMuted,
    onPrimaryContainer = BoneText,
    secondary = TealFlashlight,
    onSecondary = VoidNight,
    secondaryContainer = TileElevated,
    onSecondaryContainer = BoneText,
    tertiary = CrimsonRibbon,
    onTertiary = BoneText,
    background = VoidNight,
    onBackground = BoneText,
    surface = SlateHall,
    onSurface = BoneText,
    surfaceVariant = TileSurface,
    onSurfaceVariant = FogText,
    outline = BorderGlass,
    error = DangerRed,
    onError = VoidNight
)

val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun SilencioEscolarTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SilencioColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
