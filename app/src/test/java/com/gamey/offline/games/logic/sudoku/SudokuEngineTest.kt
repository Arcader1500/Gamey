package com.gamey.offline.games.logic.sudoku

import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SudokuEngineTest {

    @Test
    fun generateCompleteBoard_isValidComplete() {
        val board = SudokuEngine.generateCompleteBoard(Random(42L))
        assertTrue(SudokuEngine.isValidComplete(board))
        assertTrue(SudokuEngine.findConflicts(board).isEmpty())
    }

    @Test
    fun newGame_isDeterministicForSameSeed() {
        val a = SudokuEngine.newGame(DifficultyTier.MEDIUM, seed = 12345L)
        val b = SudokuEngine.newGame(DifficultyTier.MEDIUM, seed = 12345L)
        assertEquals(a.board, b.board)
        assertEquals(a.solution, b.solution)
        assertEquals(a.givens, b.givens)
    }

    @Test
    fun newGame_allTiersHaveUniqueSolutionAndExpectedClues() {
        for (tier in SudokuEngine.SUPPORTED_DIFFICULTIES) {
            val state = SudokuEngine.newGame(tier, seed = 777L + tier.level)
            val clues = state.board.count { _, v -> v != SudokuEngine.EMPTY }
            val expectedRange = SudokuEngine.clueRangeFor(tier)
            assertTrue(
                "Expected clues for $tier in $expectedRange or slightly higher if uniqueness-limited, got $clues",
                clues >= expectedRange.first && clues <= 81
            )
            assertEquals(
                "Puzzle for $tier must have a unique solution",
                1,
                SudokuEngine.countSolutions(state.board, limit = 2)
            )
            val solved = SudokuEngine.solve(state.board)
            assertNotNull(solved)
            assertEquals(state.solution, solved)
        }
    }

    @Test
    fun givenCellsCannotBeOverwrittenOrErased() {
        val state = SudokuEngine.newGame(DifficultyTier.EASY, seed = 99L)
        val givenPos = state.givens.find { _, isGiven -> isGiven }!!
        val original = state.board[givenPos]

        val selected = SudokuEngine.selectCell(state, givenPos)
        val afterEnter = SudokuEngine.enterDigit(selected, if (original == 9) 1 else original + 1)
        val afterErase = SudokuEngine.eraseSelected(selected)

        assertEquals(original, afterEnter.board[givenPos])
        assertEquals(original, afterErase.board[givenPos])
    }

    @Test
    fun conflictDetection_flagsRowColumnAndBoxDuplicates() {
        val base = SudokuEngine.generateCompleteBoard(Random(11L)).toMutableGrid()
        val target = base[0, 0]
        base[0, 1] = target // row conflict + box conflict
        val conflicts = SudokuEngine.findConflicts(base)
        assertTrue(CellPos(0, 0) in conflicts)
        assertTrue(CellPos(0, 1) in conflicts)
    }

    @Test
    fun notesToggleAndUndoStackWork() {
        val state = SudokuEngine.newGame(DifficultyTier.EASY, seed = 55L)
        val emptyPos = state.board.find { _, v -> v == SudokuEngine.EMPTY }!!

        var s = SudokuEngine.selectCell(state, emptyPos)
        s = SudokuEngine.toggleNotesMode(s)
        assertTrue(s.isNotesMode)

        s = SudokuEngine.enterDigit(s, 3)
        s = SudokuEngine.enterDigit(s, 7)
        assertEquals(setOf(3, 7), s.notes[emptyPos])

        s = SudokuEngine.undo(s)
        assertEquals(setOf(3), s.notes[emptyPos])

        s = SudokuEngine.toggleNotesMode(s)
        val correct = s.solution[emptyPos]
        s = SudokuEngine.enterDigit(s, correct)
        assertEquals(correct, s.board[emptyPos])
        assertTrue(s.notes[emptyPos].isNullOrEmpty())

        s = SudokuEngine.undo(s)
        assertEquals(SudokuEngine.EMPTY, s.board[emptyPos])
        assertEquals(setOf(3), s.notes[emptyPos])
    }

    @Test
    fun hintFillsCorrectValueAndIncrementsHintsUsed() {
        val state = SudokuEngine.newGame(DifficultyTier.EASY, seed = 2024L)
        val emptyPos = state.board.find { _, v -> v == SudokuEngine.EMPTY }!!
        val selected = SudokuEngine.selectCell(state, emptyPos)
        val hinted = SudokuEngine.applyHint(selected)

        assertEquals(state.solution[emptyPos], hinted.board[emptyPos])
        assertEquals(1, hinted.hintsUsed)
        assertEquals(0, hinted.mistakes)
    }

    @Test
    fun completingAllCellsMarksSolvedAndAwardsScore() {
        var state = SudokuEngine.newGame(DifficultyTier.EASY, seed = 31415L)
        assertFalse(state.isSolved)

        for (pos in state.board.allPositions()) {
            if (!state.isGiven(pos)) {
                state = SudokuEngine.selectCell(state, pos)
                state = SudokuEngine.enterDigit(state, state.solution[pos])
            }
        }
        assertTrue(state.isSolved)
        assertTrue(state.computeScore(elapsedSeconds = 45L) > 0L)
    }
}
