package com.gamey.offline.games.logic.pointers

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PointersEngineTest {

    @Test
    fun generatedBoardsAreAlwaysSolvableAcrossAllDifficulties() {
        for (tier in DifficultyTier.entries) {
            val size = PointersEngine.gridSizeFor(tier)
            for (seed in 1..25) {
                val board = PointersEngine.generateSolvableBoard(size, Random(seed))
                assertTrue(
                    "Generated board for $tier (seed=$seed) must be solvable",
                    PointersEngine.isSolvableBoard(board)
                )
            }
        }
    }

    @Test
    fun greedyPlayClearsGeneratedBoardCompletely() {
        val engine = PointersEngine(DifficultyTier.MEDIUM, Random(42))
        val initialCount = engine.totalTiles
        assertTrue(initialCount > 0)
        assertFalse(engine.isSolved)

        var steps = 0
        while (!engine.isSolved && steps < initialCount + 5) {
            val hint = engine.findHint()
            assertNotNull("Expected an unblocked tile while unsolved", hint)
            val res = engine.tap(hint!!.first, hint.second)
            assertTrue(res is MoveResult.Cleared)
            steps++
        }

        assertTrue(engine.isSolved)
        assertEquals(0, engine.remainingCount)
        assertEquals(initialCount, engine.moves)
        assertEquals(0, engine.mistakes)
    }

    @Test
    fun blockedTileDoesNotClearAndIncrementsMistakes() {
        val engine = PointersEngine(DifficultyTier.EASY, Random(1))
        val board = Array(4) { arrayOfNulls<Direction>(4) }
        // (1, 1) points RIGHT into (1, 2) which points UP (clear)
        board[1][1] = Direction.RIGHT
        board[1][2] = Direction.UP
        engine.loadBoard(board)

        val blocked = engine.tap(1, 1)
        assertTrue(blocked is MoveResult.Blocked)
        val b = blocked as MoveResult.Blocked
        assertEquals(1, b.blockerRow)
        assertEquals(2, b.blockerCol)
        assertEquals(1, engine.mistakes)
        assertEquals(0, engine.moves)
        assertEquals(2, engine.remainingCount)

        // Clearing blocker unblocks (1, 1)
        val firstClear = engine.tap(1, 2)
        assertTrue(firstClear is MoveResult.Cleared)
        assertTrue(engine.isClear(1, 1))

        val secondClear = engine.tap(1, 1)
        assertTrue(secondClear is MoveResult.Cleared)
        assertTrue(engine.isSolved)
    }

    @Test
    fun undoRestoresClearedTileAndDecrementsMoves() {
        val engine = PointersEngine(DifficultyTier.EASY, Random(7))
        val board = Array(4) { arrayOfNulls<Direction>(4) }
        board[0][0] = Direction.UP
        board[3][3] = Direction.DOWN
        engine.loadBoard(board)

        assertTrue(engine.tap(0, 0) is MoveResult.Cleared)
        assertNull(engine.cellAt(0, 0))
        assertEquals(1, engine.moves)
        assertEquals(1, engine.remainingCount)
        assertTrue(engine.canUndo)

        assertTrue(engine.undo())
        assertEquals(Direction.UP, engine.cellAt(0, 0))
        assertEquals(0, engine.moves)
        assertEquals(2, engine.remainingCount)
        assertFalse(engine.canUndo)
    }

    @Test
    fun deadlockBoardDetectedAsUnsolvable() {
        val board = Array(4) { arrayOfNulls<Direction>(4) }
        // 2x2 cycle: RIGHT -> DOWN -> LEFT -> UP
        board[1][1] = Direction.RIGHT
        board[1][2] = Direction.DOWN
        board[2][2] = Direction.LEFT
        board[2][1] = Direction.UP

        assertFalse(PointersEngine.isSolvableBoard(board))
    }

    @Test
    fun restartSamePuzzleRestoresInitialState() {
        val engine = PointersEngine(DifficultyTier.EASY, Random(99))
        val before = engine.snapshot()
        val hint = engine.findHint()!!
        assertTrue(engine.tap(hint.first, hint.second) is MoveResult.Cleared)
        assertTrue(engine.moves == 1)

        engine.restartSamePuzzle()
        val after = engine.snapshot()
        assertEquals(0, engine.moves)
        assertEquals(0, engine.mistakes)
        assertEquals(engine.totalTiles, engine.remainingCount)
        for (r in 0 until engine.size) {
            for (c in 0 until engine.size) {
                assertEquals(before[r][c], after[r][c])
            }
        }
    }
}
