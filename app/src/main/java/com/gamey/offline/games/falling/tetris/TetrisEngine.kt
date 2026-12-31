package com.gamey.offline.games.falling.tetris

import com.gamey.offline.registry.DifficultyTier
import kotlin.math.pow
import kotlin.random.Random

/**
 * Standard 7 tetromino types.
 */
enum class TetrominoType {
    I, O, T, S, Z, J, L
}

/**
 * Integer cell offset relative to a piece's local origin.
 */
data class BlockOffset(val row: Int, val col: Int)

/**
 * Immutable snapshot of the active falling piece.
 */
data class ActivePiece(
    val type: TetrominoType,
    val row: Int,
    val col: Int,
    val rotation: Int
)

/**
 * Pure Kotlin 10x20 Tetris engine with 7-bag randomizer, SRS-style wall kicks,
 * ghost projection, hold slot, lock delay, and level speed ramping.
 */
class TetrisEngine(
    val difficulty: DifficultyTier,
    private val random: Random = Random.Default
) {
    companion object {
        const val COLS = 10
        const val ROWS = 20
        const val LOCK_DELAY_MS = 500L
        private const val MAX_LOCK_RESETS = 12
        private const val LINES_PER_LEVEL = 10

        private val KICK_OFFSETS: List<BlockOffset> = listOf(
            BlockOffset(0, 0),
            BlockOffset(0, -1),
            BlockOffset(0, 1),
            BlockOffset(0, -2),
            BlockOffset(0, 2),
            BlockOffset(-1, 0),
            BlockOffset(-1, -1),
            BlockOffset(-1, 1),
            BlockOffset(-2, 0)
        )

        /**
         * Returns the 4 cell offsets inside a 4x4 (or 3x3) bounding box for [type] and [rotation] (0..3).
         */
        fun cellsFor(type: TetrominoType, rotation: Int): List<BlockOffset> {
            val r = ((rotation % 4) + 4) % 4
            return when (type) {
                TetrominoType.I -> when (r) {
                    0 -> listOf(BlockOffset(1, 0), BlockOffset(1, 1), BlockOffset(1, 2), BlockOffset(1, 3))
                    1 -> listOf(BlockOffset(0, 2), BlockOffset(1, 2), BlockOffset(2, 2), BlockOffset(3, 2))
                    2 -> listOf(BlockOffset(2, 0), BlockOffset(2, 1), BlockOffset(2, 2), BlockOffset(2, 3))
                    else -> listOf(BlockOffset(0, 1), BlockOffset(1, 1), BlockOffset(2, 1), BlockOffset(3, 1))
                }
                TetrominoType.O -> listOf(
                    BlockOffset(0, 1), BlockOffset(0, 2), BlockOffset(1, 1), BlockOffset(1, 2)
                )
                TetrominoType.T -> when (r) {
                    0 -> listOf(BlockOffset(0, 1), BlockOffset(1, 0), BlockOffset(1, 1), BlockOffset(1, 2))
                    1 -> listOf(BlockOffset(0, 1), BlockOffset(1, 1), BlockOffset(1, 2), BlockOffset(2, 1))
                    2 -> listOf(BlockOffset(1, 0), BlockOffset(1, 1), BlockOffset(1, 2), BlockOffset(2, 1))
                    else -> listOf(BlockOffset(0, 1), BlockOffset(1, 0), BlockOffset(1, 1), BlockOffset(2, 1))
                }
                TetrominoType.S -> when (r) {
                    0 -> listOf(BlockOffset(0, 1), BlockOffset(0, 2), BlockOffset(1, 0), BlockOffset(1, 1))
                    1 -> listOf(BlockOffset(0, 1), BlockOffset(1, 1), BlockOffset(1, 2), BlockOffset(2, 2))
                    2 -> listOf(BlockOffset(1, 1), BlockOffset(1, 2), BlockOffset(2, 0), BlockOffset(2, 1))
                    else -> listOf(BlockOffset(0, 0), BlockOffset(1, 0), BlockOffset(1, 1), BlockOffset(2, 1))
                }
                TetrominoType.Z -> when (r) {
                    0 -> listOf(BlockOffset(0, 0), BlockOffset(0, 1), BlockOffset(1, 1), BlockOffset(1, 2))
                    1 -> listOf(BlockOffset(0, 2), BlockOffset(1, 1), BlockOffset(1, 2), BlockOffset(2, 1))
                    2 -> listOf(BlockOffset(1, 0), BlockOffset(1, 1), BlockOffset(2, 1), BlockOffset(2, 2))
                    else -> listOf(BlockOffset(0, 1), BlockOffset(1, 0), BlockOffset(1, 1), BlockOffset(2, 0))
                }
                TetrominoType.J -> when (r) {
                    0 -> listOf(BlockOffset(0, 0), BlockOffset(1, 0), BlockOffset(1, 1), BlockOffset(1, 2))
                    1 -> listOf(BlockOffset(0, 1), BlockOffset(0, 2), BlockOffset(1, 1), BlockOffset(2, 1))
                    2 -> listOf(BlockOffset(1, 0), BlockOffset(1, 1), BlockOffset(1, 2), BlockOffset(2, 2))
                    else -> listOf(BlockOffset(0, 1), BlockOffset(1, 1), BlockOffset(2, 0), BlockOffset(2, 1))
                }
                TetrominoType.L -> when (r) {
                    0 -> listOf(BlockOffset(0, 2), BlockOffset(1, 0), BlockOffset(1, 1), BlockOffset(1, 2))
                    1 -> listOf(BlockOffset(0, 1), BlockOffset(1, 1), BlockOffset(2, 1), BlockOffset(2, 2))
                    2 -> listOf(BlockOffset(1, 0), BlockOffset(1, 1), BlockOffset(1, 2), BlockOffset(2, 0))
                    else -> listOf(BlockOffset(0, 0), BlockOffset(0, 1), BlockOffset(1, 1), BlockOffset(2, 1))
                }
            }
        }
    }

    val startingLevel: Int = when (difficulty) {
        DifficultyTier.EASY -> 1
        DifficultyTier.MEDIUM -> 3
        DifficultyTier.HARD -> 5
        DifficultyTier.EXTRA_HARD,
        DifficultyTier.ULTRA_HARD -> 8
    }

    private val grid: Array<Array<TetrominoType?>> = Array(ROWS) { arrayOfNulls(COLS) }
    private val bag: ArrayDeque<TetrominoType> = ArrayDeque()

    var activePiece: ActivePiece = ActivePiece(TetrominoType.T, 0, 3, 0)
        private set
    var nextType: TetrominoType = TetrominoType.I
        private set
    var holdType: TetrominoType? = null
        private set
    var canHold: Boolean = true
        private set
    var score: Long = 0L
        private set
    var bestScore: Long = 0L
        private set
    var linesCleared: Int = 0
        private set
    var level: Int = startingLevel
        private set
    var isPaused: Boolean = false
        private set
    var isGameOver: Boolean = false
        private set
    var lastClearedRows: List<Int> = emptyList()
        private set
    var lastClearLabel: String? = null
        private set
    var lastClearNonce: Int = 0
        private set
    var hardDropNonce: Int = 0
        private set

    private var dropAccumulatorMs: Long = 0L
    private var lockTimerMs: Long = 0L
    private var lockResetsUsed: Int = 0

    init {
        reset(keepBest = false)
    }

    fun dropIntervalMs(): Long {
        val raw = 800.0 * 0.82.pow((level - 1).coerceAtLeast(0))
        return raw.toLong().coerceAtLeast(80L)
    }

    fun reset(keepBest: Boolean = true) {
        if (!keepBest) bestScore = 0L
        for (r in 0 until ROWS) {
            for (c in 0 until COLS) {
                grid[r][c] = null
            }
        }
        bag.clear()
        score = 0L
        linesCleared = 0
        level = startingLevel
        holdType = null
        canHold = true
        isPaused = false
        isGameOver = false
        lastClearedRows = emptyList()
        lastClearLabel = null
        dropAccumulatorMs = 0L
        lockTimerMs = 0L
        lockResetsUsed = 0
        nextType = drawFromBag()
        spawnNextPiece()
    }

    fun cellAt(row: Int, col: Int): TetrominoType? {
        if (row !in 0 until ROWS || col !in 0 until COLS) return null
        return grid[row][col]
    }

    fun boardSnapshot(): List<List<TetrominoType?>> = grid.map { it.toList() }

    fun activeCells(): List<BlockOffset> =
        cellsFor(activePiece.type, activePiece.rotation).map {
            BlockOffset(activePiece.row + it.row, activePiece.col + it.col)
        }

    fun ghostRow(): Int {
        var r = activePiece.row
        while (isValidPlacement(activePiece.type, r + 1, activePiece.col, activePiece.rotation)) {
            r++
        }
        return r
    }

    fun ghostCells(): List<BlockOffset> {
        val gRow = ghostRow()
        return cellsFor(activePiece.type, activePiece.rotation).map {
            BlockOffset(gRow + it.row, activePiece.col + it.col)
        }
    }

    fun togglePause() {
        if (!isGameOver) isPaused = !isPaused
    }

    fun pause() {
        if (!isGameOver) isPaused = true
    }

    fun resume() {
        isPaused = false
    }

    fun moveLeft(): Boolean = tryShift(0, -1)

    fun moveRight(): Boolean = tryShift(0, 1)

    fun softDrop(): Boolean {
        if (isPaused || isGameOver) return false
        return if (tryShift(1, 0, resetLock = false)) {
            score += 1L
            updateBest()
            dropAccumulatorMs = 0L
            true
        } else {
            false
        }
    }

    fun hardDrop(): Int {
        if (isPaused || isGameOver) return 0
        val targetRow = ghostRow()
        val distance = (targetRow - activePiece.row).coerceAtLeast(0)
        activePiece = activePiece.copy(row = targetRow)
        if (distance > 0) {
            score += distance * 2L
            updateBest()
        }
        hardDropNonce++
        lockActivePiece()
        return distance
    }

    fun rotateCW(): Boolean = tryRotate(1)

    fun rotateCCW(): Boolean = tryRotate(-1)

    fun holdPiece(): Boolean {
        if (isPaused || isGameOver || !canHold) return false
        val currentType = activePiece.type
        val existingHold = holdType
        holdType = currentType
        canHold = false
        dropAccumulatorMs = 0L
        lockTimerMs = 0L
        lockResetsUsed = 0

        if (existingHold == null) {
            spawnNextPiece()
        } else {
            spawnPiece(existingHold)
        }
        return true
    }

    /**
     * Advances gravity and lock delay deterministically by [dtMs] milliseconds.
     */
    fun step(dtMs: Long) {
        if (isPaused || isGameOver || dtMs <= 0L) return
        val interval = dropIntervalMs()
        val grounded = !isValidPlacement(activePiece.type, activePiece.row + 1, activePiece.col, activePiece.rotation)

        if (grounded) {
            lockTimerMs += dtMs
            if (lockTimerMs >= LOCK_DELAY_MS) {
                lockActivePiece()
            }
            return
        }

        lockTimerMs = 0L
        dropAccumulatorMs += dtMs
        while (dropAccumulatorMs >= interval && !isGameOver) {
            dropAccumulatorMs -= interval
            if (!tryShift(1, 0, resetLock = false)) {
                break
            }
        }
    }

    internal fun setCellForTest(row: Int, col: Int, type: TetrominoType?) {
        grid[row][col] = type
    }

    internal fun setActivePieceForTest(type: TetrominoType, row: Int, col: Int, rotation: Int = 0) {
        activePiece = ActivePiece(type, row, col, rotation)
        lockTimerMs = 0L
        dropAccumulatorMs = 0L
    }

    private fun tryShift(dRow: Int, dCol: Int, resetLock: Boolean = true): Boolean {
        if (isPaused || isGameOver) return false
        val newRow = activePiece.row + dRow
        val newCol = activePiece.col + dCol
        if (!isValidPlacement(activePiece.type, newRow, newCol, activePiece.rotation)) {
            return false
        }
        activePiece = activePiece.copy(row = newRow, col = newCol)
        if (resetLock && lockTimerMs > 0L && lockResetsUsed < MAX_LOCK_RESETS) {
            lockTimerMs = 0L
            lockResetsUsed++
        }
        return true
    }

    private fun tryRotate(delta: Int): Boolean {
        if (isPaused || isGameOver) return false
        if (activePiece.type == TetrominoType.O) return true
        val newRot = ((activePiece.rotation + delta) % 4 + 4) % 4
        for (kick in KICK_OFFSETS) {
            val testRow = activePiece.row + kick.row
            val testCol = activePiece.col + kick.col
            if (isValidPlacement(activePiece.type, testRow, testCol, newRot)) {
                activePiece = activePiece.copy(row = testRow, col = testCol, rotation = newRot)
                if (lockTimerMs > 0L && lockResetsUsed < MAX_LOCK_RESETS) {
                    lockTimerMs = 0L
                    lockResetsUsed++
                }
                return true
            }
        }
        return false
    }

    private fun lockActivePiece() {
        for (cell in activeCells()) {
            if (cell.row in 0 until ROWS && cell.col in 0 until COLS) {
                grid[cell.row][cell.col] = activePiece.type
            }
        }

        val clearedIndices = mutableListOf<Int>()
        for (r in 0 until ROWS) {
            if (grid[r].all { it != null }) {
                clearedIndices.add(r)
            }
        }

        if (clearedIndices.isNotEmpty()) {
            lastClearedRows = clearedIndices.toList()
            lastClearLabel = when (clearedIndices.size) {
                1 -> "Single"
                2 -> "Double"
                3 -> "Triple"
                else -> "TETRIS!"
            }
            lastClearNonce++

            val linePoints = when (clearedIndices.size) {
                1 -> 100L
                2 -> 300L
                3 -> 500L
                else -> 800L
            } * level
            score += linePoints
            updateBest()

            linesCleared += clearedIndices.size
            level = startingLevel + (linesCleared / LINES_PER_LEVEL)

            // Collapse non-full rows downward.
            var writeRow = ROWS - 1
            for (readRow in ROWS - 1 downTo 0) {
                if (readRow !in clearedIndices) {
                    if (writeRow != readRow) {
                        for (c in 0 until COLS) {
                            grid[writeRow][c] = grid[readRow][c]
                        }
                    }
                    writeRow--
                }
            }
            while (writeRow >= 0) {
                for (c in 0 until COLS) {
                    grid[writeRow][c] = null
                }
                writeRow--
            }
        }

        canHold = true
        lockTimerMs = 0L
        lockResetsUsed = 0
        dropAccumulatorMs = 0L
        spawnNextPiece()
    }

    private fun spawnNextPiece() {
        val typeToSpawn = nextType
        nextType = drawFromBag()
        spawnPiece(typeToSpawn)
    }

    private fun spawnPiece(type: TetrominoType) {
        val startCol = (COLS - 4) / 2
        val startRow = if (type == TetrominoType.I) -1 else 0
        activePiece = ActivePiece(type, startRow, startCol, 0)
        if (!isValidPlacement(type, startRow, startCol, 0)) {
            isGameOver = true
        }
    }

    private fun isValidPlacement(type: TetrominoType, row: Int, col: Int, rotation: Int): Boolean {
        for (offset in cellsFor(type, rotation)) {
            val r = row + offset.row
            val c = col + offset.col
            if (c !in 0 until COLS) return false
            if (r >= ROWS) return false
            if (r >= 0 && grid[r][c] != null) return false
        }
        return true
    }

    private fun drawFromBag(): TetrominoType {
        if (bag.isEmpty()) {
            val nextBag = TetrominoType.entries.toMutableList()
            nextBag.shuffle(random)
            bag.addAll(nextBag)
        }
        return bag.removeFirst()
    }

    private fun updateBest() {
        if (score > bestScore) bestScore = score
    }
}
