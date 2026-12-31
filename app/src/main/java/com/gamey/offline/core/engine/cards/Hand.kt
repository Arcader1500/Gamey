package com.gamey.offline.core.engine.cards

/**
 * Mutable collection of cards representing a player hand or pile.
 */
class Hand(initialCards: List<Card> = emptyList()) {
    private val mutableCards = initialCards.toMutableList()

    val cards: List<Card> get() = mutableCards.toList()
    val size: Int get() = mutableCards.size
    val isEmpty: Boolean get() = mutableCards.isEmpty()

    fun add(card: Card) {
        mutableCards.add(card)
    }

    fun addAll(cards: Iterable<Card>) {
        mutableCards.addAll(cards)
    }

    fun remove(card: Card): Boolean = mutableCards.remove(card)

    fun removeAt(index: Int): Card = mutableCards.removeAt(index)

    fun removeLast(): Card? = mutableCards.removeLastOrNull()

    fun clear() {
        mutableCards.clear()
    }

    fun contains(card: Card): Boolean = card in mutableCards

    fun sortBySuitThenRank() {
        mutableCards.sortWith(compareBy<Card> { it.suit.ordinal }.thenBy { it.rank.value })
    }

    fun sortByRank() {
        mutableCards.sortWith(compareBy<Card> { it.rank.value }.thenBy { it.suit.ordinal })
    }
}

/**
 * Reusable card stacking and run validators for Klondike, FreeCell, and Spider Solitaire.
 */
object CardRunValidators {
    fun canStackDescendingAlternating(card: Card, onto: Card): Boolean =
        card.color != onto.color && card.rank.value == onto.rank.value - 1

    fun canStackDescendingSameSuit(card: Card, onto: Card): Boolean =
        card.suit == onto.suit && card.rank.value == onto.rank.value - 1

    fun canStackDescendingAnySuit(card: Card, onto: Card): Boolean =
        card.rank.value == onto.rank.value - 1

    fun canStackAscendingSameSuit(card: Card, onto: Card): Boolean =
        card.suit == onto.suit && card.rank.value == onto.rank.value + 1

    fun isDescendingAlternatingRun(cards: List<Card>): Boolean =
        isValidRun(cards) { next, prev -> canStackDescendingAlternating(next, prev) }

    fun isDescendingSameSuitRun(cards: List<Card>): Boolean =
        isValidRun(cards) { next, prev -> canStackDescendingSameSuit(next, prev) }

    fun isDescendingAnySuitRun(cards: List<Card>): Boolean =
        isValidRun(cards) { next, prev -> canStackDescendingAnySuit(next, prev) }

    fun isAscendingSameSuitRun(cards: List<Card>): Boolean =
        isValidRun(cards) { next, prev -> canStackAscendingSameSuit(next, prev) }

    private inline fun isValidRun(cards: List<Card>, pairValid: (next: Card, prev: Card) -> Boolean): Boolean {
        if (cards.isEmpty()) return false
        for (i in 1 until cards.size) {
            if (!pairValid(cards[i], cards[i - 1])) return false
        }
        return true
    }
}
