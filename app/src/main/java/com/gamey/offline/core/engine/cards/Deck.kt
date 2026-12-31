package com.gamey.offline.core.engine.cards

import kotlin.random.Random

/**
 * Deterministic Fisher-Yates shuffler.
 */
object Shuffler {
    fun <T> shuffle(items: MutableList<T>, random: Random = Random.Default) {
        for (i in items.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = items[i]
            items[i] = items[j]
            items[j] = tmp
        }
    }

    fun <T> shuffled(items: List<T>, random: Random = Random.Default): List<T> {
        val copy = items.toMutableList()
        shuffle(copy, random)
        return copy
    }

    fun <T> shuffled(items: List<T>, seed: Long): List<T> = shuffled(items, Random(seed))
}

/**
 * Drawable deck of playing cards with builder factories for standard and Spider variants.
 */
class Deck(initialCards: List<Card>) {
    private val template: List<Card> = initialCards.toList()
    private val cards: MutableList<Card> = initialCards.toMutableList()

    val remaining: Int get() = cards.size
    val isEmpty: Boolean get() = cards.isEmpty()

    fun draw(): Card? = if (cards.isEmpty()) null else cards.removeAt(cards.lastIndex)

    fun draw(count: Int): List<Card> {
        require(count >= 0) { "count must be >= 0, got $count" }
        val drawn = ArrayList<Card>(minOf(count, cards.size))
        repeat(count) {
            val card = draw() ?: return drawn
            drawn.add(card)
        }
        return drawn
    }

    fun peek(): Card? = cards.lastOrNull()

    fun shuffle(random: Random = Random.Default) {
        Shuffler.shuffle(cards, random)
    }

    fun shuffle(seed: Long) {
        shuffle(Random(seed))
    }

    fun reset(shuffle: Boolean = false, random: Random = Random.Default) {
        cards.clear()
        cards.addAll(template)
        if (shuffle) {
            Shuffler.shuffle(cards, random)
        }
    }

    fun toList(): List<Card> = cards.toList()

    companion object {
        fun bySuits(suits: List<Suit>, copiesPerSuit: Int = 1): Deck {
            require(copiesPerSuit > 0) { "copiesPerSuit must be > 0, got $copiesPerSuit" }
            val list = ArrayList<Card>(suits.size * Rank.entries.size * copiesPerSuit)
            for (suit in suits) {
                repeat(copiesPerSuit) {
                    for (rank in Rank.entries) {
                        list.add(Card(rank, suit))
                    }
                }
            }
            return Deck(list)
        }

        fun standard52(): Deck = bySuits(Suit.entries, copiesPerSuit = 1)

        fun double104(): Deck = bySuits(Suit.entries, copiesPerSuit = 2)

        fun spider1Suit(suit: Suit = Suit.SPADES): Deck =
            bySuits(listOf(suit), copiesPerSuit = 8)

        fun spider2Suit(first: Suit = Suit.SPADES, second: Suit = Suit.HEARTS): Deck =
            bySuits(listOf(first, second), copiesPerSuit = 4)

        fun spider4Suit(): Deck = double104()
    }
}
