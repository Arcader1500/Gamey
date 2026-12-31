package com.gamey.offline.games.spatial.escape

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EscapeEngineTest {

    @Test
    fun allBuiltInLevelsHaveValidLayoutsAndAreSolvable() {
        for (tier in DifficultyTier.entries) {
            val levels = EscapeEngine.levelsFor(tier)
            assertTrue("Expected multiple levels for $tier", levels.size >= 3)
            for (level in levels) {
                assertTrue(
                    "Level '${level.name}' ($tier) has invalid layout",
                    EscapeEngine.hasValidLayout(level.blocks)
                )
                val minMoves = EscapeEngine.solveMinMoves(level.blocks)
                assertNotNull("Level '${level.name}' ($tier) must be solvable", minMoves)
                assertEquals(
                    "Optimal move count mismatch for '${level.name}' ($tier)",
                    level.optimalMoves,
                    minMoves
                )
            }
        }
    }

    @Test
    fun allowedRangeClampsAgainstWallsAndOtherBlocks() {
        val engine = EscapeEngine(DifficultyTier.EASY, initialLevelIndex = 0)
        // Level 0: target (id=0) at (2, 0..1), blocker v(5) at (2..3, 2)
        assertEquals(0..0, engine.allowedRange(0))

        // Vertical block v(5) at rows 2..3, col 2 has rows 0, 1, 4, 5 clear in col 2
        val range5 = engine.allowedRange(5)
        assertEquals(0..4, range5)
    }

    @Test
    fun moveBlockUpdatesStateAndSupportsUndo() {
        val engine = EscapeEngine(DifficultyTier.EASY, initialLevelIndex = 0)
        assertEquals(0, engine.moves)
        assertFalse(engine.canUndo)

        // Slide v(5) down out of row 2
        assertTrue(engine.moveBlock(5, 3))
        assertEquals(1, engine.moves)
        assertTrue(engine.canUndo)
        assertEquals(3, engine.blocks.first { it.id == 5 }.row)

        // Invalid move (blocked or out of range) should fail
        assertFalse(engine.moveBlock(5, 3)) // same position
        assertFalse(engine.moveBlock(5, 99)) // out of range
        assertEquals(1, engine.moves)

        // Undo reverts v(5) back to row 2
        assertTrue(engine.undo())
        assertEquals(0, engine.moves)
        assertFalse(engine.canUndo)
        assertEquals(2, engine.blocks.first { it.id == 5 }.row)
    }

    @Test
    fun targetReachingRightEdgeMarksPuzzleSolved() {
        val engine = EscapeEngine(DifficultyTier.EASY, initialLevelIndex = 2)
        // Level 2 ("Gatehouse") has target at (2, 1..2), v(6) at (2..3, 4), v(5) at (3..4, 3), v(1) at (0..2, 5)
        assertFalse(engine.isSolved)
        assertTrue(engine.moveBlock(6, 3)) // drop v(6) out of row 2 -> (3..4, 4)
        assertTrue(engine.moveBlock(1, 3)) // drop v(1) out of row 2 -> (3..5, 5)
        assertTrue(engine.moveBlock(0, 4)) // slide target to exit gate!
        assertTrue(engine.isSolved)
    }

    @Test
    fun nextLevelCyclesAndResetsMoves() {
        val engine = EscapeEngine(DifficultyTier.EASY, initialLevelIndex = 0)
        assertTrue(engine.moveBlock(5, 3))
        assertEquals(1, engine.moves)

        val count = engine.levelCount
        engine.nextLevel()
        assertEquals(1 % count, engine.currentLevelIndex)
        assertEquals(0, engine.moves)
        assertFalse(engine.canUndo)

        engine.loadLevel(count - 1)
        engine.nextLevel()
        assertEquals(0, engine.currentLevelIndex)
    }
}
