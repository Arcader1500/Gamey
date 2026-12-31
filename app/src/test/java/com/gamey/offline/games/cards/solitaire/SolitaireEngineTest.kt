package com.gamey.offline.games.cards.solitaire

import com.gamey.offline.core.engine.cards.Card
import com.gamey.offline.core.engine.cards.Rank
import com.gamey.offline.core.engine.cards.Suit
import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SolitaireEngineTest {

    @Test
    fun initialDealHas52CardsInKlondikeLayout() {
        val engine = SolitaireEngine(DifficultyTier.EASY, seed = 100L)
        val state = engine.state()

        // 7 tableau columns with sizes 1..7 and only top card face-up
        assertEquals(7, state.tableau.size)
        for (col in 0 until 7) {
            assertEquals(col + 1, state.tableau[col].size)
            for (idx in 0 until col) {
                assertFalse("Card ($col, $idx) should be face-down", state.tableau[col][idx].faceUp)
            }
            assertTrue("Top card in column $col should be face-up", state.tableau[col].last().faceUp)
        }

        // Remaining 24 cards in stock, empty waste and foundations
        assertEquals(24, state.stock.size)
        assertTrue(state.waste.isEmpty())
        assertEquals(4, state.foundations.size)
        assertTrue(state.foundations.all { it.isEmpty() })

        // Total unique cards = 52
        val allCards = buildList {
            addAll(state.stock)
            addAll(state.waste)
            state.foundations.forEach { addAll(it) }
            state.tableau.forEach { col -> col.forEach { add(it.card) } }
        }
        assertEquals(52, allCards.size)
        assertEquals(52, allCards.toSet().size)
    }

    @Test
    fun difficultyConfigsMatchBlueprint() {
        val easy = SolitaireConfig.forDifficulty(DifficultyTier.EASY)
        assertEquals(DrawMode.DRAW_1, easy.drawMode)
        assertNull(easy.maxStockPasses)

        val medium = SolitaireConfig.forDifficulty(DifficultyTier.MEDIUM)
        assertEquals(DrawMode.DRAW_1, medium.drawMode)
        assertNull(medium.maxStockPasses)

        val hard = SolitaireConfig.forDifficulty(DifficultyTier.HARD)
        assertEquals(DrawMode.DRAW_3, hard.drawMode)
        assertNull(hard.maxStockPasses)

        val extraHard = SolitaireConfig.forDifficulty(DifficultyTier.EXTRA_HARD)
        assertEquals(DrawMode.DRAW_3, extraHard.drawMode)
        assertEquals(3, extraHard.maxStockPasses)
    }

    @Test
    fun drawFromStockAndUndoWorkForDraw1() {
        val engine = SolitaireEngine(DifficultyTier.EASY, seed = 42L)
        assertEquals(24, engine.state().stock.size)
        assertTrue(engine.drawFromStock())
        assertEquals(23, engine.state().stock.size)
        assertEquals(1, engine.state().waste.size)
        assertEquals(1, engine.state().moves)

        assertTrue(engine.undo())
        assertEquals(24, engine.state().stock.size)
        assertTrue(engine.state().waste.isEmpty())
        assertEquals(0, engine.state().moves)
    }

    @Test
    fun extraHardVegasEnforcesMaxThreePasses() {
        val engine = SolitaireEngine(DifficultyTier.EXTRA_HARD, seed = 99L)
        // Pass 1: 24 cards in Draw-3 = 8 draws
        repeat(8) { assertTrue(engine.drawFromStock()) }
        assertTrue(engine.state().stock.isEmpty())
        assertEquals(24, engine.state().waste.size)

        // Recycle 1 -> Pass 2
        assertTrue(engine.drawFromStock())
        assertEquals(1, engine.state().stockRecyclesUsed)
        repeat(8) { assertTrue(engine.drawFromStock()) }

        // Recycle 2 -> Pass 3
        assertTrue(engine.drawFromStock())
        assertEquals(2, engine.state().stockRecyclesUsed)
        repeat(8) { assertTrue(engine.drawFromStock()) }

        // Recycle 3 must be rejected (max 3 passes used)
        assertFalse(engine.drawFromStock())
        assertTrue(engine.state().stockExhausted)
        assertEquals(2, engine.state().stockRecyclesUsed)
        assertEquals(1, engine.state().passesRemaining)
    }

    @Test
    fun hardDraw3AllowsUnlimitedRecycles() {
        val engine = SolitaireEngine(DifficultyTier.HARD, seed = 123L)
        repeat(4) {
            while (engine.state().stock.isNotEmpty()) {
                assertTrue(engine.drawFromStock())
            }
            assertTrue(engine.drawFromStock()) // recycle
        }
        assertEquals(4, engine.state().stockRecyclesUsed)
        assertFalse(engine.state().stockExhausted)
    }

    @Test
    fun foundationAndTableauValidationRules() {
        val engine = SolitaireEngine(DifficultyTier.EASY, seed = 1L)
        assertTrue(engine.canPlaceOnFoundation(Card(Rank.ACE, Suit.SPADES), 0))
        assertFalse(engine.canPlaceOnFoundation(Card(Rank.TWO, Suit.SPADES), 0))

        // Empty or invalid alternating run must always be rejected
        assertFalse(engine.canPlaceOnTableau(emptyList(), 0))
        assertFalse(
            engine.canPlaceOnTableau(
                listOf(Card(Rank.KING, Suit.HEARTS), Card(Rank.QUEEN, Suit.DIAMONDS)),
                0
            )
        )
    }

    @Test
    fun findHintAlwaysReturnsActionOnFreshDeal() {
        val engine = SolitaireEngine(DifficultyTier.MEDIUM, seed = 2026L)
        val hint = engine.findHint()
        assertNotNull(hint)
    }
}
