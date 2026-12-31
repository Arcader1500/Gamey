package com.gamey.offline.games.spatial.mazepaint

import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.core.engine.grid.Grid
import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.core.engine.grid.MutableGrid
import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

data class MazePaintConfig(
    val rows: Int,
    val cols: Int,
    val walkSteps: Int
) {
    companion object {
        fun forDifficulty(difficulty: DifficultyTier): MazePaintConfig = when (difficulty) {
            DifficultyTier.EASY -> MazePaintConfig(rows = 7, cols = 7, walkSteps = 10)
            DifficultyTier.MEDIUM -> MazePaintConfig(rows = 9, cols = 9, walkSteps = 14)
            DifficultyTier.HARD -> MazePaintConfig(rows = 11, cols = 11, walkSteps = 18)
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> MazePaintConfig(rows = 13, cols = 13, walkSteps = 22)
        }
    }
}

enum class MazeTile {
    WALL,
    UNPAINTED,
    PAINTED
}

private data class MazeUndoState(
    val grid: Grid<MazeTile>,
    val playerPos: CellPos,
    val moves: Int
)

class MazePaintEngine(
    val difficulty: DifficultyTier,
    private val seed: Long? = null
) {
    val config: MazePaintConfig = MazePaintConfig.forDifficulty(difficulty)
    val rows: Int get() = config.rows
    val cols: Int get() = config.cols

    private var grid: MutableGrid<MazeTile> = MutableGrid.filled(rows, cols, MazeTile.WALL)
    private val undoStack = ArrayDeque<MazeUndoState>()

    var playerPos: CellPos = CellPos(1, 1)
        private set

    var totalFloorTiles: Int = 0
        private set

    var paintedTiles: Int = 0
        private set

    var moves: Int = 0
        private set

    var isSolved: Boolean = false
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()

    init {
        reset(seed)
    }

    fun board(): Grid<MazeTile> = grid.toImmutableGrid()

    fun reset(newSeed: Long? = seed) {
        val rng = newSeed?.let { Random(it) } ?: Random.Default
        undoStack.clear()
        grid = MutableGrid.filled(rows, cols, MazeTile.WALL)

        // Carve a guaranteed-solvable sliding path from (1,1) using random straight segments.
        // Every turn point protects the wall cell directly past it (`destination + dir`) so later
        // segments cannot erase the stopping wall—guaranteeing the carved sequence solves the maze.
        val start = CellPos(1, 1)
        grid[start] = MazeTile.PAINTED
        val protectedWalls = mutableSetOf<CellPos>()
        var current = start
        var lastDir: GridDirection? = null

        var segments = 0
        var attempts = 0
        while (segments < config.walkSteps && attempts < config.walkSteps * 14) {
            attempts++
            val candidateDirs = GridDirection.CARDINAL.filter { it != lastDir && it != lastDir?.opposite }
            val dir = candidateDirs[rng.nextInt(candidateDirs.size)]

            val validLengths = mutableListOf<Int>()
            var cursor = current
            var dist = 0
            while (true) {
                cursor += dir
                if (cursor.row !in 1 until (rows - 1) || cursor.col !in 1 until (cols - 1)) break
                if (cursor in protectedWalls) break
                dist++
                val stopCell = cursor + dir
                val stopBlocked = !grid.isInBounds(stopCell) || grid[stopCell] == MazeTile.WALL
                if (dist >= 2 && stopBlocked) {
                    validLengths.add(dist)
                }
            }
            if (validLengths.isEmpty()) continue

            val length = validLengths[rng.nextInt(validLengths.size)]
            val destination = CellPos(current.row + dir.dRow * length, current.col + dir.dCol * length)
            val stopCell = destination + dir
            if (grid.isInBounds(stopCell)) {
                protectedWalls.add(stopCell)
            }

            // Carve from current to destination
            var carve = current
            repeat(length) {
                carve += dir
                if (grid[carve] == MazeTile.WALL) {
                    grid[carve] = MazeTile.UNPAINTED
                }
            }
            current = destination
            lastDir = dir
            segments++
        }

        // Ensure at least a small corridor exists even for tight seeds.
        if (grid.count { _, t -> t != MazeTile.WALL } < 4) {
            for (c in 1 until (cols - 1)) {
                grid[1, c] = if (c == 1) MazeTile.PAINTED else MazeTile.UNPAINTED
            }
        }

        playerPos = start
        totalFloorTiles = grid.count { _, t -> t != MazeTile.WALL }
        paintedTiles = grid.count { _, t -> t == MazeTile.PAINTED }
        moves = 0
        isSolved = paintedTiles >= totalFloorTiles
    }

    private fun maxStepDistance(from: CellPos, dir: GridDirection): Int {
        var dist = 0
        var cursor = from + dir
        while (cursor.row in 1 until (rows - 1) && cursor.col in 1 until (cols - 1)) {
            dist++
            cursor += dir
        }
        return dist
    }

    /**
     * Slides the player in [direction] until hitting a wall, painting every traversed tile.
     * Returns true if the player moved at least one cell.
     */
    fun slide(direction: GridDirection): Boolean {
        if (isSolved || direction.isDiagonal) return false
        val first = playerPos + direction
        if (!grid.isInBounds(first) || grid[first] == MazeTile.WALL) return false

        undoStack.addLast(
            MazeUndoState(
                grid = grid.toImmutableGrid(),
                playerPos = playerPos,
                moves = moves
            )
        )

        var cursor = playerPos
        while (true) {
            val next = cursor + direction
            if (!grid.isInBounds(next) || grid[next] == MazeTile.WALL) break
            cursor = next
            if (grid[cursor] == MazeTile.UNPAINTED) {
                grid[cursor] = MazeTile.PAINTED
                paintedTiles++
            }
        }

        playerPos = cursor
        moves++
        isSolved = paintedTiles >= totalFloorTiles
        return true
    }

    fun undo(): Boolean {
        val prev = undoStack.removeLastOrNull() ?: return false
        grid = prev.grid.toMutableGrid()
        playerPos = prev.playerPos
        moves = prev.moves
        paintedTiles = grid.count { _, t -> t == MazeTile.PAINTED }
        isSolved = paintedTiles >= totalFloorTiles
        return true
    }

    fun calculateScore(): Long {
        if (!isSolved) return (paintedTiles * 10L)
        val base = totalFloorTiles * 25L
        val moveBonus = (totalFloorTiles * 2 - moves).coerceAtLeast(0) * 5L
        return base + moveBonus
    }
}
