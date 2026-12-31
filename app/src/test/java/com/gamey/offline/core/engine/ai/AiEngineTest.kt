package com.gamey.offline.core.engine.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiEngineTest {

    /**
     * Minimal Nim game where players take 1 or 2 stones; taking the last stone wins.
     */
    private data class NimState(
        val stones: Int,
        override val currentPlayer: Int,
        val lastPlayer: Int? = null
    ) : TurnGameState<Int> {
        override val isTerminal: Boolean get() = stones == 0
        override val winner: Int? get() = if (isTerminal) lastPlayer else null

        override fun legalMoves(): List<Int> = when {
            stones >= 2 -> listOf(1, 2)
            stones == 1 -> listOf(1)
            else -> emptyList()
        }

        override fun applyMove(move: Int): TurnGameState<Int> =
            NimState(stones - move, 3 - currentPlayer, currentPlayer)

        override fun evaluateFor(player: Int): Double = when (winner) {
            player -> 10.0
            null -> 0.0
            else -> -10.0
        }

        override fun stateKey(): Any = "$stones:$currentPlayer"
    }

    /**
     * Simple stochastic game: pick a safe action (+3) or risky gamble (50% +10, 50% -2 => EV +4).
     */
    private data class DiceChoiceState(
        override val currentPlayer: Int = 1,
        override val isChanceNode: Boolean = false,
        override val isTerminal: Boolean = false,
        val value: Double = 0.0,
        val pendingGamble: Boolean = false
    ) : StochasticGameState<String> {
        override val winner: Int? get() = null

        override fun legalMoves(): List<String> =
            if (isTerminal || isChanceNode) emptyList() else listOf("SAFE", "GAMBLE")

        override fun applyMove(move: String): TurnGameState<String> = when (move) {
            "SAFE" -> DiceChoiceState(currentPlayer = 2, isTerminal = true, value = 3.0)
            "GAMBLE" -> DiceChoiceState(currentPlayer = 1, isChanceNode = true, pendingGamble = true)
            else -> this
        }

        override fun chanceOutcomes(): List<ChanceOutcome<String>> = if (pendingGamble) {
            listOf(
                ChanceOutcome(DiceChoiceState(currentPlayer = 2, isTerminal = true, value = 10.0), 0.5),
                ChanceOutcome(DiceChoiceState(currentPlayer = 2, isTerminal = true, value = -2.0), 0.5)
            )
        } else {
            emptyList()
        }

        override fun evaluateFor(player: Int): Double = if (player == 1) value else -value
    }

    @Test
    fun `minimax and alphaBeta agree on optimal move`() {
        val state = NimState(stones = 4, currentPlayer = 1)
        val minimax = MinimaxEngine()
        val alphaBeta = AlphaBetaEngine(maxDepth = 10, useTranspositionTable = true)

        assertEquals(1, minimax.findBestMove(state))
        assertEquals(1, alphaBeta.findBestMove(state))
        assertTrue(alphaBeta.lastNodesEvaluated <= minimax.lastNodesEvaluated)
    }

    @Test
    fun `epsilon greedy policy is deterministic with seed`() {
        val state = NimState(stones = 4, currentPlayer = 1)
        val alwaysOptimal = EpsilonGreedyPolicy(epsilon = 0.0, seed = 1L)
        assertEquals(1, alwaysOptimal.selectMove(state) { 1 })

        val p1 = EpsilonGreedyPolicy(epsilon = 0.5, seed = 1234L)
        val p2 = EpsilonGreedyPolicy(epsilon = 0.5, seed = 1234L)
        val seq1 = List(10) { p1.selectMove(state) { 1 } }
        val seq2 = List(10) { p2.selectMove(state) { 1 } }
        assertEquals(seq1, seq2)
    }

    @Test
    fun `expectiminimax picks higher expected value action`() {
        val engine = ExpectiminimaxEngine(maxDepth = 4)
        val best = engine.findBestMove(DiceChoiceState())
        assertNotNull(best)
        assertEquals("GAMBLE", best)
    }
}
