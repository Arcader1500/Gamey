package com.gamey.offline.core.engine.cards

/**
 * Standard playing card suit colors.
 */
enum class SuitColor {
    RED,
    BLACK
}

/**
 * Standard four playing card suits.
 */
enum class Suit(
    val symbol: String,
    val color: SuitColor
) {
    SPADES("♠", SuitColor.BLACK),
    HEARTS("♥", SuitColor.RED),
    DIAMONDS("♦", SuitColor.RED),
    CLUBS("♣", SuitColor.BLACK);

    val isRed: Boolean get() = color == SuitColor.RED
    val isBlack: Boolean get() = color == SuitColor.BLACK
}

/**
 * Standard playing card ranks from Ace (1) through King (13).
 */
enum class Rank(
    val value: Int,
    val label: String
) {
    ACE(1, "A"),
    TWO(2, "2"),
    THREE(3, "3"),
    FOUR(4, "4"),
    FIVE(5, "5"),
    SIX(6, "6"),
    SEVEN(7, "7"),
    EIGHT(8, "8"),
    NINE(9, "9"),
    TEN(10, "10"),
    JACK(11, "J"),
    QUEEN(12, "Q"),
    KING(13, "K")
}

/**
 * Immutable playing card.
 */
data class Card(val rank: Rank, val suit: Suit) {
    val color: SuitColor get() = suit.color
    val isRed: Boolean get() = suit.isRed
    val isBlack: Boolean get() = suit.isBlack
    val shortLabel: String get() = "${rank.label}${suit.symbol}"

    override fun toString(): String = shortLabel
}
