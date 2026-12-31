package com.gamey.offline.games.logic.minesweeper

import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.core.engine.grid.Grid
import com.gamey.offline.core.engine.grid.GridAlgorithms
import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.core.engine.grid.MutableGrid
import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

data class MinesweeperConfig(
    val rows: Int,
    val cols: Int,
    val mineCount: Int,
    val safeRadiusOnFirstClick: Int
) {
    companion object {
        fun forDifficulty(difficulty: DifficultyTier): MinesweeperConfig = when (difficulty) {
            DifficultyTier.EASY -> MinesweeperConfig(rows = 8, cols = 8, mineCount = 10, safeRadiusOnFirstClick = 1)
            DifficultyTier.MEDIUM -> MinesweeperConfig(rows = 10, cols = 10, mineCount = 18, safeRadiusOnFirstClick = 1)
            DifficultyTier.HARD -> MinesweeperConfig(rows = 12, cols = 12, mineCount = 28, safeRadiusOnFirstClick = 0)
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> MinesweeperConfig(rows = 14, cols = 14, mineCount = 40, safeRadiusOnFirstClick = 0)
        }
    }
}

enum class MinesweeperStatus {
    READY,
    PLAYING,
    WON,
    LOST
}

data class MinesweeperCell(
    val isMine: Boolean = false,
    val adjacentMines: Int = 0,
    val isRevealed: Boolean = false,
    val isFlagged: Boolean = false,
    val isExploded: Boolean = false
)

class MinesweeperEngine(
    val difficulty: DifficultyTier,
    private val seed: Long? = null
) {
    val config: MinesweeperConfig = MinesweeperConfig.forDifficulty(difficulty)
    val rows: Int get() = config.rows
    val cols: Int get() = config.cols
    val mineCount: Int get() = config.mineCount

    private var grid: MutableGrid<MinesweeperCell> =
        MutableGrid.filled(rows, cols, MinesweeperCell())

    var status: MinesweeperStatus = MinesweeperStatus.READY
        private set

    var minesPlaced: Boolean = false
        private set

    var flagsPlaced: Int = 0
        private set

    var revealedSafeCount: Int = 0
        private set

    val safeCellCount: Int
        get() = rows * cols - mineCount

    val minesRemaining: Int
        get() = mineCount - flagsPlaced

    fun board(): Grid<MinesweeperCell> = grid.toImmutableGrid()

    fun cellAt(row: Int, col: Int): MinesweeperCell = grid[row, col]

    fun reset(newSeed: Long? = seed) {
        grid = MutableGrid.filled(rows, cols, MinesweeperCell())
        status = MinesweeperStatus.READY
        minesPlaced = false
        flagsPlaced = 0
        revealedSafeCount = 0
        if (newSeed != null) {
            lastSeed = newSeed
        }
    }

    private var lastSeed: Long? = seed

    /**
     * Reveals the cell at ([row], [col]). Returns true if the board state changed.
     */
    fun reveal(row: Int, col: Int): Boolean {
        val pos = CellPos(row, col)
        if (!grid.isInBounds(pos)) return false
        if (status == MinesweeperStatus.WON || status == MinesweeperStatus.LOST) return false

        val cell = grid[pos]
        if (cell.isFlagged || cell.isRevealed) return false

        if (!minesPlaced) {
            placeMines(pos)
            minesPlaced = true
            status = MinesweeperStatus.PLAYING
        }

        val current = grid[pos]
        if (current.isMine) {
            grid[pos] = current.copy(isRevealed = true, isExploded = true)
            revealAllMines()
            status = MinesweeperStatus.LOST
            return true
        }

        val toReveal = if (current.adjacentMines == 0) {
            val zeroRegion = GridAlgorithms.floodFill(
                grid = grid,
                start = pos,
                directions = GridDirection.ALL
            ) { _, c -> !c.isMine && !c.isFlagged && c.adjacentMines == 0 }
            val expanded = LinkedHashSet<CellPos>(zeroRegion)
            for (z in zeroRegion) {
                for (n in grid.neighbors(z, GridDirection.ALL)) {
                    if (!grid[n].isMine && !grid[n].isFlagged) {
                        expanded.add(n)
                    }
                }
            }
            expanded
        } else {
            setOf(pos)
        }

        for (target in toReveal) {
            val t = grid[target]
            if (!t.isRevealed && !t.isFlagged && !t.isMine) {
                grid[target] = t.copy(isRevealed = true)
                revealedSafeCount++
            }
        }

        checkWin()
        return true
    }

    /**
     * Toggles a flag on an unrevealed cell. Returns true if the board state changed.
     */
    fun toggleFlag(row: Int, col: Int): Boolean {
        val pos = CellPos(row, col)
        if (!grid.isInBounds(pos)) return false
        if (status == MinesweeperStatus.WON || status == MinesweeperStatus.LOST) return false
        val cell = grid[pos]
        if (cell.isRevealed) return false

        val nextFlagged = !cell.isFlagged
        grid[pos] = cell.copy(isFlagged = nextFlagged)
        flagsPlaced += if (nextFlagged) 1 else -1
        return true
    }

    /**
     * Reveals all unflagged neighbors of a revealed numbered cell when adjacent flags
     * equal its [MinesweeperCell.adjacentMines] count.
     */
    fun chordReveal(row: Int, col: Int): Boolean {
        val pos = CellPos(row, col)
        if (!grid.isInBounds(pos)) return false
        if (status != MinesweeperStatus.PLAYING) return false
        val cell = grid[pos]
        if (!cell.isRevealed || cell.adjacentMines <= 0) return false

        val neighbors = grid.neighbors(pos, GridDirection.ALL)
        val flaggedCount = neighbors.count { grid[it].isFlagged }
        if (flaggedCount != cell.adjacentMines) return false

        var changed = false
        for (n in neighbors) {
            if (!grid[n].isRevealed && !grid[n].isFlagged) {
                if (reveal(n.row, n.col)) changed = true
                if (status == MinesweeperStatus.LOST) break
            }
        }
        return changed
    }

    /**
     * Finds a safe unrevealed cell to suggest as a hint, preferring cells adjacent to
     * revealed numbers when available.
     */
    fun findHint(): CellPos? {
        if (status == MinesweeperStatus.WON || status == MinesweeperStatus.LOST) return null
        if (!minesPlaced) return CellPos(rows / 2, cols / 2)

        val candidates = grid.findAll { _, c -> !c.isMine && !c.isRevealed && !c.isFlagged }
        if (candidates.isEmpty()) return null
        val frontier = candidates.firstOrNull { pos ->
            grid.neighbors(pos, GridDirection.ALL).any { grid[it].isRevealed }
        }
        return frontier ?: candidates.first()
    }

    fun calculateScore(elapsedSeconds: Int): Long {
        if (status != MinesweeperStatus.WON) {
            return (revealedSafeCount * 5L)
        }
        val base = mineCount * 50L
        val timeBonus = (600 - elapsedSeconds).coerceAtLeast(0) * 2L
        return base + timeBonus
    }

    private fun placeMines(firstClick: CellPos) {
        val rng = lastSeed?.let { Random(it) } ?: Random.Default
        val protected = HashSet<CellPos>()
        protected.add(firstClick)
        if (config.safeRadiusOnFirstClick > 0) {
            for (r in (firstClick.row - config.safeRadiusOnFirstClick)..(firstClick.row + config.safeRadiusOnFirstClick)) {
                for (c in (firstClick.col - config.safeRadiusOnFirstClick)..(firstClick.col + config.safeRadiusOnFirstClick)) {
                    val p = CellPos(r, c)
                    if (grid.isInBounds(p)) protected.add(p)
                }
            }
        }

        val candidates = grid.allPositions().filter { it !in protected }.toMutableList()
        candidates.shuffle(rng)
        val actualMines = mineCount.coerceAtMost(candidates.size)
        for (i in 0 until actualMines) {
            val pos = candidates[i]
            grid[pos] = grid[pos].copy(isMine = true)
        }

        for (pos in grid.allPositions()) {
            val adj = grid.neighbors(pos, GridDirection.ALL).count { grid[it].isMine }
            grid[pos] = grid[pos].copy(adjacentMines = adj)
        }
    }

    private fun revealAllMines() {
        for (pos in grid.allPositions()) {
            val cell = grid[pos]
            if (cell.isMine && !cell.isRevealed) {
                grid[pos] = cell.copy(isRevealed = true)
            }
        }
    }

    private fun checkWin() {
        if (revealedSafeCount >= safeCellCount) {
            status = MinesweeperStatus.WON
            for (pos in grid.allPositions()) {
                val cell = grid[pos]
                if (cell.isMine && !cell.isFlagged) {
                    grid[pos] = cell.copy(isFlagged = true)
                }
            }
            flagsPlaced = mineCount
        }
    }
}
