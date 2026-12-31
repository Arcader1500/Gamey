package com.gamey.offline.games.spatial.escape

import com.gamey.offline.registry.DifficultyTier
import java.util.ArrayDeque

enum class Orientation {
    HORIZONTAL,
    VERTICAL
}

/**
 * A single sliding block on the 6x6 Escape board.
 * For [Orientation.HORIZONTAL], the block occupies (row, col..col + length - 1).
 * For [Orientation.VERTICAL], the block occupies (row..row + length - 1, col).
 */
data class EscapeBlock(
    val id: Int,
    val row: Int,
    val col: Int,
    val length: Int,
    val orientation: Orientation,
    val isTarget: Boolean = false
)

/**
 * A curated, BFS-verified Escape puzzle level.
 */
data class EscapeLevel(
    val name: String,
    val difficulty: DifficultyTier,
    val blocks: List<EscapeBlock>,
    val optimalMoves: Int
)

/**
 * Pure Kotlin state machine and BFS solver for Escape (classic 6x6 sliding block puzzle).
 * The target horizontal 2-cell block sits on row 2 and escapes through the right exit gate.
 */
class EscapeEngine(
    val difficulty: DifficultyTier,
    initialLevelIndex: Int = 0
) {
    val gridSize: Int = GRID_SIZE
    val exitRow: Int = EXIT_ROW

    private val levels: List<EscapeLevel> = levelsFor(difficulty)
    private val undoStack = ArrayDeque<List<EscapeBlock>>()

    var currentLevelIndex: Int = initialLevelIndex.coerceIn(0, levels.lastIndex)
        private set

    val levelCount: Int
        get() = levels.size

    val currentLevel: EscapeLevel
        get() = levels[currentLevelIndex]

    var blocks: List<EscapeBlock> = currentLevel.blocks
        private set

    var moves: Int = 0
        private set

    val isSolved: Boolean
        get() {
            val target = blocks.firstOrNull { it.isTarget } ?: return false
            return target.orientation == Orientation.HORIZONTAL &&
                target.row == EXIT_ROW &&
                target.col >= GRID_SIZE - target.length
        }

    val canUndo: Boolean
        get() = undoStack.isNotEmpty() && !isSolved

    /** Returns the valid grid coordinate range (col for horizontal, row for vertical) for [blockId]. */
    fun allowedRange(blockId: Int): IntRange {
        val block = blocks.firstOrNull { it.id == blockId } ?: return IntRange.EMPTY
        val occupied = buildOccupancy(blocks, ignoreId = blockId)

        return if (block.orientation == Orientation.HORIZONTAL) {
            var minCol = block.col
            while (minCol - 1 >= 0 && !occupied[block.row][minCol - 1]) {
                minCol--
            }
            var maxCol = block.col
            while (maxCol + block.length < GRID_SIZE && !occupied[block.row][maxCol + block.length]) {
                maxCol++
            }
            minCol..maxCol
        } else {
            var minRow = block.row
            while (minRow - 1 >= 0 && !occupied[minRow - 1][block.col]) {
                minRow--
            }
            var maxRow = block.row
            while (maxRow + block.length < GRID_SIZE && !occupied[maxRow + block.length][block.col]) {
                maxRow++
            }
            minRow..maxRow
        }
    }

    /**
     * Moves [blockId] to [targetPos] (col for horizontal, row for vertical).
     * Returns true if the block moved to a new valid position.
     */
    fun moveBlock(blockId: Int, targetPos: Int): Boolean {
        if (isSolved) return false
        val index = blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return false

        val block = blocks[index]
        val currentPos = if (block.orientation == Orientation.HORIZONTAL) block.col else block.row
        if (targetPos == currentPos) return false

        val range = allowedRange(blockId)
        if (targetPos !in range) return false

        undoStack.push(blocks)
        val updated = if (block.orientation == Orientation.HORIZONTAL) {
            block.copy(col = targetPos)
        } else {
            block.copy(row = targetPos)
        }
        blocks = blocks.toMutableList().also { it[index] = updated }
        moves++
        return true
    }

    /** Reverts the last move. */
    fun undo(): Boolean {
        if (undoStack.isEmpty() || isSolved) return false
        blocks = undoStack.pop()
        moves = (moves - 1).coerceAtLeast(0)
        return true
    }

    /** Resets the current level to its starting configuration. */
    fun restart() {
        blocks = currentLevel.blocks
        undoStack.clear()
        moves = 0
    }

    /** Loads a specific level index within the current difficulty tier. */
    fun loadLevel(index: Int) {
        currentLevelIndex = ((index % levels.size) + levels.size) % levels.size
        restart()
    }

    /** Advances to the next level in the difficulty tier (wrapping around). */
    fun nextLevel() {
        loadLevel(currentLevelIndex + 1)
    }

    fun calculateScore(elapsedSeconds: Int): Long {
        val base = when (difficulty) {
            DifficultyTier.EASY -> 700L
            DifficultyTier.MEDIUM -> 1200L
            DifficultyTier.HARD -> 1900L
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> 2800L
        }
        val extraMoves = (moves - currentLevel.optimalMoves).coerceAtLeast(0)
        val movePenalty = extraMoves * 35L
        val timePenalty = elapsedSeconds.coerceAtLeast(0) * 2L
        return (base - movePenalty - timePenalty).coerceAtLeast(150L)
    }

    companion object {
        const val GRID_SIZE = 6
        const val EXIT_ROW = 2

        private fun h(id: Int, row: Int, col: Int, length: Int, isTarget: Boolean = false) =
            EscapeBlock(id, row, col, length, Orientation.HORIZONTAL, isTarget)

        private fun v(id: Int, row: Int, col: Int, length: Int) =
            EscapeBlock(id, row, col, length, Orientation.VERTICAL, false)

        private val EASY_LEVELS = listOf(
            EscapeLevel(
                name = "Warm Up",
                difficulty = DifficultyTier.EASY,
                optimalMoves = 5,
                blocks = listOf(
                    h(0, 2, 0, 2, isTarget = true),
                    v(1, 2, 4, 2),
                    v(2, 0, 5, 3),
                    v(3, 0, 0, 2),
                    v(4, 0, 3, 3),
                    v(5, 2, 2, 2),
                    v(6, 4, 1, 2)
                )
            ),
            EscapeLevel(
                name = "Clear Lane",
                difficulty = DifficultyTier.EASY,
                optimalMoves = 4,
                blocks = listOf(
                    h(0, 2, 0, 2, isTarget = true),
                    v(1, 1, 3, 3),
                    v(2, 0, 1, 2),
                    v(3, 1, 4, 2),
                    v(4, 4, 2, 2),
                    v(5, 2, 5, 2),
                    h(6, 0, 2, 2)
                )
            ),
            EscapeLevel(
                name = "Gatehouse",
                difficulty = DifficultyTier.EASY,
                optimalMoves = 3,
                blocks = listOf(
                    h(0, 2, 1, 2, isTarget = true),
                    v(1, 0, 5, 3),
                    h(2, 1, 2, 3),
                    h(3, 5, 2, 3),
                    v(4, 0, 1, 2),
                    v(5, 3, 3, 2),
                    v(6, 2, 4, 2)
                )
            ),
            EscapeLevel(
                name = "Two-Step",
                difficulty = DifficultyTier.EASY,
                optimalMoves = 5,
                blocks = listOf(
                    h(0, 2, 2, 2, isTarget = true),
                    v(1, 1, 5, 3),
                    h(2, 4, 4, 2),
                    v(3, 2, 4, 2),
                    v(4, 4, 0, 2),
                    h(5, 3, 2, 2),
                    h(6, 4, 2, 2)
                )
            )
        )

        private val MEDIUM_LEVELS = listOf(
            EscapeLevel(
                name = "Crossroads",
                difficulty = DifficultyTier.MEDIUM,
                optimalMoves = 7,
                blocks = listOf(
                    h(0, 2, 1, 2, isTarget = true),
                    v(1, 2, 5, 3),
                    h(2, 3, 1, 2),
                    h(3, 0, 0, 2),
                    h(4, 0, 3, 3),
                    h(5, 1, 0, 2),
                    h(6, 4, 3, 2),
                    v(7, 1, 4, 2),
                    v(8, 4, 2, 2)
                )
            ),
            EscapeLevel(
                name = "Gridlock",
                difficulty = DifficultyTier.MEDIUM,
                optimalMoves = 6,
                blocks = listOf(
                    h(0, 2, 1, 2, isTarget = true),
                    v(1, 1, 4, 2),
                    h(2, 4, 1, 3),
                    v(3, 2, 5, 3),
                    h(4, 1, 0, 3),
                    v(5, 2, 3, 2),
                    h(6, 0, 1, 3),
                    v(7, 3, 0, 3),
                    h(8, 5, 4, 2)
                )
            ),
            EscapeLevel(
                name = "Side Street",
                difficulty = DifficultyTier.MEDIUM,
                optimalMoves = 6,
                blocks = listOf(
                    h(0, 2, 0, 2, isTarget = true),
                    v(1, 0, 2, 3),
                    h(2, 5, 4, 2),
                    h(3, 3, 4, 2),
                    v(4, 3, 3, 2),
                    v(5, 1, 3, 2),
                    h(6, 5, 1, 2),
                    v(7, 1, 4, 2),
                    h(8, 3, 1, 2)
                )
            ),
            EscapeLevel(
                name = "Detour",
                difficulty = DifficultyTier.MEDIUM,
                optimalMoves = 7,
                blocks = listOf(
                    h(0, 2, 1, 2, isTarget = true),
                    v(1, 1, 4, 3),
                    h(2, 4, 4, 2),
                    v(3, 3, 0, 2),
                    h(4, 4, 2, 2),
                    v(5, 0, 0, 2),
                    h(6, 1, 1, 2),
                    h(7, 5, 3, 2),
                    v(8, 2, 3, 2)
                )
            )
        )

        private val HARD_LEVELS = listOf(
            EscapeLevel(
                name = "Bottle Neck",
                difficulty = DifficultyTier.HARD,
                optimalMoves = 10,
                blocks = listOf(
                    h(0, 2, 2, 2, isTarget = true),
                    v(1, 1, 4, 2),
                    h(2, 4, 3, 2),
                    v(3, 4, 2, 2),
                    v(4, 0, 2, 2),
                    h(5, 0, 3, 2),
                    v(6, 1, 1, 3),
                    h(7, 3, 4, 2),
                    v(8, 0, 5, 3),
                    v(9, 1, 0, 3)
                )
            ),
            EscapeLevel(
                name = "Tight Fit",
                difficulty = DifficultyTier.HARD,
                optimalMoves = 10,
                blocks = listOf(
                    h(0, 2, 0, 2, isTarget = true),
                    v(1, 2, 4, 2),
                    v(2, 2, 2, 2),
                    v(3, 3, 5, 2),
                    h(4, 1, 1, 3),
                    v(5, 0, 0, 2),
                    v(6, 0, 5, 2),
                    v(7, 3, 0, 2),
                    v(8, 3, 1, 3),
                    v(9, 4, 2, 2)
                )
            ),
            EscapeLevel(
                name = "Switchback",
                difficulty = DifficultyTier.HARD,
                optimalMoves = 12,
                blocks = listOf(
                    h(0, 2, 0, 2, isTarget = true),
                    v(1, 0, 4, 3),
                    v(2, 3, 5, 2),
                    h(3, 0, 1, 3),
                    h(4, 3, 2, 2),
                    v(5, 4, 2, 2),
                    v(6, 3, 1, 2),
                    h(7, 5, 0, 2),
                    h(8, 4, 3, 2),
                    v(9, 1, 2, 2)
                )
            ),
            EscapeLevel(
                name = "Rush Hour",
                difficulty = DifficultyTier.HARD,
                optimalMoves = 11,
                blocks = listOf(
                    h(0, 2, 2, 2, isTarget = true),
                    v(1, 1, 4, 2),
                    h(2, 0, 3, 2),
                    v(3, 2, 0, 2),
                    v(4, 2, 5, 2),
                    v(5, 3, 2, 2),
                    h(6, 0, 0, 3),
                    h(7, 5, 2, 2),
                    h(8, 1, 0, 3),
                    h(9, 4, 4, 2)
                )
            )
        )

        private val EXTRA_HARD_LEVELS = listOf(
            EscapeLevel(
                name = "Labyrinth",
                difficulty = DifficultyTier.EXTRA_HARD,
                optimalMoves = 17,
                blocks = listOf(
                    h(0, 2, 0, 2, isTarget = true),
                    v(1, 1, 2, 2),
                    v(2, 1, 3, 3),
                    v(3, 3, 4, 2),
                    v(4, 0, 0, 2),
                    h(5, 0, 1, 2),
                    v(6, 4, 1, 2),
                    v(7, 2, 5, 2),
                    v(8, 0, 4, 2),
                    h(9, 4, 2, 2),
                    h(10, 5, 3, 2)
                )
            ),
            EscapeLevel(
                name = "Steel Trap",
                difficulty = DifficultyTier.EXTRA_HARD,
                optimalMoves = 16,
                blocks = listOf(
                    h(0, 2, 0, 2, isTarget = true),
                    v(1, 1, 4, 2),
                    v(2, 2, 5, 2),
                    h(3, 0, 1, 3),
                    h(4, 3, 3, 2),
                    v(5, 1, 2, 2),
                    h(6, 4, 2, 2),
                    h(7, 5, 2, 2),
                    v(8, 4, 1, 2),
                    v(9, 4, 4, 2),
                    h(10, 3, 1, 2)
                )
            ),
            EscapeLevel(
                name = "Overpass",
                difficulty = DifficultyTier.EXTRA_HARD,
                optimalMoves = 14,
                blocks = listOf(
                    h(0, 2, 1, 2, isTarget = true),
                    v(1, 2, 4, 3),
                    v(2, 0, 5, 2),
                    h(3, 3, 0, 3),
                    v(4, 4, 1, 2),
                    h(5, 1, 1, 2),
                    h(6, 0, 2, 3),
                    v(7, 2, 5, 2),
                    v(8, 0, 0, 2),
                    v(9, 4, 2, 2),
                    h(10, 5, 4, 2)
                )
            ),
            EscapeLevel(
                name = "Grand Lock",
                difficulty = DifficultyTier.EXTRA_HARD,
                optimalMoves = 16,
                blocks = listOf(
                    h(0, 2, 0, 2, isTarget = true),
                    v(1, 2, 5, 3),
                    v(2, 0, 5, 2),
                    v(3, 4, 0, 2),
                    v(4, 1, 3, 3),
                    h(5, 4, 2, 2),
                    v(6, 0, 2, 3),
                    v(7, 1, 4, 2),
                    v(8, 4, 4, 2),
                    v(9, 0, 1, 2),
                    h(10, 0, 3, 2)
                )
            )
        )

        fun levelsFor(difficulty: DifficultyTier): List<EscapeLevel> = when (difficulty) {
            DifficultyTier.EASY -> EASY_LEVELS
            DifficultyTier.MEDIUM -> MEDIUM_LEVELS
            DifficultyTier.HARD -> HARD_LEVELS
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> EXTRA_HARD_LEVELS
        }

        /** Checks that all blocks are in bounds, non-overlapping, and contain exactly one valid target block. */
        fun hasValidLayout(blocks: List<EscapeBlock>): Boolean {
            val occupied = Array(GRID_SIZE) { BooleanArray(GRID_SIZE) }
            var targetCount = 0
            for (b in blocks) {
                if (b.length !in 2..3) return false
                if (b.isTarget) {
                    targetCount++
                    if (b.orientation != Orientation.HORIZONTAL || b.row != EXIT_ROW || b.length != 2) {
                        return false
                    }
                }
                for (k in 0 until b.length) {
                    val r = if (b.orientation == Orientation.HORIZONTAL) b.row else b.row + k
                    val c = if (b.orientation == Orientation.HORIZONTAL) b.col + k else b.col
                    if (r !in 0 until GRID_SIZE || c !in 0 until GRID_SIZE) return false
                    if (occupied[r][c]) return false
                    occupied[r][c] = true
                }
            }
            return targetCount == 1
        }

        /**
         * Breadth-first solver returning the exact minimum number of moves required
         * to slide the target block to the right exit gate, or null if unsolvable.
         */
        fun solveMinMoves(initialBlocks: List<EscapeBlock>, maxStates: Int = 50_000): Int? {
            if (!hasValidLayout(initialBlocks)) return null
            val targetIdx = initialBlocks.indexOfFirst { it.isTarget }
            if (targetIdx < 0) return null

            val n = initialBlocks.size
            val lengths = IntArray(n) { initialBlocks[it].length }
            val horiz = BooleanArray(n) { initialBlocks[it].orientation == Orientation.HORIZONTAL }
            val startPos = IntArray(n * 2)
            for (i in 0 until n) {
                startPos[i * 2] = initialBlocks[i].row
                startPos[i * 2 + 1] = initialBlocks[i].col
            }

            if (startPos[targetIdx * 2 + 1] >= GRID_SIZE - lengths[targetIdx]) return 0

            fun encode(pos: IntArray): String {
                val sb = StringBuilder(n * 2)
                for (i in 0 until n) {
                    sb.append(pos[i * 2] * GRID_SIZE + pos[i * 2 + 1]).append(',')
                }
                return sb.toString()
            }

            val visited = HashSet<String>()
            visited.add(encode(startPos))
            val queue = ArrayDeque<Pair<IntArray, Int>>()
            queue.add(startPos to 0)
            val grid = BooleanArray(GRID_SIZE * GRID_SIZE)

            while (queue.isNotEmpty() && visited.size <= maxStates) {
                val (state, dist) = queue.poll()!!
                grid.fill(false)
                for (i in 0 until n) {
                    val r = state[i * 2]
                    val c = state[i * 2 + 1]
                    val len = lengths[i]
                    if (horiz[i]) {
                        for (k in 0 until len) grid[r * GRID_SIZE + c + k] = true
                    } else {
                        for (k in 0 until len) grid[(r + k) * GRID_SIZE + c] = true
                    }
                }

                for (i in 0 until n) {
                    val r = state[i * 2]
                    val c = state[i * 2 + 1]
                    val len = lengths[i]
                    if (horiz[i]) {
                        // Slide left
                        var nc = c - 1
                        while (nc >= 0 && !grid[r * GRID_SIZE + nc]) {
                            val next = state.copyOf()
                            next[i * 2 + 1] = nc
                            val key = encode(next)
                            if (visited.add(key)) queue.add(next to (dist + 1))
                            nc--
                        }
                        // Slide right
                        nc = c + 1
                        while (nc + len <= GRID_SIZE && !grid[r * GRID_SIZE + nc + len - 1]) {
                            if (i == targetIdx && nc >= GRID_SIZE - len) return dist + 1
                            val next = state.copyOf()
                            next[i * 2 + 1] = nc
                            val key = encode(next)
                            if (visited.add(key)) queue.add(next to (dist + 1))
                            nc++
                        }
                    } else {
                        // Slide up
                        var nr = r - 1
                        while (nr >= 0 && !grid[nr * GRID_SIZE + c]) {
                            val next = state.copyOf()
                            next[i * 2] = nr
                            val key = encode(next)
                            if (visited.add(key)) queue.add(next to (dist + 1))
                            nr--
                        }
                        // Slide down
                        nr = r + 1
                        while (nr + len <= GRID_SIZE && !grid[(nr + len - 1) * GRID_SIZE + c]) {
                            val next = state.copyOf()
                            next[i * 2] = nr
                            val key = encode(next)
                            if (visited.add(key)) queue.add(next to (dist + 1))
                            nr++
                        }
                    }
                }
            }

            return null
        }

        private fun buildOccupancy(
            blocks: List<EscapeBlock>,
            ignoreId: Int
        ): Array<BooleanArray> {
            val occupied = Array(GRID_SIZE) { BooleanArray(GRID_SIZE) }
            for (b in blocks) {
                if (b.id == ignoreId) continue
                for (k in 0 until b.length) {
                    val r = if (b.orientation == Orientation.HORIZONTAL) b.row else b.row + k
                    val c = if (b.orientation == Orientation.HORIZONTAL) b.col + k else b.col
                    if (r in 0 until GRID_SIZE && c in 0 until GRID_SIZE) {
                        occupied[r][c] = true
                    }
                }
            }
            return occupied
        }
    }
}
