package com.gamey.offline.games.falling.numbermerge

import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.core.engine.grid.Grid
import com.gamey.offline.core.engine.grid.GridAlgorithms
import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.core.engine.grid.MutableGrid
import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

data class NumberMergeConfig(
    val rows: Int,
    val cols: Int,
    val initialMaxValue: Int,
    val targetValue: Int
) {
    companion object {
        fun forDifficulty(difficulty: DifficultyTier): NumberMergeConfig = when (difficulty) {
            DifficultyTier.EASY -> NumberMergeConfig(rows = 5, cols = 5, initialMaxValue = 4, targetValue = 8)
            DifficultyTier.MEDIUM -> NumberMergeConfig(rows = 5, cols = 5, initialMaxValue = 5, targetValue = 9)
            DifficultyTier.HARD -> NumberMergeConfig(rows = 6, cols = 6, initialMaxValue = 5, targetValue = 10)
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> NumberMergeConfig(rows = 6, cols = 6, initialMaxValue = 6, targetValue = 11)
        }
    }
}

private data class MergeUndoState(
    val grid: Grid<Int>,
    val score: Long,
    val moves: Int,
    val hasWon: Boolean
)

class NumberMergeEngine(
    val difficulty: DifficultyTier,
    private val seed: Long? = null
) {
    val config: NumberMergeConfig = NumberMergeConfig.forDifficulty(difficulty)
    val rows: Int get() = config.rows
    val cols: Int get() = config.cols
    val targetValue: Int get() = config.targetValue

    private var grid: MutableGrid<Int> = MutableGrid.filled(rows, cols, 1)
    private var undoState: MergeUndoState? = null
    private var rng: Random = seed?.let { Random(it) } ?: Random.Default

    var score: Long = 0L
        private set

    var moves: Int = 0
        private set

    var hasWon: Boolean = false
        private set

    var isGameOver: Boolean = false
        private set

    val canUndo: Boolean get() = undoState != null

    val maxTile: Int
        get() {
            var max = 0
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if (grid[r, c] > max) max = grid[r, c]
                }
            }
            return max
        }

    init {
        reset(seed)
    }

    fun board(): Grid<Int> = grid.toImmutableGrid()

    fun reset(newSeed: Long? = seed) {
        rng = newSeed?.let { Random(it) } ?: Random.Default
        undoState = null
        score = 0L
        moves = 0
        hasWon = false
        grid = MutableGrid.of(rows, cols) { _, _ -> randomSpawnValue() }
        // Guarantee at least one mergeable adjacent pair on start.
        if (!hasLegalMoves()) {
            grid[0, 1] = grid[0, 0]
        }
        isGameOver = false
    }

    fun groupAt(row: Int, col: Int): Set<CellPos> {
        val pos = CellPos(row, col)
        if (!grid.isInBounds(pos)) return emptySet()
        val value = grid[pos]
        return GridAlgorithms.floodFill(grid, pos, GridDirection.CARDINAL) { _, v -> v == value }
    }

    /**
     * Merges the connected group containing ([row], [col]) into `value + 1` at the tapped cell
     * if the group has size >= 2. Drops tiles above and refills empty top slots.
     */
    fun tapMerge(row: Int, col: Int): Boolean {
        if (isGameOver) return false
        val pos = CellPos(row, col)
        if (!grid.isInBounds(pos)) return false
        val group = groupAt(row, col)
        if (group.size < 2) return false

        undoState = MergeUndoState(grid.toImmutableGrid(), score, moves, hasWon)
        val mergedValue = grid[pos] + 1
        for (cell in group) {
            grid[cell] = if (cell == pos) mergedValue else 0
        }

        applyGravityAndRefill()
        score += (group.size.toLong() * mergedValue.toLong() * 10L)
        moves++
        if (!hasWon && mergedValue >= targetValue) {
            hasWon = true
        }
        isGameOver = !hasLegalMoves()
        return true
    }

    fun undo(): Boolean {
        val prev = undoState ?: return false
        grid = prev.grid.toMutableGrid()
        score = prev.score
        moves = prev.moves
        hasWon = prev.hasWon
        isGameOver = !hasLegalMoves()
        undoState = null
        return true
    }

    fun hasLegalMoves(): Boolean {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val v = grid[r, c]
                if (r + 1 < rows && grid[r + 1, c] == v) return true
                if (c + 1 < cols && grid[r, c + 1] == v) return true
            }
        }
        return false
    }

    private fun applyGravityAndRefill() {
        for (c in 0 until cols) {
            var writeRow = rows - 1
            for (r in (rows - 1) downTo 0) {
                val v = grid[r, c]
                if (v != 0) {
                    grid[writeRow, c] = v
                    if (writeRow != r) grid[r, c] = 0
                    writeRow--
                }
            }
            for (r in writeRow downTo 0) {
                grid[r, c] = randomSpawnValue()
            }
        }
    }

    private fun randomSpawnValue(): Int {
        val max = config.initialMaxValue
        // Slightly bias toward lower values so merges chain comfortably.
        val roll = rng.nextDouble()
        return when {
            roll < 0.35 -> 1
            roll < 0.65 -> 2.coerceAtMost(max)
            roll < 0.85 -> 3.coerceAtMost(max)
            else -> rng.nextInt(1, max + 1)
        }
    }
}
