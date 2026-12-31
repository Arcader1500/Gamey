package com.gamey.offline.games.falling.numberslide

import com.gamey.offline.core.engine.grid.Grid
import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.core.engine.grid.MutableGrid
import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

data class NumberSlideConfig(
    val size: Int,
    val targetTile: Int
) {
    companion object {
        fun forDifficulty(difficulty: DifficultyTier): NumberSlideConfig = when (difficulty) {
            DifficultyTier.EASY -> NumberSlideConfig(size = 5, targetTile = 1024)
            DifficultyTier.MEDIUM -> NumberSlideConfig(size = 4, targetTile = 2048)
            DifficultyTier.HARD -> NumberSlideConfig(size = 4, targetTile = 4096)
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> NumberSlideConfig(size = 3, targetTile = 512)
        }
    }
}

private data class SlideUndoState(
    val grid: Grid<Int>,
    val score: Long,
    val moves: Int,
    val hasWon: Boolean
)

class NumberSlideEngine(
    val difficulty: DifficultyTier,
    private val seed: Long? = null
) {
    val config: NumberSlideConfig = NumberSlideConfig.forDifficulty(difficulty)
    val size: Int get() = config.size
    val targetTile: Int get() = config.targetTile

    private var grid: MutableGrid<Int> = MutableGrid.filled(size, size, 0)
    private var undoState: SlideUndoState? = null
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
            for (r in 0 until size) {
                for (c in 0 until size) {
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
        grid = MutableGrid.filled(size, size, 0)
        undoState = null
        score = 0L
        moves = 0
        hasWon = false
        isGameOver = false
        spawnTile()
        spawnTile()
    }

    /**
     * Loads a custom board state (useful for unit tests).
     */
    internal fun loadBoard(values: List<List<Int>>) {
        require(values.size == size && values.all { it.size == size })
        grid = MutableGrid.of(size, size) { r, c -> values[r][c] }
        undoState = null
        hasWon = maxTile >= targetTile
        isGameOver = !hasLegalMoves()
    }

    /**
     * Slides all tiles in [direction] and merges adjacent equal values once per line.
     * Returns true if the board changed.
     */
    fun slide(direction: GridDirection): Boolean {
        if (direction.isDiagonal || isGameOver) return false
        val previous = SlideUndoState(grid.toImmutableGrid(), score, moves, hasWon)
        val next = MutableGrid.filled(size, size, 0)
        var moved = false
        var gained = 0L

        when (direction) {
            GridDirection.LEFT -> {
                for (r in 0 until size) {
                    val line = List(size) { c -> grid[r, c] }
                    val (merged, points) = mergeLine(line)
                    gained += points
                    for (c in 0 until size) {
                        next[r, c] = merged[c]
                        if (merged[c] != line[c]) moved = true
                    }
                }
            }
            GridDirection.RIGHT -> {
                for (r in 0 until size) {
                    val line = List(size) { c -> grid[r, size - 1 - c] }
                    val (merged, points) = mergeLine(line)
                    gained += points
                    for (c in 0 until size) {
                        val destCol = size - 1 - c
                        next[r, destCol] = merged[c]
                        if (merged[c] != grid[r, destCol]) moved = true
                    }
                }
            }
            GridDirection.UP -> {
                for (c in 0 until size) {
                    val line = List(size) { r -> grid[r, c] }
                    val (merged, points) = mergeLine(line)
                    gained += points
                    for (r in 0 until size) {
                        next[r, c] = merged[r]
                        if (merged[r] != line[r]) moved = true
                    }
                }
            }
            GridDirection.DOWN -> {
                for (c in 0 until size) {
                    val line = List(size) { r -> grid[size - 1 - r, c] }
                    val (merged, points) = mergeLine(line)
                    gained += points
                    for (r in 0 until size) {
                        val destRow = size - 1 - r
                        next[destRow, c] = merged[r]
                        if (merged[r] != grid[destRow, c]) moved = true
                    }
                }
            }
            else -> return false
        }

        if (!moved) return false

        undoState = previous
        grid = next
        score += gained
        moves++
        spawnTile()
        if (!hasWon && maxTile >= targetTile) {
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
        isGameOver = false
        undoState = null
        return true
    }

    fun hasLegalMoves(): Boolean {
        for (r in 0 until size) {
            for (c in 0 until size) {
                val value = grid[r, c]
                if (value == 0) return true
                if (r + 1 < size && grid[r + 1, c] == value) return true
                if (c + 1 < size && grid[r, c + 1] == value) return true
            }
        }
        return false
    }

    private fun mergeLine(line: List<Int>): Pair<List<Int>, Long> {
        val nonZero = line.filter { it != 0 }
        val result = ArrayList<Int>(size)
        var points = 0L
        var i = 0
        while (i < nonZero.size) {
            if (i + 1 < nonZero.size && nonZero[i] == nonZero[i + 1]) {
                val doubled = nonZero[i] * 2
                result.add(doubled)
                points += doubled
                i += 2
            } else {
                result.add(nonZero[i])
                i++
            }
        }
        while (result.size < size) result.add(0)
        return result to points
    }

    private fun spawnTile() {
        val empties = grid.findAll { _, v -> v == 0 }
        if (empties.isEmpty()) return
        val pos = empties[rng.nextInt(empties.size)]
        grid[pos] = if (rng.nextDouble() < 0.9) 2 else 4
    }
}
