package com.gamey.offline.games.board.fourinarow

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FourInARowEngineTest {
    @Test
    fun detectsVerticalWin() {
        var state = FourInARowState()
        repeat(3) {
            state = state.applyMove(0) // P1
            state = state.applyMove(1) // P2
        }
        state = state.applyMove(0) // P1 wins
        assertTrue(state.isTerminal)
        assertEquals(FourInARowState.PLAYER_1, state.winner)
        assertEquals(4, state.winningLine?.size)
    }

    @Test
    fun hardBotBlocksImmediateThreat() {
        var state = FourInARowState()
        // P1 builds 3 in a row vertically in col 2
        state = state.applyMove(2) // P1
        state = state.applyMove(0) // P2
        state = state.applyMove(2) // P1
        state = state.applyMove(1) // P2
        state = state.applyMove(2) // P1 (threat at col 2)

        val botMove = FourInARowBot.chooseMove(state, DifficultyTier.EXTRA_HARD, seed = 1L)
        assertNotNull(botMove)
        assertEquals(2, botMove)
    }
}
