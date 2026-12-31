package com.gamey.offline.core.ui

import androidx.compose.ui.graphics.Color
import com.gamey.offline.registry.GameCategory

// Material 3 Fallback Slate-Indigo Palette — Light
val SlatePrimaryLight = Color(0xFF3E5A99)
val SlateOnPrimaryLight = Color(0xFFFFFFFF)
val SlatePrimaryContainerLight = Color(0xFFD8E2FF)
val SlateOnPrimaryContainerLight = Color(0xFF001944)
val SlateSecondaryLight = Color(0xFF565E71)
val SlateOnSecondaryLight = Color(0xFFFFFFFF)
val SlateSecondaryContainerLight = Color(0xFFDAE2F9)
val SlateOnSecondaryContainerLight = Color(0xFF131C2B)
val SlateTertiaryLight = Color(0xFF705574)
val SlateOnTertiaryLight = Color(0xFFFFFFFF)
val SlateTertiaryContainerLight = Color(0xFFFAD8FC)
val SlateOnTertiaryContainerLight = Color(0xFF29132E)
val SlateSurfaceLowestLight = Color(0xFFFFFFFF)
val SlateSurfaceLowLight = Color(0xFFF7F9FC)
val SlateSurfaceContainerLight = Color(0xFFF0F4F8)
val SlateSurfaceHighLight = Color(0xFFE8EDF4)
val SlateSurfaceHighestLight = Color(0xFFDFE5EE)
val SlateOnSurfaceLight = Color(0xFF191C22)
val SlateOnSurfaceVariantLight = Color(0xFF44474F)
val SlateOutlineLight = Color(0xFF74777F)
val SlateOutlineVariantLight = Color(0xFFC4C6D0)
val SlateErrorLight = Color(0xFFBA1A1A)
val SlateOnErrorLight = Color(0xFFFFFFFF)
val SlateErrorContainerLight = Color(0xFFFFDAD6)
val SlateOnErrorContainerLight = Color(0xFF410002)

// Material 3 Fallback Slate-Indigo Palette — Dark
val SlatePrimaryDark = Color(0xFFADC6FF)
val SlateOnPrimaryDark = Color(0xFF102F60)
val SlatePrimaryContainerDark = Color(0xFF25427F)
val SlateOnPrimaryContainerDark = Color(0xFFD8E2FF)
val SlateSecondaryDark = Color(0xFFBEC6DC)
val SlateOnSecondaryDark = Color(0xFF283041)
val SlateSecondaryContainerDark = Color(0xFF3E4759)
val SlateOnSecondaryContainerDark = Color(0xFFDAE2F9)
val SlateTertiaryDark = Color(0xFFDDBCE0)
val SlateOnTertiaryDark = Color(0xFF3F2844)
val SlateTertiaryContainerDark = Color(0xFF573E5B)
val SlateOnTertiaryContainerDark = Color(0xFFFAD8FC)
val SlateSurfaceLowestDark = Color(0xFF0E141B)
val SlateSurfaceLowDark = Color(0xFF161C24)
val SlateSurfaceContainerDark = Color(0xFF1E2530)
val SlateSurfaceHighDark = Color(0xFF28303D)
val SlateSurfaceHighestDark = Color(0xFF333C4B)
val SlateOnSurfaceDark = Color(0xFFE2E6EE)
val SlateOnSurfaceVariantDark = Color(0xFFC4C6D0)
val SlateOutlineDark = Color(0xFF8E919A)
val SlateOutlineVariantDark = Color(0xFF43474E)
val SlateErrorDark = Color(0xFFFFB4AB)
val SlateOnErrorDark = Color(0xFF690005)
val SlateErrorContainerDark = Color(0xFF93000A)
val SlateOnErrorContainerDark = Color(0xFFFFDAD6)

fun categoryAccentColor(
    category: GameCategory,
    palette: GamePalette = DarkGamePalette
): Color = when (category) {
    GameCategory.LOGIC_GRID -> palette.accentBlue
    GameCategory.SORTING_SPATIAL -> palette.accentPurple
    GameCategory.MERGE_FALLING -> palette.accentAmber
    GameCategory.BOARD_STRATEGY -> palette.accentCoral
    GameCategory.CARD_DICE -> palette.accentTeal
    GameCategory.WORD_MEMORY -> palette.accentSage
    GameCategory.ARCADE_PHYSICS -> palette.accentTeal
}
