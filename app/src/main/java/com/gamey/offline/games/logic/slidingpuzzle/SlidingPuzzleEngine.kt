package com.gamey.offline.games.logic.slidingpuzzle

import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.core.engine.grid.Grid
import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.core.engine.grid.MutableGrid
import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

data class SlidingPuzzleConfig(
    val size: Int,
    val shuffleSteps: Int
) {
    companion object {
        fun forDifficulty(difficulty: DifficultyTier): SlidingPuzzleConfig = when (difficulty) {
            DifficultyTier.EASY -> SlidingPuzzleConfig(size = 3, shuffleSteps = 45)
            DifficultyTier.MEDIUM -> SlidingPuzzleConfig(size = 4, shuffleSteps = 120)
            DifficultyTier.HARD -> SlidingPuzzleConfig(size = 5, shuffleSteps = 220)
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> SlidingPuzzleConfig(size = 6, shuffleSteps = 340)
        }
    }
}

class SlidingPuzzleEngine(
    val difficulty: DifficultyTier,
    private val seed: Long? = null
) {
    val config: SlidingPuzzleConfig = SlidingPuzzleConfig.forDifficulty(difficulty)
    val size: Int get() = config.size

    private var grid: MutableGrid<Int> = createSolvedGrid(size)
    var blankPos: CellPos = CellPos(size - 1, size - 1)
        private set

    var moves: Int = 0
        private set

    var isSolved: Boolean = false
        private set

    init {
        reset(seed)
    }

    fun board(): Grid<Int> = grid.toImmutableGrid()

    fun tileAt(row: Int, col: Int): Int = grid[row, col]

    fun reset(newSeed: Long? = seed) {
        val rng = newSeed?.let { Random(it) } ?: Random.Default
        grid = createSolvedGrid(size)
        blankPos = CellPos(size - 1, size - 1)
        var lastDir: GridDirection? = null

        repeat(config.shuffleSteps) {
            val validDirs = GridDirection.CARDINAL.filter { dir ->
                val next = blankPos + dir
                grid.isInBounds(next) && dir != lastDir?.opposite
            }
            val chosen = validDirs[rng.nextInt(validDirs.size)]
            val target = blankPos + chosen
            swapWithBlank(target)
            lastDir = chosen
        }

        // Guarantee starting state is not already solved.
        if (checkSolved()) {
            val neighbor = grid.neighbors(blankPos, GridDirection.CARDINAL).first()
            swapWithBlank(neighbor)
        }

        moves = 0
        isSolved = false
    }

    /**
     * Slides the tile at ([row], [col]) — and any intervening tiles in the same row or
     * column — toward the blank cell. Returns true if at least one tile moved.
     */
    fun moveTile(row: Int, col: Int): Boolean {
        if (isSolved) return false
        val target = CellPos(row, col)
        if (!grid.isInBounds(target) || target == blankPos) return false

        return when {
            target.row == blankPos.row -> {
                val step = if (target.col < blankPos.col) -1 else 1
                var c = blankPos.col
                while (c != target.col) {
                    val next = CellPos(blankPos.row, c + step)
                    swapWithBlank(next)
                    c += step
                }
                moves++
                isSolved = checkSolved()
                true
            }
            target.col == blankPos.col -> {
                val step = if (target.row < blankPos.row) -1 else 1
                var r = blankPos.row
                while (r != target.row) {
                    val next = CellPos(r + step, blankPos.col)
                    swapWithBlank(next)
                    r += step
                }
                moves++
                isSolved = checkSolved()
                true
            }
            else -> false
        }
    }

    fun calculateScore(elapsedSeconds: Int): Long {
        if (!isSolved) return 0L
        val base = size * size * 100L
        val movePenalty = moves * 2L
        val timeBonus = (300 - elapsedSeconds).coerceAtLeast(0)
        return (base - movePenalty + timeBonus).coerceAtLeast(50L)
    }

    private fun swapWithBlank(target: CellPos) {
        val value = grid[target]
        grid[blankPos] = value
        grid[target] = 0
        blankPos = target
    }

    private fun checkSolved(): Boolean {
        var expected = 1
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (r == size - 1 && c == size - 1) {
                    if (grid[r, c] != 0) return false
                } else {
                    if (grid[r, c] != expected) return false
                    expected++
                }
            }
        }
        return true
    }

    companion object {
        fun createSolvedGrid(size: Int): MutableGrid<Int> =
            MutableGrid.of(size, size) { r, c ->
                val value = r * size + c + 1
                if (value == size * size) 0 else value
            }

        /**
         * Mathematical solvability check for an N-puzzle state.
         */
        fun isSolvable(board: Grid<Int>): Boolean {
            val n = board.rows
            val flat = ArrayList<Int>(n * n)
            var blankRowFromBottom = 1
            for (r in 0 until n) {
                for (c in 0 until n) {
                    val v = board[r, c]
                    if (v == 0) {
                        blankRowFromBottom = n - r
                    } else {
                        flat.add(v)
                    }
                }
            }
            var inversions = 0
            for (i in flat.indices) {
                for (j in i + 1 until flat.size) {
                    if (flat[i] > flat[j]) inversions++
                }
            }
            return if (n % 2 == 1) {
                inversions % 2 == 0
            } else {
                (inversions + blankRowFromBottom) % 2 == 1
            }
        }
    }
}
