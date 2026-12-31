package com.gamey.offline.games.word.memory

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryEngineTest {
    @Test
    fun deckContainsExactPairs() {
        val engine = MemoryEngine(DifficultyTier.EASY, seed = 10L)
        val cards = engine.getCards()
        assertEquals(16, cards.size)
        for (sym in 0 until engine.config.pairCount) {
            assertEquals(2, cards.count { it.symbolId == sym })
        }
    }

    @Test
    fun matchingPairScoresAndKeepsTurnMismatchSwitchesTurn() {
        val engine = MemoryEngine(DifficultyTier.EASY, seed = 10L)
        val cards = engine.getCards()
        val pair = cards.indices.groupBy { cards[it].symbolId }.values.first()
        assertEquals(FlipOutcome.FIRST_CARD, engine.flipCard(pair[0]))
        assertEquals(FlipOutcome.MATCH, engine.flipCard(pair[1]))
        assertEquals(1, engine.player1Pairs)
        assertEquals(MemoryEngine.PLAYER_1, engine.currentPlayer)

        val remaining = cards.indices.filter { it !in pair }
        val diffA = remaining.first()
        val diffB = remaining.first { cards[it].symbolId != cards[diffA].symbolId }
        assertEquals(FlipOutcome.FIRST_CARD, engine.flipCard(diffA))
        assertEquals(FlipOutcome.MISMATCH, engine.flipCard(diffB))
        assertTrue(engine.isAwaitingHide)
        engine.hideMismatchedPair()
        assertFalse(engine.isAwaitingHide)
        assertEquals(MemoryEngine.PLAYER_2, engine.currentPlayer)
        assertNotNull(engine.chooseBotMove())
    }
}
