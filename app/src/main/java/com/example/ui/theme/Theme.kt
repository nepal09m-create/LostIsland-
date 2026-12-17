package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FrontierDarkScheme = darkColorScheme(
    primary = AmberTorch,
    onPrimary = AbyssalDeep,
    primaryContainer = LagoonElevated,
    onPrimaryContainer = AmberLight,
    secondary = TealBeacon,
    onSecondary = AbyssalDeep,
    secondaryContainer = LagoonSurface,
    onSecondaryContainer = TealBeacon,
    tertiary = JungleEmerald,
    onTertiary = AbyssalDeep,
    background = AbyssalDeep,
    onBackground = SandParchment,
    surface = OceanSlate,
    onSurface = SandParchment,
    surfaceVariant = LagoonSurface,
    onSurfaceVariant = MistMuted,
    outline = OutlineSubtle,
    error = DangerCoral,
    onError = SandParchment
)

private val FrontierShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun LostIslandTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FrontierDarkScheme,
        typography = LostIslandTypography,
        shapes = FrontierShapes,
        content = content
    )
}
