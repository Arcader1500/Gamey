package com.gamey.offline.games.board.tictactoe

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TicTacToeEngineTest {

    @Test
    fun initialState_hasNineLegalMovesAndNoWinner() {
        val state = TicTacToeState()
        assertEquals(9, state.legalMoves().size)
        assertFalse(state.isTerminal)
        assertNull(state.winner)
        assertNull(state.winningLine)
    }

    @Test
    fun detectsHorizontalVerticalAndDiagonalWins() {
        val horizontal = TicTacToeState(
            board = listOf(
                1, 1, 1,
                2, 2, 0,
                0, 0, 0
            ),
            currentPlayer = TicTacToeState.PLAYER_O
        )
        assertEquals(TicTacToeState.PLAYER_X, horizontal.winner)
        assertEquals(listOf(0, 1, 2), horizontal.winningLine)
        assertTrue(horizontal.isTerminal)

        val diagonal = TicTacToeState(
            board = listOf(
                2, 1, 0,
                1, 2, 1,
                0, 0, 2
            ),
            currentPlayer = TicTacToeState.PLAYER_X
        )
        assertEquals(TicTacToeState.PLAYER_O, diagonal.winner)
        assertEquals(listOf(0, 4, 8), diagonal.winningLine)
    }

    @Test
    fun detectsDrawCorrectly() {
        val draw = TicTacToeState(
            board = listOf(
                1, 2, 1,
                1, 2, 2,
                2, 1, 1
            ),
            currentPlayer = TicTacToeState.PLAYER_O
        )
        assertTrue(draw.isTerminal)
        assertTrue(draw.isDraw)
        assertNull(draw.winner)
        assertTrue(draw.legalMoves().isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun applyingMoveToOccupiedCellThrows() {
        val state = TicTacToeState().applyMove(4)
        state.applyMove(4)
    }

    @Test
    fun mediumBot_blocksImmediateOpponentWin() {
        // Human (X) threatens top row (0, 1 -> 2). Bot (O) must block at index 2.
        val state = TicTacToeState(
            board = listOf(
                1, 1, 0,
                0, 2, 0,
                0, 0, 0
            ),
            currentPlayer = TicTacToeState.PLAYER_O
        )
        val move = TicTacToeBot.chooseMove(state, DifficultyTier.MEDIUM, Random(123L))
        assertEquals(2, move)
    }

    @Test
    fun easyAndHardBots_alwaysReturnLegalMoves() {
        val state = TicTacToeState().applyMove(0).applyMove(4)
        for (tier in listOf(DifficultyTier.EASY, DifficultyTier.HARD)) {
            val move = TicTacToeBot.chooseMove(state, tier, Random(99L))
            assertNotNull(move)
            assertTrue(move in state.legalMoves())
        }
    }

    @Test
    fun extraHardBot_neverLosesAsSecondPlayer_exhaustive() {
        assertBotNeverLoses(
            state = TicTacToeState(),
            botPlayer = TicTacToeState.PLAYER_O
        )
    }

    @Test
    fun extraHardBot_neverLosesAsFirstPlayer_exhaustive() {
        assertBotNeverLoses(
            state = TicTacToeState(),
            botPlayer = TicTacToeState.PLAYER_X
        )
    }

    private fun assertBotNeverLoses(state: TicTacToeState, botPlayer: Int) {
        if (state.isTerminal) {
            val opponent = TicTacToeState.opponentOf(botPlayer)
            assertTrue(
                "EXTRA_HARD bot (player $botPlayer) lost on board ${state.board}!",
                state.winner != opponent
            )
            return
        }

        if (state.currentPlayer == botPlayer) {
            val botMove = TicTacToeBot.chooseMove(state, DifficultyTier.EXTRA_HARD, Random(0L))
            assertNotNull(botMove)
            assertBotNeverLoses(state.applyMove(botMove!!), botPlayer)
        } else {
            for (humanMove in state.legalMoves()) {
                assertBotNeverLoses(state.applyMove(humanMove), botPlayer)
            }
        }
    }
}
