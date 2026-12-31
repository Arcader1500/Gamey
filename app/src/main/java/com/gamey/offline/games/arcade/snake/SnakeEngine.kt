package com.gamey.offline.games.arcade.snake

import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.core.engine.physics.InputBuffer
import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

/**
 * Difficulty-scaled parameters for a Snake session.
 */
data class SnakeConfig(
    val difficulty: DifficultyTier,
    val rows: Int,
    val cols: Int,
    val initialTickMs: Long,
    val minTickMs: Long,
    val speedStepMs: Long,
    val wrapAround: Boolean,
    val obstacleCount: Int
) {
    companion object {
        fun forDifficulty(difficulty: DifficultyTier): SnakeConfig = when (difficulty) {
            DifficultyTier.EASY -> SnakeConfig(
                difficulty = difficulty,
                rows = 24,
                cols = 24,
                initialTickMs = 220L,
                minTickMs = 220L,
                speedStepMs = 0L,
                wrapAround = true,
                obstacleCount = 0
            )
            DifficultyTier.MEDIUM -> SnakeConfig(
                difficulty = difficulty,
                rows = 20,
                cols = 20,
                initialTickMs = 140L,
                minTickMs = 140L,
                speedStepMs = 0L,
                wrapAround = false,
                obstacleCount = 0
            )
            DifficultyTier.HARD -> SnakeConfig(
                difficulty = difficulty,
                rows = 20,
                cols = 20,
                initialTickMs = 85L,
                minTickMs = 85L,
                speedStepMs = 0L,
                wrapAround = false,
                obstacleCount = 12
            )
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> SnakeConfig(
                difficulty = DifficultyTier.EXTRA_HARD,
                rows = 18,
                cols = 18,
                initialTickMs = 120L,
                minTickMs = 45L,
                speedStepMs = 2L,
                wrapAround = false,
                obstacleCount = 14
            )
        }
    }
}

enum class SnakeStatus {
    READY,
    RUNNING,
    PAUSED,
    GAME_OVER,
    WON
}

/**
 * Immutable UI snapshot of the current Snake game state.
 */
data class SnakeSnapshot(
    val difficulty: DifficultyTier,
    val rows: Int,
    val cols: Int,
    val snake: List<CellPos>,
    val head: CellPos,
    val direction: GridDirection,
    val food: CellPos?,
    val obstacles: Set<CellPos>,
    val score: Long,
    val applesEaten: Int,
    val tickIntervalMs: Long,
    val wrapAround: Boolean,
    val status: SnakeStatus
)

/**
 * Pure-Kotlin Snake simulation engine.
 *
 * Maintains an [ArrayDeque] of [CellPos] paired with a [HashSet] for O(1) self-collision
 * detection and uses [InputBuffer] (capacity 2) to buffer rapid consecutive turns.
 */
class SnakeEngine(
    val difficulty: DifficultyTier,
    seed: Long = System.currentTimeMillis(),
    private val foodProvider: ((openCells: List<CellPos>) -> CellPos?)? = null
) {
    val config: SnakeConfig = SnakeConfig.forDifficulty(difficulty)

    private var random: Random = Random(seed)
    private val body = ArrayDeque<CellPos>()
    private val bodySet = HashSet<CellPos>()
    private val obstacles = HashSet<CellPos>()
    private val inputBuffer = InputBuffer<GridDirection>(capacity = 2)

    private var currentDirection: GridDirection = GridDirection.RIGHT
    private var food: CellPos? = null
    private var score: Long = 0L
    private var applesEaten: Int = 0
    private var tickIntervalMs: Long = config.initialTickMs
    private var status: SnakeStatus = SnakeStatus.READY

    init {
        reset(seed)
    }

    fun snapshot(): SnakeSnapshot = SnakeSnapshot(
        difficulty = difficulty,
        rows = config.rows,
        cols = config.cols,
        snake = body.toList(),
        head = body.first(),
        direction = currentDirection,
        food = food,
        obstacles = obstacles.toSet(),
        score = score,
        applesEaten = applesEaten,
        tickIntervalMs = tickIntervalMs,
        wrapAround = config.wrapAround,
        status = status
    )

    fun start() {
        if (status == SnakeStatus.READY || status == SnakeStatus.PAUSED) {
            status = SnakeStatus.RUNNING
        }
    }

    fun pause() {
        if (status == SnakeStatus.RUNNING) {
            status = SnakeStatus.PAUSED
        }
    }

    fun resume() {
        if (status == SnakeStatus.PAUSED) {
            status = SnakeStatus.RUNNING
        }
    }

    fun togglePause() {
        when (status) {
            SnakeStatus.RUNNING -> status = SnakeStatus.PAUSED
            SnakeStatus.PAUSED, SnakeStatus.READY -> status = SnakeStatus.RUNNING
            else -> Unit
        }
    }

    fun reset(seed: Long = System.currentTimeMillis()): SnakeSnapshot {
        random = Random(seed)
        body.clear()
        bodySet.clear()
        obstacles.clear()
        inputBuffer.clear()

        currentDirection = GridDirection.RIGHT
        score = 0L
        applesEaten = 0
        tickIntervalMs = config.initialTickMs
        status = SnakeStatus.READY

        val centerRow = config.rows / 2
        val centerCol = config.cols / 2
        val initialSegments = listOf(
            CellPos(centerRow, centerCol),
            CellPos(centerRow, centerCol - 1),
            CellPos(centerRow, centerCol - 2)
        )
        for (segment in initialSegments) {
            body.addLast(segment)
            bodySet.add(segment)
        }

        if (config.obstacleCount > 0) {
            buildObstacles(centerRow, centerCol)
        }

        food = spawnFood()
        return snapshot()
    }

    /**
     * Queues a cardinal direction change into the 2-slot [InputBuffer].
     * Rejects diagonals, reversals, and consecutive duplicates.
     */
    fun queueDirection(direction: GridDirection): Boolean {
        if (direction.isDiagonal) return false
        if (status == SnakeStatus.GAME_OVER || status == SnakeStatus.WON) return false

        val reference = inputBuffer.peekLast() ?: currentDirection
        if (direction == reference || direction == reference.opposite) {
            return false
        }

        val accepted = inputBuffer.enqueue(direction, dropConsecutiveDuplicates = true)
        if (accepted && status == SnakeStatus.READY) {
            status = SnakeStatus.RUNNING
        }
        return accepted
    }

    /**
     * Advances the simulation by a single fixed grid tick.
     */
    fun step(): SnakeSnapshot {
        if (status != SnakeStatus.RUNNING) {
            return snapshot()
        }

        val buffered = inputBuffer.poll()
        if (buffered != null && !buffered.isDiagonal && buffered != currentDirection.opposite) {
            currentDirection = buffered
        }

        val head = body.first()
        var nextPos = head + currentDirection

        if (config.wrapAround) {
            nextPos = CellPos(
                row = (nextPos.row + config.rows) % config.rows,
                col = (nextPos.col + config.cols) % config.cols
            )
        } else if (nextPos.row !in 0 until config.rows || nextPos.col !in 0 until config.cols) {
            status = SnakeStatus.GAME_OVER
            return snapshot()
        }

        if (nextPos in obstacles) {
            status = SnakeStatus.GAME_OVER
            return snapshot()
        }

        val willEat = (nextPos == food)
        val tail = body.last()
        val hitsSelf = nextPos in bodySet && (willEat || nextPos != tail)
        if (hitsSelf) {
            status = SnakeStatus.GAME_OVER
            return snapshot()
        }

        if (!willEat) {
            val removedTail = body.removeLast()
            bodySet.remove(removedTail)
        }

        body.addFirst(nextPos)
        bodySet.add(nextPos)

        if (willEat) {
            applesEaten++
            score += 10L * difficulty.level
            tickIntervalMs = (tickIntervalMs - config.speedStepMs).coerceAtLeast(config.minTickMs)
            val nextFood = spawnFood()
            food = nextFood
            if (nextFood == null) {
                status = SnakeStatus.WON
            }
        }

        return snapshot()
    }

    private fun buildObstacles(centerRow: Int, centerCol: Int) {
        val candidates = ArrayList<CellPos>()
        // Place symmetrical pillar clusters leaving spawn row/column open
        val rowOffsets = listOf(4, config.rows - 5)
        val colOffsets = listOf(4, config.cols - 5)
        for (r in rowOffsets) {
            for (c in colOffsets) {
                candidates.add(CellPos(r, c))
                candidates.add(CellPos(r, c + if (c < centerCol) 1 else -1))
                candidates.add(CellPos(r + if (r < centerRow) 1 else -1, c))
            }
        }
        // Optional center-vertical gates for Extra Hard
        if (config.obstacleCount > 12) {
            candidates.add(CellPos(2, centerCol))
            candidates.add(CellPos(config.rows - 3, centerCol))
            candidates.add(CellPos(centerRow, 2))
            candidates.add(CellPos(centerRow, config.cols - 3))
        }

        val safeZone = HashSet<CellPos>()
        for (dr in -2..2) {
            for (dc in -4..4) {
                safeZone.add(CellPos(centerRow + dr, centerCol + dc))
            }
        }

        for (pos in candidates) {
            if (obstacles.size >= config.obstacleCount) break
            if (pos.row in 1 until config.rows - 1 &&
                pos.col in 1 until config.cols - 1 &&
                pos !in safeZone &&
                pos !in bodySet
            ) {
                obstacles.add(pos)
            }
        }
    }

    private fun spawnFood(): CellPos? {
        val openCells = ArrayList<CellPos>(config.rows * config.cols - bodySet.size - obstacles.size)
        for (r in 0 until config.rows) {
            for (c in 0 until config.cols) {
                val pos = CellPos(r, c)
                if (pos !in bodySet && pos !in obstacles) {
                    openCells.add(pos)
                }
            }
        }
        if (openCells.isEmpty()) return null
        foodProvider?.let { provider ->
            val provided = provider(openCells)
            if (provided != null && provided !in bodySet && provided !in obstacles) {
                return provided
            }
        }
        return openCells[random.nextInt(openCells.size)]
    }
}
