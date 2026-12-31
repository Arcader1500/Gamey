package com.gamey.offline.games.logic.minesweeper

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MinesweeperEngineTest {
    @Test
    fun firstClickIsAlwaysSafeOnAllTiers() {
        for (tier in listOf(
            DifficultyTier.EASY,
            DifficultyTier.MEDIUM,
            DifficultyTier.HARD,
            DifficultyTier.EXTRA_HARD
        )) {
            val engine = MinesweeperEngine(tier, seed = 42L)
            assertTrue(engine.reveal(engine.rows / 2, engine.cols / 2))
            assertTrue(engine.minesPlaced)
            assertFalse(engine.cellAt(engine.rows / 2, engine.cols / 2).isMine)
            assertTrue(engine.status == MinesweeperStatus.PLAYING || engine.status == MinesweeperStatus.WON)
            assertEquals(engine.mineCount, engine.board().count { _, c -> c.isMine })
        }
    }

    @Test
    fun toggleFlagAndPreventRevealOnFlaggedCell() {
        val engine = MinesweeperEngine(DifficultyTier.EASY, seed = 1L)
        assertTrue(engine.toggleFlag(0, 0))
        assertEquals(1, engine.flagsPlaced)
        assertFalse(engine.reveal(0, 0))
        assertTrue(engine.toggleFlag(0, 0))
        assertEquals(0, engine.flagsPlaced)
    }

    @Test
    fun revealAllSafeCellsWinsGame() {
        val engine = MinesweeperEngine(DifficultyTier.EASY, seed = 7L)
        assertTrue(engine.reveal(3, 3))
        for (pos in engine.board().allPositions()) {
            val cell = engine.cellAt(pos.row, pos.col)
            if (!cell.isMine && !cell.isRevealed) {
                engine.reveal(pos.row, pos.col)
            }
        }
        assertEquals(MinesweeperStatus.WON, engine.status)
        assertTrue(engine.calculateScore(30) > 0L)
    }

    @Test
    fun hittingMineLosesGame() {
        val engine = MinesweeperEngine(DifficultyTier.EASY, seed = 99L)
        engine.reveal(0, 0)
        val minePos = engine.board().find { _, c -> c.isMine }
        assertNotNull(minePos)
        engine.reveal(minePos!!.row, minePos.col)
        assertEquals(MinesweeperStatus.LOST, engine.status)
    }
}
