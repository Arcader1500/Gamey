package com.gamey.offline.games.spatial.mazepaint

import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MazePaintEngineTest {
    @Test
    fun generatedMazeStartsWithOnePaintedTileAndValidFloors() {
        for (tier in listOf(
            DifficultyTier.EASY,
            DifficultyTier.MEDIUM,
            DifficultyTier.HARD,
            DifficultyTier.EXTRA_HARD
        )) {
            val engine = MazePaintEngine(tier, seed = 17L)
            assertTrue(engine.totalFloorTiles >= 4)
            assertEquals(1, engine.paintedTiles)
            assertFalse(engine.isSolved)
        }
    }

    @Test
    fun slideAndUndoWorkCorrectly() {
        val engine = MazePaintEngine(DifficultyTier.EASY, seed = 17L)
        val start = engine.playerPos
        val validDir = GridDirection.CARDINAL.first { engine.slide(it) }
        assertTrue(engine.playerPos != start)
        assertTrue(engine.paintedTiles > 1)
        assertEquals(1, engine.moves)
        assertTrue(engine.undo())
        assertEquals(start, engine.playerPos)
        assertEquals(1, engine.paintedTiles)
        assertEquals(0, engine.moves)
        assertFalse(validDir.isDiagonal)
    }
}
