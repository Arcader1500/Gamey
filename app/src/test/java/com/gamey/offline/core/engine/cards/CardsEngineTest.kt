package com.gamey.offline.core.engine.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardsEngineTest {

    @Test
    fun `deck builders produce expected sizes and seeded shuffle is deterministic`() {
        val standard = Deck.standard52()
        assertEquals(52, standard.remaining)

        val double = Deck.double104()
        assertEquals(104, double.remaining)

        val spider1 = Deck.spider1Suit()
        assertEquals(104, spider1.remaining)
        assertTrue(spider1.toList().all { it.suit == Suit.SPADES })

        val spider2 = Deck.spider2Suit()
        assertEquals(104, spider2.remaining)
        assertEquals(setOf(Suit.SPADES, Suit.HEARTS), spider2.toList().map { it.suit }.toSet())

        val d1 = Deck.standard52().also { it.shuffle(seed = 99L) }
        val d2 = Deck.standard52().also { it.shuffle(seed = 99L) }
        assertEquals(d1.toList(), d2.toList())
        assertNotEquals(Deck.standard52().toList(), d1.toList())

        val drawn = d1.draw(5)
        assertEquals(5, drawn.size)
        assertEquals(47, d1.remaining)
        d1.reset()
        assertEquals(52, d1.remaining)
    }

    @Test
    fun `hand operations and run validators work for klondike and spider`() {
        val hand = Hand()
        hand.add(Card(Rank.KING, Suit.SPADES))
        hand.add(Card(Rank.QUEEN, Suit.HEARTS))
        hand.add(Card(Rank.JACK, Suit.CLUBS))
        assertEquals(3, hand.size)
        assertTrue(CardRunValidators.isDescendingAlternatingRun(hand.cards))
        assertFalse(CardRunValidators.isDescendingSameSuitRun(hand.cards))

        val spiderRun = listOf(
            Card(Rank.FIVE, Suit.SPADES),
            Card(Rank.FOUR, Suit.SPADES),
            Card(Rank.THREE, Suit.SPADES)
        )
        assertTrue(CardRunValidators.isDescendingSameSuitRun(spiderRun))
        assertTrue(CardRunValidators.isAscendingSameSuitRun(spiderRun.reversed()))
        assertTrue(CardRunValidators.canStackDescendingAlternating(
            Card(Rank.TEN, Suit.DIAMONDS),
            Card(Rank.JACK, Suit.CLUBS)
        ))
    }

    @Test
    fun `trick evaluator respects lead suit trump suit and aceHigh`() {
        val plays = listOf(
            PlayedCard(1, Card(Rank.TEN, Suit.HEARTS)),
            PlayedCard(2, Card(Rank.KING, Suit.HEARTS)),
            PlayedCard(3, Card(Rank.ACE, Suit.CLUBS)),
            PlayedCard(4, Card(Rank.TWO, Suit.SPADES))
        )
        assertEquals(2, TrickEvaluator.winningPlayer(plays, trumpSuit = null))
        assertEquals(4, TrickEvaluator.winningPlayer(plays, trumpSuit = Suit.SPADES))

        val acePlays = listOf(
            PlayedCard(1, Card(Rank.KING, Suit.DIAMONDS)),
            PlayedCard(2, Card(Rank.ACE, Suit.DIAMONDS))
        )
        assertEquals(2, TrickEvaluator.winningPlayer(acePlays, aceHigh = true))
        assertEquals(1, TrickEvaluator.winningPlayer(acePlays, aceHigh = false))
    }
}
