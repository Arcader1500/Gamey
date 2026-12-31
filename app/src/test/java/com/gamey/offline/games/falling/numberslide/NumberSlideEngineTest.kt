package com.gamey.offline.games.falling.numberslide

import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberSlideEngineTest {
    @Test
    fun resetSpawnsTwoTiles() {
        val engine = NumberSlideEngine(DifficultyTier.MEDIUM, seed = 1L)
        assertEquals(2, engine.board().count { _, v -> v > 0 })
    }

    @Test
    fun slideLeftMergesPairsOncePerRow() {
        val engine = NumberSlideEngine(DifficultyTier.MEDIUM, seed = 1L)
        engine.loadBoard(
            listOf(
                listOf(2, 2, 2, 2),
                listOf(4, 0, 4, 0),
                listOf(0, 0, 0, 0),
                listOf(0, 0, 0, 0)
            )
        )
        assertTrue(engine.slide(GridDirection.LEFT))
        val board = engine.board()
        assertEquals(4, board[0, 0])
        assertEquals(4, board[0, 1])
        assertEquals(8, board[1, 0])
        assertEquals(16L, engine.score)
        assertTrue(engine.undo())
        assertEquals(2, engine.board()[0, 0])
        assertEquals(0L, engine.score)
    }
}
