package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val SkyHopperColorScheme = lightColorScheme(
    primary = ArcadePlayOrange,
    onPrimary = CloudWhite,
    primaryContainer = ArcadeCreamSurface,
    onPrimaryContainer = ArcadeInk,
    secondary = ArcadeTeal,
    onSecondary = CloudWhite,
    secondaryContainer = CloudShadow,
    onSecondaryContainer = ArcadeInk,
    tertiary = ArcadeGreen,
    onTertiary = CloudWhite,
    background = SkyDayTop,
    onBackground = ArcadeInk,
    surface = ArcadeCream,
    onSurface = ArcadeInk,
    surfaceVariant = ArcadeCreamSurface,
    onSurfaceVariant = ArcadeMutedInk,
    error = ArcadeRed,
    onError = CloudWhite,
    outline = ArcadeInk,
)

private val SkyHopperShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun SkyHopperTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SkyHopperColorScheme,
        typography = SkyHopperTypography,
        shapes = SkyHopperShapes,
        content = content,
    )
}
