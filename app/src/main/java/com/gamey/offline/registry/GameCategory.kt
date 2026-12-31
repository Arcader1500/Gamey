package com.gamey.offline.registry

enum class GameCategory(
    val displayName: String,
    val shortLabel: String
) {
    LOGIC_GRID("Logic & Grid", "Logic"),
    SORTING_SPATIAL("Sorting & Spatial", "Spatial"),
    MERGE_FALLING("Merge & Falling-Block", "Merge"),
    BOARD_STRATEGY("Board & Strategy", "Board"),
    CARD_DICE("Card & Dice", "Cards"),
    WORD_MEMORY("Word & Memory", "Word"),
    ARCADE_PHYSICS("Arcade & Physics", "Arcade")
}
