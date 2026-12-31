package com.gamey.offline.games.logic.sudoku

import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.core.engine.grid.Grid
import com.gamey.offline.core.engine.grid.MutableGrid
import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

/**
 * Snapshot of a cell edit for the Sudoku undo stack.
 */
data class SudokuCellChange(
    val pos: CellPos,
    val previousValue: Int,
    val previousNotes: Set<Int>,
    val autoClearedNotes: Map<CellPos, Int> = emptyMap()
)

/**
 * Immutable game state for a 9x9 Sudoku puzzle.
 */
data class SudokuState(
    val difficulty: DifficultyTier,
    val board: Grid<Int>,
    val givens: Grid<Boolean>,
    val solution: Grid<Int>,
    val notes: Map<CellPos, Set<Int>> = emptyMap(),
    val selected: CellPos? = null,
    val conflicts: Set<CellPos> = emptySet(),
    val undoStack: List<SudokuCellChange> = emptyList(),
    val isNotesMode: Boolean = false,
    val hintsUsed: Int = 0,
    val mistakes: Int = 0,
    val isSolved: Boolean = false
) {
    fun digitCount(digit: Int): Int =
        board.count { _, value -> value == digit }

    fun remainingCells(): Int =
        board.count { _, value -> value == 0 }

    fun isGiven(pos: CellPos): Boolean =
        givens.isInBounds(pos) && givens[pos]

    fun computeScore(elapsedSeconds: Long): Long {
        if (!isSolved) return 0L
        val base = when (difficulty) {
            DifficultyTier.EASY -> 300L
            DifficultyTier.MEDIUM -> 600L
            DifficultyTier.HARD -> 1000L
            DifficultyTier.EXTRA_HARD -> 1500L
            DifficultyTier.ULTRA_HARD -> 2200L
        }
        val timeBonus = (600L - elapsedSeconds).coerceAtLeast(0L) * 2L
        val hintPenalty = hintsUsed * 120L
        val mistakePenalty = mistakes * 50L
        return (base + timeBonus - hintPenalty - mistakePenalty).coerceAtLeast(100L)
    }
}

/**
 * Pure-Kotlin Sudoku generator, backtracking solver, validator, and state reducer.
 * Built on [Grid] / [MutableGrid] / [CellPos] from core/engine/grid.
 */
object SudokuEngine {

    const val SIZE = 9
    const val BOX_SIZE = 3
    const val EMPTY = 0

    val SUPPORTED_DIFFICULTIES: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD,
        DifficultyTier.EXTRA_HARD,
        DifficultyTier.ULTRA_HARD
    )

    /**
     * Blueprint clue counts for each of the 5 Sudoku difficulty tiers.
     */
    fun clueRangeFor(tier: DifficultyTier): IntRange = when (tier) {
        DifficultyTier.EASY -> 38..45
        DifficultyTier.MEDIUM -> 32..37
        DifficultyTier.HARD -> 28..31
        DifficultyTier.EXTRA_HARD -> 24..27
        DifficultyTier.ULTRA_HARD -> 17..23
    }

    fun targetCluesFor(tier: DifficultyTier, random: Random = Random.Default): Int {
        val range = clueRangeFor(tier)
        return random.nextInt(range.first, range.last + 1)
    }

    /**
     * Generates a fresh solvable 9x9 Sudoku puzzle with a unique solution
     * scaled to [difficulty] using [seed] for deterministic reproducibility.
     */
    fun newGame(
        difficulty: DifficultyTier,
        seed: Long = Random.Default.nextLong()
    ): SudokuState {
        val random = Random(seed)
        val solution = generateCompleteBoard(random)
        val targetClues = targetCluesFor(difficulty, random)
        val puzzle = carveClues(solution, targetClues, random)
        val givens = puzzle.map { _, value -> value != EMPTY }
        return SudokuState(
            difficulty = difficulty,
            board = puzzle,
            givens = givens,
            solution = solution,
            conflicts = findConflicts(puzzle),
            isSolved = false
        )
    }

    /**
     * Generates a complete valid 9x9 Sudoku board via randomized backtracking DFS.
     */
    fun generateCompleteBoard(random: Random = Random.Default): Grid<Int> {
        val grid = MutableGrid.filled(SIZE, SIZE, EMPTY)
        // Seed the three diagonal 3x3 boxes independently for fast variety.
        for (box in 0 until SIZE step BOX_SIZE) {
            val digits = (1..9).shuffled(random)
            var idx = 0
            for (r in box until box + BOX_SIZE) {
                for (c in box until box + BOX_SIZE) {
                    grid[r, c] = digits[idx++]
                }
            }
        }
        solveInPlace(grid, random)
        return grid.toImmutableGrid()
    }

    /**
     * Solves [board] using backtracking. Returns a solved [Grid] or null if unsolvable.
     */
    fun solve(board: Grid<Int>): Grid<Int>? {
        val working = board.toMutableGrid()
        return if (solveInPlace(working, null)) working.toImmutableGrid() else null
    }

    /**
     * Counts solutions of [board] up to [limit] (typically 2 to check uniqueness).
     */
    fun countSolutions(board: Grid<Int>, limit: Int = 2): Int {
        val working = board.toMutableGrid()
        var count = 0

        fun backtrack() {
            if (count >= limit) return
            val next = findBestEmptyCell(working)
            if (next == null) {
                count++
                return
            }
            val candidates = candidatesMask(working, next.row, next.col)
            for (digit in 1..9) {
                if ((candidates and (1 shl digit)) != 0) {
                    working[next] = digit
                    backtrack()
                    working[next] = EMPTY
                    if (count >= limit) return
                }
            }
        }

        backtrack()
        return count
    }

    /**
     * Returns true if [board] is completely filled with digits 1..9 and has zero conflicts.
     */
    fun isValidComplete(board: Grid<Int>): Boolean {
        if (board.rows != SIZE || board.cols != SIZE) return false
        for (r in 0 until SIZE) {
            for (c in 0 until SIZE) {
                val value = board[r, c]
                if (value !in 1..9) return false
            }
        }
        return findConflicts(board).isEmpty()
    }

    /**
     * Detects all cells violating row, column, or 3x3 subgrid uniqueness.
     */
    fun findConflicts(board: Grid<Int>): Set<CellPos> {
        val conflicts = HashSet<CellPos>()

        fun markDuplicates(positions: List<CellPos>) {
            val seen = HashMap<Int, CellPos>()
            for (pos in positions) {
                val value = board[pos]
                if (value == EMPTY) continue
                val existing = seen[value]
                if (existing != null) {
                    conflicts.add(existing)
                    conflicts.add(pos)
                } else {
                    seen[value] = pos
                }
            }
        }

        for (r in 0 until SIZE) {
            markDuplicates(List(SIZE) { c -> CellPos(r, c) })
        }
        for (c in 0 until SIZE) {
            markDuplicates(List(SIZE) { r -> CellPos(r, c) })
        }
        for (boxRow in 0 until SIZE step BOX_SIZE) {
            for (boxCol in 0 until SIZE step BOX_SIZE) {
                val boxCells = buildList(SIZE) {
                    for (r in boxRow until boxRow + BOX_SIZE) {
                        for (c in boxCol until boxCol + BOX_SIZE) {
                            add(CellPos(r, c))
                        }
                    }
                }
                markDuplicates(boxCells)
            }
        }
        return conflicts
    }

    fun sameBox(a: CellPos, b: CellPos): Boolean =
        (a.row / BOX_SIZE) == (b.row / BOX_SIZE) && (a.col / BOX_SIZE) == (b.col / BOX_SIZE)

    fun selectCell(state: SudokuState, pos: CellPos): SudokuState {
        if (!state.board.isInBounds(pos) || state.isSolved) return state
        return state.copy(selected = pos)
    }

    fun toggleNotesMode(state: SudokuState): SudokuState =
        state.copy(isNotesMode = !state.isNotesMode)

    /**
     * Enters a digit (1..9) into the currently selected cell, either as a pencil note
     * or as a placed value. Placing a digit removes matching notes from peers.
     */
    fun enterDigit(state: SudokuState, digit: Int): SudokuState {
        if (state.isSolved || digit !in 1..9) return state
        val pos = state.selected ?: return state
        if (state.isGiven(pos)) return state

        return if (state.isNotesMode) {
            toggleNoteAt(state, pos, digit)
        } else {
            placeValueAt(state, pos, digit)
        }
    }

    private fun toggleNoteAt(state: SudokuState, pos: CellPos, digit: Int): SudokuState {
        if (state.board[pos] != EMPTY) return state
        val prevNotes = state.notes[pos] ?: emptySet()
        val updatedNotes = if (digit in prevNotes) prevNotes - digit else prevNotes + digit
        val newNotesMap = state.notes.toMutableMap().apply {
            if (updatedNotes.isEmpty()) remove(pos) else put(pos, updatedNotes)
        }
        val change = SudokuCellChange(
            pos = pos,
            previousValue = state.board[pos],
            previousNotes = prevNotes
        )
        return state.copy(
            notes = newNotesMap,
            undoStack = state.undoStack + change
        )
    }

    private fun placeValueAt(state: SudokuState, pos: CellPos, digit: Int): SudokuState {
        val prevValue = state.board[pos]
        val prevNotes = state.notes[pos] ?: emptySet()
        // Tapping the same digit clears it.
        if (prevValue == digit) return eraseSelected(state)

        val nextBoard = state.board.toMutableGrid()
        nextBoard[pos] = digit

        val nextNotes = state.notes.toMutableMap()
        nextNotes.remove(pos)

        val autoCleared = HashMap<CellPos, Int>()
        val isCorrect = digit == state.solution[pos]
        if (isCorrect) {
            for (peer in peersOf(pos)) {
                val peerNotes = nextNotes[peer] ?: continue
                if (digit in peerNotes) {
                    autoCleared[peer] = digit
                    val trimmed = peerNotes - digit
                    if (trimmed.isEmpty()) nextNotes.remove(peer) else nextNotes[peer] = trimmed
                }
            }
        }

        val immutableBoard = nextBoard.toImmutableGrid()
        val conflicts = findConflicts(immutableBoard)
        val solved = isValidComplete(immutableBoard)
        val change = SudokuCellChange(
            pos = pos,
            previousValue = prevValue,
            previousNotes = prevNotes,
            autoClearedNotes = autoCleared
        )
        val mistakesIncrement = if (!isCorrect && digit != prevValue) 1 else 0

        return state.copy(
            board = immutableBoard,
            notes = nextNotes,
            conflicts = conflicts,
            undoStack = state.undoStack + change,
            mistakes = state.mistakes + mistakesIncrement,
            isSolved = solved
        )
    }

    /**
     * Erases the value or notes in the currently selected non-given cell.
     */
    fun eraseSelected(state: SudokuState): SudokuState {
        if (state.isSolved) return state
        val pos = state.selected ?: return state
        if (state.isGiven(pos)) return state

        val prevValue = state.board[pos]
        val prevNotes = state.notes[pos] ?: emptySet()
        if (prevValue == EMPTY && prevNotes.isEmpty()) return state

        val nextBoard = state.board.toMutableGrid()
        nextBoard[pos] = EMPTY
        val nextNotes = state.notes.toMutableMap().apply { remove(pos) }
        val immutableBoard = nextBoard.toImmutableGrid()
        val change = SudokuCellChange(
            pos = pos,
            previousValue = prevValue,
            previousNotes = prevNotes
        )

        return state.copy(
            board = immutableBoard,
            notes = nextNotes,
            conflicts = findConflicts(immutableBoard),
            undoStack = state.undoStack + change
        )
    }

    /**
     * Reverts the most recent cell placement, erase, or note toggle.
     */
    fun undo(state: SudokuState): SudokuState {
        if (state.undoStack.isEmpty() || state.isSolved) return state
        val last = state.undoStack.last()
        val nextBoard = state.board.toMutableGrid()
        nextBoard[last.pos] = last.previousValue

        val nextNotes = state.notes.toMutableMap()
        if (last.previousNotes.isEmpty()) {
            nextNotes.remove(last.pos)
        } else {
            nextNotes[last.pos] = last.previousNotes
        }
        for ((peer, digit) in last.autoClearedNotes) {
            nextNotes[peer] = (nextNotes[peer] ?: emptySet()) + digit
        }

        val immutableBoard = nextBoard.toImmutableGrid()
        return state.copy(
            board = immutableBoard,
            notes = nextNotes,
            selected = last.pos,
            conflicts = findConflicts(immutableBoard),
            undoStack = state.undoStack.dropLast(1),
            isSolved = isValidComplete(immutableBoard)
        )
    }

    /**
     * Reveals the correct digit for the selected cell (if empty or wrong),
     * or otherwise picks an empty/incorrect cell and fills it from the solution.
     */
    fun applyHint(state: SudokuState): SudokuState {
        if (state.isSolved) return state
        val target = state.selected?.takeIf { !state.isGiven(it) && state.board[it] != state.solution[it] }
            ?: state.board.find { pos, value -> !state.isGiven(pos) && value != state.solution[pos] }
            ?: return state

        val correctDigit = state.solution[target]
        val updated = placeValueAt(
            state.copy(selected = target, isNotesMode = false),
            target,
            correctDigit
        )
        return updated.copy(
            hintsUsed = state.hintsUsed + 1,
            mistakes = state.mistakes
        )
    }

    /**
     * Removes clues symmetrically while guaranteeing a unique solution.
     */
    private fun carveClues(
        solution: Grid<Int>,
        targetClues: Int,
        random: Random
    ): Grid<Int> {
        val board = solution.toMutableGrid()
        val minClues = targetClues.coerceIn(17, SIZE * SIZE)
        var clues = SIZE * SIZE

        // Build shuffled symmetric pairs of cell positions.
        val halfPositions = buildList {
            for (r in 0 until SIZE) {
                for (c in 0 until SIZE) {
                    val idx = r * SIZE + c
                    val mirrorIdx = (SIZE - 1 - r) * SIZE + (SIZE - 1 - c)
                    if (idx <= mirrorIdx) {
                        add(CellPos(r, c) to CellPos(SIZE - 1 - r, SIZE - 1 - c))
                    }
                }
            }
        }.shuffled(random)

        val singleFallback = ArrayList<CellPos>()
        for ((a, b) in halfPositions) {
            if (clues <= minClues) break
            val isCenter = a == b
            val removeCount = if (isCenter) 1 else 2
            if (clues - removeCount < minClues) {
                singleFallback.add(a)
                if (!isCenter) singleFallback.add(b)
                continue
            }

            val savedA = board[a]
            val savedB = board[b]
            board[a] = EMPTY
            if (!isCenter) board[b] = EMPTY

            if (countSolutions(board, limit = 2) == 1) {
                clues -= removeCount
            } else {
                board[a] = savedA
                if (!isCenter) board[b] = savedB
                singleFallback.add(a)
                if (!isCenter) singleFallback.add(b)
            }
        }

        // Single-cell pass to hit tighter clue counts for Hard / Extra Hard / Ultra Hard.
        if (clues > minClues) {
            for (pos in singleFallback.shuffled(random)) {
                if (clues <= minClues) break
                if (board[pos] == EMPTY) continue
                val saved = board[pos]
                board[pos] = EMPTY
                if (countSolutions(board, limit = 2) == 1) {
                    clues--
                } else {
                    board[pos] = saved
                }
            }
        }

        return board.toImmutableGrid()
    }

    private fun peersOf(pos: CellPos): List<CellPos> = buildList(20) {
        for (c in 0 until SIZE) {
            if (c != pos.col) add(CellPos(pos.row, c))
        }
        for (r in 0 until SIZE) {
            if (r != pos.row) add(CellPos(r, pos.col))
        }
        val boxRow = (pos.row / BOX_SIZE) * BOX_SIZE
        val boxCol = (pos.col / BOX_SIZE) * BOX_SIZE
        for (r in boxRow until boxRow + BOX_SIZE) {
            for (c in boxCol until boxCol + BOX_SIZE) {
                if (r != pos.row && c != pos.col) {
                    add(CellPos(r, c))
                }
            }
        }
    }

    private fun solveInPlace(grid: MutableGrid<Int>, random: Random?): Boolean {
        val next = findBestEmptyCell(grid) ?: return true
        val mask = candidatesMask(grid, next.row, next.col)
        if (mask == 0) return false

        val digits = buildList(9) {
            for (d in 1..9) {
                if ((mask and (1 shl d)) != 0) add(d)
            }
        }
        val ordered = if (random != null) digits.shuffled(random) else digits

        for (digit in ordered) {
            grid[next] = digit
            if (solveInPlace(grid, random)) return true
            grid[next] = EMPTY
        }
        return false
    }

    /**
     * Minimum Remaining Values (MRV) heuristic to pick the most constrained empty cell.
     */
    private fun findBestEmptyCell(grid: Grid<Int>): CellPos? {
        var bestPos: CellPos? = null
        var bestCount = 10
        for (r in 0 until SIZE) {
            for (c in 0 until SIZE) {
                if (grid[r, c] != EMPTY) continue
                val count = Integer.bitCount(candidatesMask(grid, r, c))
                if (count == 0) return CellPos(r, c)
                if (count < bestCount) {
                    bestCount = count
                    bestPos = CellPos(r, c)
                    if (count == 1) return bestPos
                }
            }
        }
        return bestPos
    }

    private fun candidatesMask(grid: Grid<Int>, row: Int, col: Int): Int {
        var used = 0
        for (i in 0 until SIZE) {
            val rv = grid[row, i]
            if (rv != EMPTY) used = used or (1 shl rv)
            val cv = grid[i, col]
            if (cv != EMPTY) used = used or (1 shl cv)
        }
        val boxRow = (row / BOX_SIZE) * BOX_SIZE
        val boxCol = (col / BOX_SIZE) * BOX_SIZE
        for (r in boxRow until boxRow + BOX_SIZE) {
            for (c in boxCol until boxCol + BOX_SIZE) {
                val bv = grid[r, c]
                if (bv != EMPTY) used = used or (1 shl bv)
            }
        }
        return 0x3FE and used.inv() // bits 1..9
    }
}
