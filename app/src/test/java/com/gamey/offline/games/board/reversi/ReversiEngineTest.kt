package com.gamey.offline.games.board.reversi

import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReversiEngineTest {
    @Test
    fun initialBoardHasFourStandardValidMoves() {
        val state = ReversiState()
        assertEquals(2, state.blackCount)
        assertEquals(2, state.whiteCount)
        val moves = state.legalMoves().toSet()
        assertEquals(
            setOf(CellPos(2, 3), CellPos(3, 2), CellPos(4, 5), CellPos(5, 4)),
            moves
        )
    }

    @Test
    fun applyingMoveFlipsTrappedDiscAndSwitchesPlayer() {
        val state = ReversiState()
        val next = state.applyMove(CellPos(2, 3))
        assertEquals(4, next.blackCount)
        assertEquals(1, next.whiteCount)
        assertEquals(ReversiState.WHITE, next.currentPlayer)
    }

    @Test
    fun botAlwaysReturnsLegalMove() {
        val state = ReversiState().applyMove(CellPos(2, 3))
        val move = ReversiBot.chooseMove(state, DifficultyTier.HARD, seed = 42L)
        assertNotNull(move)
        assertTrue(move in state.legalMoves())
    }
}
