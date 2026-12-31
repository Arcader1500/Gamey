package com.gamey.offline.games.word.wordfinder

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordFinderEngineTest {

    @Test
    fun configsScaleWithDifficulty() {
        val easy = WordFinderEngine.configFor(DifficultyTier.EASY)
        val medium = WordFinderEngine.configFor(DifficultyTier.MEDIUM)
        val hard = WordFinderEngine.configFor(DifficultyTier.HARD)
        val extraHard = WordFinderEngine.configFor(DifficultyTier.EXTRA_HARD)

        assertEquals(8, easy.gridSize)
        assertEquals(6, easy.wordCount)
        assertEquals(2, easy.directions.size)

        assertEquals(10, medium.gridSize)
        assertEquals(8, medium.wordCount)
        assertEquals(4, medium.directions.size)

        assertEquals(11, hard.gridSize)
        assertEquals(10, hard.wordCount)
        assertEquals(6, hard.directions.size)

        assertEquals(12, extraHard.gridSize)
        assertEquals(12, extraHard.wordCount)
        assertEquals(8, extraHard.directions.size)
    }

    @Test
    fun everyTargetWordExistsAtRecordedPathAcrossDifficultiesAndSeeds() {
        val difficulties = listOf(
            DifficultyTier.EASY,
            DifficultyTier.MEDIUM,
            DifficultyTier.HARD,
            DifficultyTier.EXTRA_HARD
        )

        for (difficulty in difficulties) {
            for (seed in 1L..5L) {
                val theme = WordTheme.entries[(seed.toInt() + difficulty.level) % WordTheme.entries.size]
                val engine = WordFinderEngine(difficulty, seed = seed, preferredTheme = theme)

                assertEquals(engine.config.gridSize, engine.grid.size)
                assertTrue(engine.grid.all { row ->
                    row.size == engine.config.gridSize && row.all { it in 'A'..'Z' }
                })
                assertEquals(engine.config.wordCount, engine.targetWords.size)

                for (word in engine.targetWords) {
                    val placement = engine.placements[word]
                    assertNotNull("Missing placement for $word", placement)
                    val cells = placement!!.cells
                    assertEquals(word.length, cells.size)
                    assertTrue(WordFinderEngine.isStraightLine(cells))

                    val spelled = buildString {
                        cells.forEach { append(engine.letterAt(it)) }
                    }
                    assertEquals("Path letters mismatch for $word", word, spelled)
                }
            }
        }
    }

    @Test
    fun snappedPathFollowsStraightLinesAndClampsToBounds() {
        // Horizontal
        assertEquals(
            listOf(WordCell(2, 1), WordCell(2, 2), WordCell(2, 3), WordCell(2, 4)),
            WordFinderEngine.computeSnappedPath(WordCell(2, 1), WordCell(2, 4), 8)
        )
        // Near-horizontal snaps to horizontal
        assertEquals(
            listOf(WordCell(2, 1), WordCell(2, 2), WordCell(2, 3), WordCell(2, 4)),
            WordFinderEngine.computeSnappedPath(WordCell(2, 1), WordCell(3, 4), 8)
        )
        // Vertical reverse
        assertEquals(
            listOf(WordCell(5, 3), WordCell(4, 3), WordCell(3, 3)),
            WordFinderEngine.computeSnappedPath(WordCell(5, 3), WordCell(3, 3), 8)
        )
        // Diagonal down-right
        assertEquals(
            listOf(WordCell(1, 1), WordCell(2, 2), WordCell(3, 3)),
            WordFinderEngine.computeSnappedPath(WordCell(1, 1), WordCell(3, 3), 8)
        )
        // Out of bounds end clamps safely
        val clamped = WordFinderEngine.computeSnappedPath(WordCell(6, 6), WordCell(10, 10), 8)
        assertTrue(clamped.all { it.row in 0 until 8 && it.col in 0 until 8 })
        assertTrue(WordFinderEngine.isStraightLine(clamped))
    }

    @Test
    fun submitSelectionMatchesForwardAndBackwardAndCompletesPuzzle() {
        val engine = WordFinderEngine(DifficultyTier.EASY, seed = 42L, preferredTheme = WordTheme.SPACE)
        val firstWord = engine.targetWords.first()
        val firstPath = engine.placements.getValue(firstWord).cells

        // Forward match
        assertEquals(firstWord, engine.submitSelection(firstPath))
        assertTrue(firstWord in engine.foundWords)
        assertTrue(engine.score > 0L)

        // Duplicate selection rejected
        assertNull(engine.submitSelection(firstPath))

        // Backward match works for second word
        val secondWord = engine.targetWords[1]
        val secondPathReversed = engine.placements.getValue(secondWord).cells.reversed()
        assertEquals(secondWord, engine.submitSelection(secondPathReversed))
        assertTrue(secondWord in engine.foundWords)

        // Complete all remaining words
        for (word in engine.targetWords.drop(2)) {
            val matched = engine.submitSelection(engine.placements.getValue(word).cells)
            assertEquals(word, matched)
        }
        assertTrue(engine.isComplete)
        assertNull(engine.requestHint())
    }

    @Test
    fun hintPointsToFirstCellOfUnfoundWordAndClearsWhenFound() {
        val engine = WordFinderEngine(DifficultyTier.MEDIUM, seed = 7L, preferredTheme = WordTheme.OCEAN)
        val hintCell = engine.requestHint()
        assertNotNull(hintCell)
        assertEquals(1, engine.hintsUsed)

        val hinted = engine.hintedWord
        assertNotNull(hinted)
        assertEquals(engine.placements.getValue(hinted!!).cells.first(), hintCell)

        engine.submitSelection(engine.placements.getValue(hinted).cells)
        assertNull(engine.hintCell)
        assertNull(engine.hintedWord)

        engine.restart(newSeed = 99L, newTheme = WordTheme.MUSIC)
        assertFalse(engine.isComplete)
        assertEquals(0, engine.foundWords.size)
        assertEquals(0, engine.hintsUsed)
        assertEquals(0L, engine.score)
        assertEquals(WordTheme.MUSIC, engine.theme)
    }
}
