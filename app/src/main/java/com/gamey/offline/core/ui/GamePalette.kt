package com.gamey.offline.core.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Dedicated colorblind-safe 8-color semantic in-game palette.
 * Engineered to preserve WCAG 2.1 AA contrast across Light and Dark themes
 * independent of dynamic wallpaper colors.
 */
data class GamePalette(
    val accentBlue: Color,
    val accentCoral: Color,
    val accentAmber: Color,
    val accentTeal: Color,
    val accentPurple: Color,
    val accentSage: Color,
    val neutralPieceLight: Color,
    val neutralPieceDark: Color
)

val LightGamePalette = GamePalette(
    accentBlue = Color(0xFF1D63B8),
    accentCoral = Color(0xFFC84032),
    accentAmber = Color(0xFFB77200),
    accentTeal = Color(0xFF008272),
    accentPurple = Color(0xFF6E49A6),
    accentSage = Color(0xFF3E7A44),
    neutralPieceLight = Color(0xFFF8FAFC),
    neutralPieceDark = Color(0xFF1E293B)
)

val DarkGamePalette = GamePalette(
    accentBlue = Color(0xFF6CA8F7),
    accentCoral = Color(0xFFFF7A6B),
    accentAmber = Color(0xFFFFBA43),
    accentTeal = Color(0xFF4EDCC5),
    accentPurple = Color(0xFFB99AF7),
    accentSage = Color(0xFF78CE81),
    neutralPieceLight = Color(0xFFE2E8F0),
    neutralPieceDark = Color(0xFF0F172A)
)

val LocalGamePalette = staticCompositionLocalOf { DarkGamePalette }
