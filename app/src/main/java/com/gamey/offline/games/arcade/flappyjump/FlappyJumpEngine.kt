package com.gamey.offline.games.arcade.flappyjump

import com.gamey.offline.core.engine.physics.Aabb
import com.gamey.offline.core.engine.physics.Circle
import com.gamey.offline.core.engine.physics.Collision2D
import com.gamey.offline.core.engine.physics.FixedTimestepAccumulator
import com.gamey.offline.core.engine.physics.Vec2
import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

data class FlappyConfig(
    val gravity: Float,
    val flapImpulse: Float,
    val pipeSpeed: Float,
    val gapHeight: Float,
    val pipeSpacing: Float,
    val pipeWidth: Float,
    val pipeDriftSpeed: Float
) {
    companion object {
        fun forDifficulty(difficulty: DifficultyTier): FlappyConfig = when (difficulty) {
            DifficultyTier.EASY -> FlappyConfig(
                gravity = 1.75f,
                flapImpulse = -0.62f,
                pipeSpeed = 0.34f,
                gapHeight = 0.31f,
                pipeSpacing = 0.62f,
                pipeWidth = 0.13f,
                pipeDriftSpeed = 0f
            )
            DifficultyTier.MEDIUM -> FlappyConfig(
                gravity = 2.05f,
                flapImpulse = -0.68f,
                pipeSpeed = 0.44f,
                gapHeight = 0.25f,
                pipeSpacing = 0.56f,
                pipeWidth = 0.13f,
                pipeDriftSpeed = 0f
            )
            DifficultyTier.HARD,
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> FlappyConfig(
                gravity = 2.25f,
                flapImpulse = -0.72f,
                pipeSpeed = 0.54f,
                gapHeight = 0.21f,
                pipeSpacing = 0.52f,
                pipeWidth = 0.13f,
                pipeDriftSpeed = 0.10f
            )
        }
    }
}

enum class FlappyStatus {
    READY,
    PLAYING,
    GAME_OVER
}

data class PipeObstacle(
    val x: Float,
    val gapCenterY: Float,
    val width: Float,
    val gapHeight: Float,
    val driftDirection: Float = 0f,
    val scored: Boolean = false
)

/**
 * Pure-Kotlin normalized-coordinate Flappy Jump engine.
 * Playfield spans x in [0, 1], y in [0, 1] (top = 0, bottom = 1).
 */
class FlappyJumpEngine(
    val difficulty: DifficultyTier,
    private val seed: Long? = null
) {
    val config: FlappyConfig = FlappyConfig.forDifficulty(difficulty)
    private val accumulator = FixedTimestepAccumulator(stepSeconds = 1.0 / 60.0)
    private var rng: Random = seed?.let { Random(it) } ?: Random.Default

    val birdX: Float = 0.26f
    val birdRadius: Float = 0.032f

    var birdY: Float = 0.46f
        private set

    var birdVelocityY: Float = 0f
        private set

    var score: Long = 0L
        private set

    var status: FlappyStatus = FlappyStatus.READY
        private set

    private var _pipes: MutableList<PipeObstacle> = mutableListOf()
    val pipes: List<PipeObstacle> get() = _pipes

    fun reset(newSeed: Long? = seed) {
        rng = newSeed?.let { Random(it) } ?: Random.Default
        accumulator.reset()
        birdY = 0.46f
        birdVelocityY = 0f
        score = 0L
        status = FlappyStatus.READY
        _pipes.clear()
    }

    fun flap() {
        if (status == FlappyStatus.GAME_OVER) return
        if (status == FlappyStatus.READY) {
            status = FlappyStatus.PLAYING
            spawnPipe(startX = 1.15f)
        }
        birdVelocityY = config.flapImpulse
    }

    fun advance(deltaSeconds: Double) {
        if (status != FlappyStatus.PLAYING) return
        accumulator.advance(deltaSeconds) { step ->
            stepSimulation(step.toFloat())
        }
    }

    internal fun stepSimulation(dt: Float) {
        if (status != FlappyStatus.PLAYING) return

        birdVelocityY += config.gravity * dt
        birdY += birdVelocityY * dt

        // Move and optionally drift pipes
        val minGapCenter = config.gapHeight * 0.5f + 0.12f
        val maxGapCenter = 1f - config.gapHeight * 0.5f - 0.14f

        for (i in _pipes.indices) {
            val p = _pipes[i]
            var nextCenter = p.gapCenterY
            var nextDrift = p.driftDirection
            if (config.pipeDriftSpeed > 0f) {
                nextCenter += nextDrift * config.pipeDriftSpeed * dt
                if (nextCenter < minGapCenter) {
                    nextCenter = minGapCenter
                    nextDrift = 1f
                } else if (nextCenter > maxGapCenter) {
                    nextCenter = maxGapCenter
                    nextDrift = -1f
                }
            }
            var nextScored = p.scored
            val nextX = p.x - config.pipeSpeed * dt
            if (!nextScored && nextX + p.width < birdX - birdRadius) {
                nextScored = true
                score++
            }
            _pipes[i] = p.copy(
                x = nextX,
                gapCenterY = nextCenter,
                driftDirection = nextDrift,
                scored = nextScored
            )
        }

        _pipes.removeAll { it.x + it.width < -0.1f }
        val rightmost = _pipes.maxOfOrNull { it.x } ?: 0f
        if (rightmost <= 1f - config.pipeSpacing) {
            spawnPipe(startX = rightmost + config.pipeSpacing)
        }

        if (checkCollision()) {
            status = FlappyStatus.GAME_OVER
        }
    }

    private fun checkCollision(): Boolean {
        if (birdY - birdRadius <= 0f || birdY + birdRadius >= 1f) {
            return true
        }
        val bird = Circle(Vec2(birdX, birdY), birdRadius)
        for (pipe in _pipes) {
            val gapTop = pipe.gapCenterY - pipe.gapHeight * 0.5f
            val gapBottom = pipe.gapCenterY + pipe.gapHeight * 0.5f
            if (gapTop > 0f) {
                val topBox = Aabb(pipe.x, 0f, pipe.x + pipe.width, gapTop)
                if (Collision2D.circleAabb(bird, topBox)) return true
            }
            if (gapBottom < 1f) {
                val bottomBox = Aabb(pipe.x, gapBottom, pipe.x + pipe.width, 1f)
                if (Collision2D.circleAabb(bird, bottomBox)) return true
            }
        }
        return false
    }

    private fun spawnPipe(startX: Float) {
        val margin = config.gapHeight * 0.5f + 0.14f
        val center = margin + rng.nextFloat() * (1f - margin * 2f)
        val driftDir = if (config.pipeDriftSpeed > 0f) {
            if (rng.nextBoolean()) 1f else -1f
        } else {
            0f
        }
        _pipes.add(
            PipeObstacle(
                x = startX,
                gapCenterY = center,
                width = config.pipeWidth,
                gapHeight = config.gapHeight,
                driftDirection = driftDir
            )
        )
    }
}
