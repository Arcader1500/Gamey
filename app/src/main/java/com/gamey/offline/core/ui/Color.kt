package com.gamey.offline.core.ui

import androidx.compose.ui.graphics.Color
import com.gamey.offline.registry.GameCategory

// Brand & Arcade Dark Palette
val ArcadeBgDark = Color(0xFF0B0F1A)
val ArcadeSurfaceDark = Color(0xFF131A2B)
val ArcadeSurfaceVariantDark = Color(0xFF1B243B)
val ArcadeOutlineDark = Color(0xFF283552)
val ArcadeMint = Color(0xFF4AE3B5)
val ArcadeMintDark = Color(0xFF0A2E24)
val ArcadeAmber = Color(0xFFFFB74D)
val ArcadeAmberDark = Color(0xFF332106)
val ArcadeCoral = Color(0xFFFF6B81)
val ArcadeTextPrimaryDark = Color(0xFFF1F5FF)
val ArcadeTextSecondaryDark = Color(0xFF9AA8C7)

// High-Contrast Light Palette
val ArcadeBgLight = Color(0xFFF4F6FB)
val ArcadeSurfaceLight = Color(0xFFFFFFFF)
val ArcadeSurfaceVariantLight = Color(0xFFE7ECF7)
val ArcadeOutlineLight = Color(0xFFC9D4EA)
val ArcadeTealPrimary = Color(0xFF00796B)
val ArcadeAmberSecondary = Color(0xFFD97706)
val ArcadeCoralTertiary = Color(0xFFD63653)
val ArcadeTextPrimaryLight = Color(0xFF0F172A)
val ArcadeTextSecondaryLight = Color(0xFF475569)

fun categoryAccentColor(category: GameCategory): Color = when (category) {
    GameCategory.LOGIC_GRID -> Color(0xFF5B8CFF)
    GameCategory.SORTING_SPATIAL -> Color(0xFF9B7BFF)
    GameCategory.MERGE_FALLING -> Color(0xFFFF9F43)
    GameCategory.BOARD_STRATEGY -> Color(0xFFFF6B81)
    GameCategory.CARD_DICE -> Color(0xFF38BDF8)
    GameCategory.WORD_MEMORY -> Color(0xFFF472B6)
    GameCategory.ARCADE_PHYSICS -> Color(0xFF4AE3B5)
}
