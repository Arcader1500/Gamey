package com.gamey.offline.games.logic.slidingpuzzle

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlidingPuzzleEngineTest {
    @Test
    fun generatedBoardsAreAlwaysSolvableAndNotPreSolved() {
        for (tier in listOf(
            DifficultyTier.EASY,
            DifficultyTier.MEDIUM,
            DifficultyTier.HARD,
            DifficultyTier.EXTRA_HARD
        )) {
            val engine = SlidingPuzzleEngine(tier, seed = 123L)
            assertFalse(engine.isSolved)
            assertTrue("Board should be solvable for $tier", SlidingPuzzleEngine.isSolvable(engine.board()))
        }
    }

    @Test
    fun slidingSameRowOrColumnMovesBlankAndIncrementsCounter() {
        val engine = SlidingPuzzleEngine(DifficultyTier.EASY, seed = 5L)
        val blank = engine.blankPos
        val targetCol = if (blank.col > 0) 0 else engine.size - 1
        assertTrue(engine.moveTile(blank.row, targetCol))
        assertEquals(1, engine.moves)
        assertEquals(blank.row, engine.blankPos.row)
        assertEquals(targetCol, engine.blankPos.col)
    }

    @Test
    fun diagonalTileMoveIsRejected() {
        val engine = SlidingPuzzleEngine(DifficultyTier.MEDIUM, seed = 10L)
        val blank = engine.blankPos
        val otherRow = if (blank.row > 0) blank.row - 1 else blank.row + 1
        val otherCol = if (blank.col > 0) blank.col - 1 else blank.col + 1
        assertFalse(engine.moveTile(otherRow, otherCol))
        assertEquals(0, engine.moves)
    }
}
