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

private val DarkColorScheme = darkColorScheme(
    primary = VermilionPrimary,
    onPrimary = Color.White,
    primaryContainer = VermilionContainerDark,
    onPrimaryContainer = VermilionLight,
    secondary = JadeSecondary,
    onSecondary = Color(0xFF00201D),
    secondaryContainer = JadeContainerDark,
    onSecondaryContainer = JadeSecondary,
    tertiary = ChampagneTertiary,
    onTertiary = Color(0xFF281B00),
    tertiaryContainer = ChampagneContainerDark,
    onTertiaryContainer = ChampagneTertiary,
    background = ObsidianBg,
    onBackground = ObsidianOnSurface,
    surface = ObsidianSurface,
    onSurface = ObsidianOnSurface,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianOnSurfaceVariant,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardHigh,
    surfaceContainerHighest = Color(0xFF292E40),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3E0006)
)

private val LightColorScheme = lightColorScheme(
    primary = VermilionDark,
    onPrimary = Color.White,
    primaryContainer = VermilionContainerLight,
    onPrimaryContainer = Color(0xFF5D110E),
    secondary = JadeDark,
    onSecondary = Color.White,
    secondaryContainer = JadeContainerLight,
    onSecondaryContainer = Color(0xFF003732),
    tertiary = ChampagneDark,
    onTertiary = Color.White,
    tertiaryContainer = ChampagneContainerLight,
    onTertiaryContainer = Color(0xFF3C2800),
    background = PorcelainBg,
    onBackground = PorcelainOnSurface,
    surface = PorcelainSurface,
    onSurface = PorcelainOnSurface,
    surfaceVariant = PorcelainSurfaceVariant,
    onSurfaceVariant = PorcelainOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PorcelainSurface,
    surfaceContainer = PorcelainCard,
    surfaceContainerHigh = PorcelainCardHigh,
    surfaceContainerHighest = PorcelainSurfaceVariant,
    outline = PorcelainOutline,
    outlineVariant = PorcelainOutlineVariant,
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AnichinTheme(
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
