package com.gamey.offline.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = ArcadeMint,
    onPrimary = ArcadeMintDark,
    primaryContainer = Color(0xFF123C32),
    onPrimaryContainer = ArcadeMint,
    secondary = ArcadeAmber,
    onSecondary = ArcadeAmberDark,
    secondaryContainer = Color(0xFF3A2910),
    onSecondaryContainer = ArcadeAmber,
    tertiary = ArcadeCoral,
    onTertiary = Color(0xFF3B0B14),
    background = ArcadeBgDark,
    onBackground = ArcadeTextPrimaryDark,
    surface = ArcadeSurfaceDark,
    onSurface = ArcadeTextPrimaryDark,
    surfaceVariant = ArcadeSurfaceVariantDark,
    onSurfaceVariant = ArcadeTextSecondaryDark,
    outline = ArcadeOutlineDark,
    outlineVariant = Color(0xFF1E2942)
)

private val LightColorScheme = lightColorScheme(
    primary = ArcadeTealPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFF5EC),
    onPrimaryContainer = Color(0xFF003B33),
    secondary = ArcadeAmberSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEBC8),
    onSecondaryContainer = Color(0xFF4A2800),
    tertiary = ArcadeCoralTertiary,
    onTertiary = Color.White,
    background = ArcadeBgLight,
    onBackground = ArcadeTextPrimaryLight,
    surface = ArcadeSurfaceLight,
    onSurface = ArcadeTextPrimaryLight,
    surfaceVariant = ArcadeSurfaceVariantLight,
    onSurfaceVariant = ArcadeTextSecondaryLight,
    outline = ArcadeOutlineLight,
    outlineVariant = Color(0xFFDAE2F2)
)

@Composable
fun GameyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GameyTypography,
        content = content
    )
}
