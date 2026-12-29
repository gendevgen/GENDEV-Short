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
import com.example.data.ThemeMode

private val DarkColors = darkColorScheme(
    primary = ShortCrimson,
    onPrimary = Color.White,
    primaryContainer = ShortCrimsonContainerDark,
    onPrimaryContainer = ShortCrimsonLight,
    secondary = SaverMint,
    onSecondary = Color(0xFF002117),
    secondaryContainer = SaverMintContainerDark,
    onSecondaryContainer = SaverMintLight,
    tertiary = WarmAmber,
    onTertiary = Color(0xFF2B1B00),
    tertiaryContainer = WarmAmberContainerDark,
    onTertiaryContainer = WarmAmber,
    background = ObsidianBackground,
    onBackground = ObsidianOnSurface,
    surface = ObsidianSurface,
    onSurface = ObsidianOnSurface,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianOnSurfaceMuted,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = Color(0xFF16161F),
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF2B2B3A),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2E0404),
)

private val LightColors = lightColorScheme(
    primary = ShortCrimsonDark,
    onPrimary = Color.White,
    primaryContainer = ShortCrimsonContainerLight,
    onPrimaryContainer = ShortCrimsonDark,
    secondary = SaverMintDark,
    onSecondary = Color.White,
    secondaryContainer = SaverMintContainerLight,
    onSecondaryContainer = SaverMintDark,
    tertiary = Color(0xFFC27200),
    onTertiary = Color.White,
    tertiaryContainer = WarmAmberContainerLight,
    onTertiaryContainer = Color(0xFF6B3D00),
    background = CloudBackground,
    onBackground = CloudOnSurface,
    surface = CloudSurface,
    onSurface = CloudOnSurface,
    surfaceVariant = CloudSurfaceVariant,
    onSurfaceVariant = CloudOnSurfaceMuted,
    surfaceContainerLowest = CloudSurface,
    surfaceContainerLow = Color(0xFFF5F3F9),
    surfaceContainer = CloudSurfaceVariant,
    surfaceContainerHigh = CloudSurfaceHigh,
    surfaceContainerHighest = Color(0xFFE0DCE8),
    outline = CloudOutline,
    outlineVariant = CloudOutlineVariant,
    error = Color(0xFFB3261E),
    onError = Color.White,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun GendevShortTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    MaterialTheme(
        colorScheme = if (isDark) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
