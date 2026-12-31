package com.gamey.offline.core.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import com.gamey.offline.core.data.ThemeMode

private val FallbackDarkColorScheme = darkColorScheme(
    primary = SlatePrimaryDark,
    onPrimary = SlateOnPrimaryDark,
    primaryContainer = SlatePrimaryContainerDark,
    onPrimaryContainer = SlateOnPrimaryContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = SlateOnSecondaryDark,
    secondaryContainer = SlateSecondaryContainerDark,
    onSecondaryContainer = SlateOnSecondaryContainerDark,
    tertiary = SlateTertiaryDark,
    onTertiary = SlateOnTertiaryDark,
    tertiaryContainer = SlateTertiaryContainerDark,
    onTertiaryContainer = SlateOnTertiaryContainerDark,
    background = SlateSurfaceLowestDark,
    onBackground = SlateOnSurfaceDark,
    surface = SlateSurfaceLowestDark,
    onSurface = SlateOnSurfaceDark,
    surfaceVariant = SlateSurfaceHighDark,
    onSurfaceVariant = SlateOnSurfaceVariantDark,
    surfaceContainerLowest = SlateSurfaceLowestDark,
    surfaceContainerLow = SlateSurfaceLowDark,
    surfaceContainer = SlateSurfaceContainerDark,
    surfaceContainerHigh = SlateSurfaceHighDark,
    surfaceContainerHighest = SlateSurfaceHighestDark,
    outline = SlateOutlineDark,
    outlineVariant = SlateOutlineVariantDark,
    error = SlateErrorDark,
    onError = SlateOnErrorDark,
    errorContainer = SlateErrorContainerDark,
    onErrorContainer = SlateOnErrorContainerDark
)

private val FallbackLightColorScheme = lightColorScheme(
    primary = SlatePrimaryLight,
    onPrimary = SlateOnPrimaryLight,
    primaryContainer = SlatePrimaryContainerLight,
    onPrimaryContainer = SlateOnPrimaryContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = SlateOnSecondaryLight,
    secondaryContainer = SlateSecondaryContainerLight,
    onSecondaryContainer = SlateOnSecondaryContainerLight,
    tertiary = SlateTertiaryLight,
    onTertiary = SlateOnTertiaryLight,
    tertiaryContainer = SlateTertiaryContainerLight,
    onTertiaryContainer = SlateOnTertiaryContainerLight,
    background = SlateSurfaceLowestLight,
    onBackground = SlateOnSurfaceLight,
    surface = SlateSurfaceLowestLight,
    onSurface = SlateOnSurfaceLight,
    surfaceVariant = SlateSurfaceHighLight,
    onSurfaceVariant = SlateOnSurfaceVariantLight,
    surfaceContainerLowest = SlateSurfaceLowestLight,
    surfaceContainerLow = SlateSurfaceLowLight,
    surfaceContainer = SlateSurfaceContainerLight,
    surfaceContainerHigh = SlateSurfaceHighLight,
    surfaceContainerHighest = SlateSurfaceHighestLight,
    outline = SlateOutlineLight,
    outlineVariant = SlateOutlineVariantLight,
    error = SlateErrorLight,
    onError = SlateOnErrorLight,
    errorContainer = SlateErrorContainerLight,
    onErrorContainer = SlateOnErrorContainerLight
)

@Composable
fun GameyTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    GameyTheme(
        darkTheme = darkTheme,
        dynamicColor = dynamicColor,
        hapticsEnabled = hapticsEnabled,
        content = content
    )
}

@Composable
fun GameyTheme(
    darkTheme: Boolean,
    dynamicColor: Boolean = true,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FallbackDarkColorScheme
        else -> FallbackLightColorScheme
    }

    val gamePalette = if (darkTheme) DarkGamePalette else LightGamePalette
    val gameHaptics = rememberGameHaptics(enabled = hapticsEnabled)

    CompositionLocalProvider(
        LocalGamePalette provides gamePalette,
        LocalGameHaptics provides gameHaptics
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GameyTypography,
            shapes = GameyShapes,
            content = content
        )
    }
}
