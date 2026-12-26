package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = TrackFlame,
    onPrimary = Color.White,
    primaryContainer = TrackFlameContainerLight,
    onPrimaryContainer = TrackFlameDark,
    secondary = StadiumGold,
    onSecondary = Color(0xFF2B1E00),
    secondaryContainer = StadiumGoldContainerLight,
    onSecondaryContainer = Color(0xFF422E00),
    tertiary = LaneTeal,
    onTertiary = Color.White,
    tertiaryContainer = LaneTealContainerLight,
    onTertiaryContainer = Color(0xFF003630),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    outline = LightBorder,
    outlineVariant = LightBorder
)

private val DarkColorScheme = darkColorScheme(
    primary = TrackFlameBright,
    onPrimary = Color(0xFF2B0A04),
    primaryContainer = TrackFlameContainerDark,
    onPrimaryContainer = Color(0xFFFFDAD2),
    secondary = StadiumGoldBright,
    onSecondary = Color(0xFF2E2000),
    secondaryContainer = StadiumGoldContainerDark,
    onSecondaryContainer = Color(0xFFFFE7A3),
    tertiary = LaneTealBright,
    onTertiary = Color(0xFF00372E),
    tertiaryContainer = LaneTealContainerDark,
    onTertiaryContainer = Color(0xFFB3F8E7),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    outline = DarkBorder,
    outlineVariant = DarkBorder
)

val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JlsnTrackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
