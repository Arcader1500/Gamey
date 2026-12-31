package com.gamey.offline.games.spatial.watersort

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaterSortEngineTest {
    @Test
    fun generatedBoardHasExactColorCounts() {
        val engine = WaterSortEngine(DifficultyTier.MEDIUM, seed = 42L)
        assertEquals(engine.config.colorCount + engine.config.emptyTubes, engine.tubeCount)
        val allLayers = engine.getTubes().flatten()
        assertEquals(engine.config.colorCount * engine.capacity, allLayers.size)
        for (color in 0 until engine.config.colorCount) {
            assertEquals(engine.capacity, allLayers.count { it == color })
        }
        assertFalse(engine.isSolved)
    }

    @Test
    fun pourAndUndoRestoreState() {
        val engine = WaterSortEngine(DifficultyTier.EASY, seed = 7L)
        val initial = engine.getTubes()
        var poured = false
        for (from in 0 until engine.tubeCount) {
            for (to in 0 until engine.tubeCount) {
                if (engine.canPour(from, to)) {
                    assertTrue(engine.pour(from, to) > 0)
                    poured = true
                    break
                }
            }
            if (poured) break
        }
        assertTrue(poured)
        assertEquals(1, engine.moves)
        assertTrue(engine.undo())
        assertEquals(0, engine.moves)
        assertEquals(initial, engine.getTubes())
    }

    @Test
    fun extraTubeCanOnlyBeAddedOnce() {
        val engine = WaterSortEngine(DifficultyTier.EASY, seed = 1L)
        val count = engine.tubeCount
        assertTrue(engine.addExtraTube())
        assertEquals(count + 1, engine.tubeCount)
        assertFalse(engine.addExtraTube())
    }
}
