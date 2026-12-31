package com.gamey.offline.games.logic.pointers

import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

/**
 * Cardinal pointing direction for a tile in Pointers.
 * Rotation assumes a base upward-pointing arrow icon.
 */
enum class Direction(
    val dRow: Int,
    val dCol: Int,
    val rotationDegrees: Float
) {
    UP(-1, 0, 0f),
    RIGHT(0, 1, 90f),
    DOWN(1, 0, 180f),
    LEFT(0, -1, 270f)
}

/**
 * Result of tapping a cell on the Pointers board.
 */
sealed class MoveResult {
    data class Cleared(
        val row: Int,
        val col: Int,
        val direction: Direction
    ) : MoveResult()

    data class Blocked(
        val row: Int,
        val col: Int,
        val direction: Direction,
        val blockerRow: Int,
        val blockerCol: Int
    ) : MoveResult()

    data object Empty : MoveResult()
    data object AlreadySolved : MoveResult()
}

private data class UndoEntry(
    val row: Int,
    val col: Int,
    val direction: Direction
)

/**
 * Pure Kotlin state machine and 100%-solvable generator for Pointers.
 *
 * Tiles fly off the grid along their pointing direction if the straight path
 * to the board edge is completely unobstructed.
 */
class PointersEngine(
    val difficulty: DifficultyTier,
    private val random: Random = Random.Default
) {
    val size: Int = gridSizeFor(difficulty)

    private var grid: Array<Array<Direction?>> = Array(size) { arrayOfNulls(size) }
    private var initialGrid: Array<Array<Direction?>> = Array(size) { arrayOfNulls(size) }
    private val undoStack = ArrayDeque<UndoEntry>()

    var moves: Int = 0
        private set

    var mistakes: Int = 0
        private set

    var totalTiles: Int = 0
        private set

    var remainingCount: Int = 0
        private set

    val isSolved: Boolean
        get() = remainingCount == 0

    val canUndo: Boolean
        get() = undoStack.isNotEmpty() && !isSolved

    init {
        reset()
    }

    /** Generates a fresh, guaranteed-solvable board for the current difficulty. */
    fun reset() {
        val generated = generateSolvableBoard(size, random)
        loadBoard(generated)
    }

    /** Restarts the exact same initial puzzle layout from move 0. */
    fun restartSamePuzzle() {
        grid = copyGrid(initialGrid)
        undoStack.clear()
        moves = 0
        mistakes = 0
        totalTiles = countTiles(grid)
        remainingCount = totalTiles
    }

    /** Loads a custom board (primarily for deterministic testing). */
    fun loadBoard(board: Array<Array<Direction?>>) {
        require(board.size == size && board.all { it.size == size }) {
            "Board dimensions must be ${size}x$size"
        }
        initialGrid = copyGrid(board)
        grid = copyGrid(board)
        undoStack.clear()
        moves = 0
        mistakes = 0
        totalTiles = countTiles(grid)
        remainingCount = totalTiles
    }

    fun cellAt(row: Int, col: Int): Direction? {
        if (!inBounds(row, col)) return null
        return grid[row][col]
    }

    fun snapshot(): Array<Array<Direction?>> = copyGrid(grid)

    /** Returns true if the cell holds an arrow whose ray to the edge is clear. */
    fun isClear(row: Int, col: Int): Boolean {
        val dir = cellAt(row, col) ?: return false
        return findBlockerInternal(grid, row, col, dir) == null
    }

    /** Returns the coordinates of the first blocking tile in front of (row, col), or null if clear. */
    fun findBlocker(row: Int, col: Int): Pair<Int, Int>? {
        val dir = cellAt(row, col) ?: return null
        return findBlockerInternal(grid, row, col, dir)
    }

    /**
     * Attempts to clear the tile at ([row], [col]).
     */
    fun tap(row: Int, col: Int): MoveResult {
        if (isSolved) return MoveResult.AlreadySolved
        val dir = cellAt(row, col) ?: return MoveResult.Empty

        val blocker = findBlockerInternal(grid, row, col, dir)
        if (blocker != null) {
            mistakes++
            return MoveResult.Blocked(
                row = row,
                col = col,
                direction = dir,
                blockerRow = blocker.first,
                blockerCol = blocker.second
            )
        }

        grid[row][col] = null
        undoStack.addLast(UndoEntry(row, col, dir))
        moves++
        remainingCount--
        return MoveResult.Cleared(row, col, dir)
    }

    /** Restores the most recently cleared tile. */
    fun undo(): Boolean {
        if (undoStack.isEmpty() || isSolved) return false
        val last = undoStack.removeLast()
        grid[last.row][last.col] = last.direction
        remainingCount++
        moves = (moves - 1).coerceAtLeast(0)
        return true
    }

    /** Returns any currently unblocked tile coordinate as a hint, or null if none/solved. */
    fun findHint(): Pair<Int, Int>? {
        if (isSolved) return null
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (isClear(r, c)) return r to c
            }
        }
        return null
    }

    fun calculateScore(elapsedSeconds: Int): Long {
        val base = when (difficulty) {
            DifficultyTier.EASY -> 800L
            DifficultyTier.MEDIUM -> 1400L
            DifficultyTier.HARD -> 2200L
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> 3200L
        }
        val mistakePenalty = mistakes * 60L
        val timePenalty = elapsedSeconds.coerceAtLeast(0) * 3L
        return (base - mistakePenalty - timePenalty).coerceAtLeast(150L)
    }

    private fun inBounds(row: Int, col: Int): Boolean =
        row in 0 until size && col in 0 until size

    companion object {
        fun gridSizeFor(difficulty: DifficultyTier): Int = when (difficulty) {
            DifficultyTier.EASY -> 4
            DifficultyTier.MEDIUM -> 5
            DifficultyTier.HARD -> 6
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> 7
        }

        /**
         * Verifies solvability using a greedy solver: repeatedly clear every
         * currently unblocked tile until none remain or no progress can be made.
         */
        fun isSolvableBoard(board: Array<Array<Direction?>>): Boolean {
            val n = board.size
            val copy = copyGrid(board)
            var remaining = countTiles(copy)

            while (remaining > 0) {
                val clearNow = mutableListOf<Pair<Int, Int>>()
                for (r in 0 until n) {
                    for (c in 0 until n) {
                        val dir = copy[r][c] ?: continue
                        if (findBlockerInternal(copy, r, c, dir) == null) {
                            clearNow.add(r to c)
                        }
                    }
                }
                if (clearNow.isEmpty()) return false
                for ((r, c) in clearNow) {
                    copy[r][c] = null
                    remaining--
                }
            }
            return true
        }

        /**
         * Reverse-placement generator:
         * Starts empty and places tiles whose ray to the board edge is currently clear.
         * Uses a minimum-remaining-values heuristic to achieve 100% board coverage
         * while producing natural multi-step dependency chains.
         */
        fun generateSolvableBoard(
            size: Int,
            random: Random = Random.Default
        ): Array<Array<Direction?>> {
            val totalCells = size * size
            var bestBoard: Array<Array<Direction?>>? = null
            var bestCount = -1

            repeat(12) {
                val board = Array(size) { arrayOfNulls<Direction>(size) }
                var placed = 0

                while (placed < totalCells) {
                    val candidates = mutableListOf<Pair<Pair<Int, Int>, List<Direction>>>()
                    for (r in 0 until size) {
                        for (c in 0 until size) {
                            if (board[r][c] != null) continue
                            val validDirs = Direction.entries.filter { dir ->
                                findBlockerInternal(board, r, c, dir) == null
                            }
                            if (validDirs.isNotEmpty()) {
                                candidates.add((r to c) to validDirs)
                            }
                        }
                    }

                    if (candidates.isEmpty()) break

                    // Prefer cells with fewer valid exits (keeps late-stage cells from getting trapped).
                    val minChoices = candidates.minOf { it.second.size }
                    val pool = candidates.filter { it.second.size <= minChoices + 1 }
                    val (cell, dirs) = pool[random.nextInt(pool.size)]

                    // Slightly prefer directions that point across longer empty spans or sit in front of existing tiles.
                    val chosenDir = if (dirs.size == 1) {
                        dirs.first()
                    } else {
                        val weighted = dirs.sortedByDescending { dir ->
                            val blockerScore = if (liesInFrontOfAnyTile(board, cell.first, cell.second)) 1 else 0
                            blockerScore * 2 + random.nextInt(3)
                        }
                        weighted.first()
                    }

                    board[cell.first][cell.second] = chosenDir
                    placed++
                }

                if (placed > bestCount && isSolvableBoard(board)) {
                    bestBoard = board
                    bestCount = placed
                    if (placed == totalCells) {
                        return board
                    }
                }
            }

            return bestBoard ?: Array<Array<Direction?>>(size) { r ->
                Array<Direction?>(size) {
                    if (r == 0) Direction.UP else Direction.LEFT
                }
            }.also {
                // Guaranteed fallback is trivially solvable.
                check(isSolvableBoard(it))
            }
        }

        private fun liesInFrontOfAnyTile(
            board: Array<Array<Direction?>>,
            row: Int,
            col: Int
        ): Boolean {
            val n = board.size
            for (dir in Direction.entries) {
                var r = row - dir.dRow
                var c = col - dir.dCol
                while (r in 0 until n && c in 0 until n) {
                    if (board[r][c] == dir) return true
                    r -= dir.dRow
                    c -= dir.dCol
                }
            }
            return false
        }

        private fun findBlockerInternal(
            board: Array<Array<Direction?>>,
            row: Int,
            col: Int,
            direction: Direction
        ): Pair<Int, Int>? {
            val n = board.size
            var r = row + direction.dRow
            var c = col + direction.dCol
            while (r in 0 until n && c in 0 until n) {
                if (board[r][c] != null) return r to c
                r += direction.dRow
                c += direction.dCol
            }
            return null
        }

        private fun countTiles(board: Array<Array<Direction?>>): Int {
            var count = 0
            for (row in board) {
                for (cell in row) {
                    if (cell != null) count++
                }
            }
            return count
        }

        private fun copyGrid(source: Array<Array<Direction?>>): Array<Array<Direction?>> =
            Array(source.size) { r -> source[r].copyOf() }
    }
}
