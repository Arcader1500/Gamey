package com.gamey.offline.games.falling.numbermerge

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberMergeEngineTest {
    @Test
    fun generatedBoardHasAtLeastOneLegalMerge() {
        for (tier in listOf(
            DifficultyTier.EASY,
            DifficultyTier.MEDIUM,
            DifficultyTier.HARD,
            DifficultyTier.EXTRA_HARD
        )) {
            val engine = NumberMergeEngine(tier, seed = 21L)
            assertTrue(engine.hasLegalMoves())
        }
    }

    @Test
    fun tappingMergeableGroupIncreasesScoreAndSupportsUndo() {
        val engine = NumberMergeEngine(DifficultyTier.EASY, seed = 21L)
        val mergePos = engine.board().find { pos, _ -> engine.groupAt(pos.row, pos.col).size >= 2 }!!
        val before = engine.board()
        assertTrue(engine.tapMerge(mergePos.row, mergePos.col))
        assertTrue(engine.score > 0L)
        assertEquals(1, engine.moves)
        assertTrue(engine.undo())
        assertEquals(0L, engine.score)
        assertEquals(before, engine.board())
    }
}
