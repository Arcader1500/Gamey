package com.gamey.offline.games.falling.tetris

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TetrisEngineTest {

    @Test
    fun sevenBagProducesAllSevenPiecesWithoutRepeats() {
        val engine = TetrisEngine(DifficultyTier.EASY, Random(123))
        val seen = mutableSetOf<TetrominoType>()
        repeat(7) {
            seen.add(engine.activePiece.type)
            engine.hardDrop()
        }
        assertEquals(7, seen.size)
        assertEquals(TetrominoType.entries.toSet(), seen)
    }

    @Test
    fun ghostRowIsLowestValidPlacement() {
        val engine = TetrisEngine(DifficultyTier.EASY, Random(1))
        engine.setActivePieceForTest(TetrominoType.O, row = 0, col = 3, rotation = 0)
        // O piece occupies rows 0..1 relative to origin, so on an empty board ghostRow == 18.
        assertEquals(TetrisEngine.ROWS - 2, engine.ghostRow())
    }

    @Test
    fun wallKickAllowsRotationNearRightWall() {
        val engine = TetrisEngine(DifficultyTier.EASY, Random(2))
        engine.setActivePieceForTest(TetrominoType.I, row = 5, col = 7, rotation = 1)
        // Vertical I piece at col 9; rotating to horizontal should kick left to stay inside board.
        assertTrue(engine.rotateCW())
        assertTrue(engine.activeCells().all { it.col in 0 until TetrisEngine.COLS })
    }

    @Test
    fun holdPieceSwapsOncePerDrop() {
        val engine = TetrisEngine(DifficultyTier.MEDIUM, Random(4))
        val firstType = engine.activePiece.type
        assertNull(engine.holdType)

        assertTrue(engine.holdPiece())
        assertEquals(firstType, engine.holdType)
        assertFalse(engine.canHold)
        assertFalse(engine.holdPiece())

        // After locking a drop, hold should become available again.
        engine.hardDrop()
        assertTrue(engine.canHold)
    }

    @Test
    fun hardDropScoresBonusPointsAndLocksPiece() {
        val engine = TetrisEngine(DifficultyTier.EASY, Random(5))
        engine.setActivePieceForTest(TetrominoType.O, row = 0, col = 3, rotation = 0)
        val distance = engine.hardDrop()
        assertEquals(18, distance)
        assertEquals(36L, engine.score)
        assertEquals(1, engine.hardDropNonce)
    }

    @Test
    fun completingFullRowClearsLineAndIncrementsScore() {
        val engine = TetrisEngine(DifficultyTier.EASY, Random(6))
        val bottomRow = TetrisEngine.ROWS - 1
        // Fill bottom row except columns 4 and 5, then drop an O piece into cols 4..5.
        for (c in 0 until TetrisEngine.COLS) {
            if (c != 4 && c != 5) {
                engine.setCellForTest(bottomRow, c, TetrominoType.J)
            }
        }
        engine.setActivePieceForTest(TetrominoType.O, row = 0, col = 3, rotation = 0)
        engine.hardDrop()

        assertEquals(1, engine.linesCleared)
        assertEquals("Single", engine.lastClearLabel)
        assertTrue(engine.score >= 100L)
        assertTrue((0 until TetrisEngine.COLS).any { engine.cellAt(bottomRow, it) == null })
    }

    @Test
    fun difficultyScalesStartingLevelAndDropSpeed() {
        val easy = TetrisEngine(DifficultyTier.EASY, Random(1))
        val hard = TetrisEngine(DifficultyTier.EXTRA_HARD, Random(1))
        assertTrue(hard.startingLevel > easy.startingLevel)
        assertTrue(hard.dropIntervalMs() < easy.dropIntervalMs())
    }

    @Test
    fun pauseStopsGravityUntilResumed() {
        val engine = TetrisEngine(DifficultyTier.EASY, Random(7))
        val startRow = engine.activePiece.row
        engine.pause()
        engine.step(5000L)
        assertEquals(startRow, engine.activePiece.row)

        engine.resume()
        engine.step(engine.dropIntervalMs() + 10L)
        assertTrue(engine.activePiece.row > startRow)
    }

    @Test
    fun resetRestoresFreshStateAndKeepsBestScore() {
        val engine = TetrisEngine(DifficultyTier.EASY, Random(8))
        engine.hardDrop()
        val prevScore = engine.score
        assertTrue(prevScore > 0L)

        engine.reset(keepBest = true)
        assertEquals(0L, engine.score)
        assertEquals(prevScore, engine.bestScore)
        assertEquals(0, engine.linesCleared)
        assertFalse(engine.isGameOver)
        assertNotNull(engine.nextType)
    }
}
