package com.gamey.offline.games.arcade.pingpong

import com.gamey.offline.registry.DifficultyTier
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class PingPongStatus {
    SERVING,
    PLAYING,
    PAUSED,
    GAME_OVER
}

enum class PingPongSide {
    BOTTOM,
    TOP
}

data class TrailPoint(
    val x: Float,
    val y: Float
)

data class PingPongEvent(
    val paddleHitBottom: Boolean = false,
    val paddleHitTop: Boolean = false,
    val wallHit: Boolean = false,
    val scoredBottom: Boolean = false,
    val scoredTop: Boolean = false,
    val hitX: Float = 0f,
    val hitY: Float = 0f
) {
    val hasAny: Boolean
        get() = paddleHitBottom || paddleHitTop || wallHit || scoredBottom || scoredTop
}

/**
 * Pure Kotlin vertical Pong simulation on a normalized portrait arena
 * of [ARENA_WIDTH] x [ARENA_HEIGHT].
 * Bottom paddle is Player 1; top paddle is Bot (or Player 2 in Pass & Play).
 */
class PingPongEngine(
    val difficulty: DifficultyTier,
    val twoPlayerMode: Boolean = false,
    private val seed: Long = 42L
) {
    private val random = Random(seed)

    var status: PingPongStatus = PingPongStatus.SERVING
        private set

    var bottomScore: Int = 0
        private set

    var topScore: Int = 0
        private set

    var rally: Int = 0
        private set

    var bestRally: Int = 0
        private set

    var winner: PingPongSide? = null
        private set

    val paddleWidth: Float = when (difficulty) {
        DifficultyTier.EASY -> 0.27f
        DifficultyTier.MEDIUM -> 0.24f
        DifficultyTier.HARD -> 0.21f
        DifficultyTier.EXTRA_HARD,
        DifficultyTier.ULTRA_HARD -> 0.19f
    }

    var bottomPaddleX: Float = ARENA_WIDTH * 0.5f
        private set

    var topPaddleX: Float = ARENA_WIDTH * 0.5f
        private set

    var ballX: Float = ARENA_WIDTH * 0.5f
        private set

    var ballY: Float = ARENA_HEIGHT * 0.5f
        private set

    var ballVx: Float = 0f
        private set

    var ballVy: Float = 0f
        private set

    var serveTimer: Float = SERVE_DELAY_SECONDS
        private set

    var nextServer: PingPongSide = PingPongSide.BOTTOM
        private set

    private val _trail = ArrayDeque<TrailPoint>(MAX_TRAIL_POINTS + 1)
    val trail: List<TrailPoint>
        get() = _trail.toList()

    private var statusBeforePause: PingPongStatus = PingPongStatus.SERVING
    private var aiDecisionTimer: Float = 0f
    private var aiTargetX: Float = ARENA_WIDTH * 0.5f
    private var aiErrorOffset: Float = 0f

    init {
        reset()
    }

    fun reset() {
        bottomScore = 0
        topScore = 0
        rally = 0
        bestRally = 0
        winner = null
        bottomPaddleX = ARENA_WIDTH * 0.5f
        topPaddleX = ARENA_WIDTH * 0.5f
        nextServer = PingPongSide.BOTTOM
        aiDecisionTimer = 0f
        aiTargetX = ARENA_WIDTH * 0.5f
        aiErrorOffset = 0f
        prepareServe(nextServer)
    }

    fun togglePause() {
        setPaused(status != PingPongStatus.PAUSED)
    }

    fun setPaused(paused: Boolean) {
        if (status == PingPongStatus.GAME_OVER) return
        if (paused && status != PingPongStatus.PAUSED) {
            statusBeforePause = status
            status = PingPongStatus.PAUSED
        } else if (!paused && status == PingPongStatus.PAUSED) {
            status = statusBeforePause
        }
    }

    fun moveBottomPaddle(targetX: Float) {
        val halfW = paddleWidth * 0.5f
        bottomPaddleX = targetX.coerceIn(halfW, ARENA_WIDTH - halfW)
    }

    fun moveTopPaddle(targetX: Float) {
        val halfW = paddleWidth * 0.5f
        topPaddleX = targetX.coerceIn(halfW, ARENA_WIDTH - halfW)
    }

    /**
     * Advances the simulation by [dtSeconds]. Safe against frame hitches.
     */
    fun advance(dtSeconds: Double): PingPongEvent {
        if (status == PingPongStatus.PAUSED || status == PingPongStatus.GAME_OVER) {
            return PingPongEvent()
        }

        val clampedDt = dtSeconds.coerceIn(0.0, MAX_FRAME_DT).toFloat()
        if (clampedDt <= 0f) return PingPongEvent()

        if (status == PingPongStatus.SERVING) {
            if (!twoPlayerMode) {
                updateAiPaddle(clampedDt)
            }
            serveTimer -= clampedDt
            if (serveTimer <= 0f) {
                launchServe(nextServer)
            }
            return PingPongEvent()
        }

        val steps = max(MIN_SUBSTEPS, (clampedDt / MAX_SUBSTEP_DT).toInt() + 1)
        val subDt = clampedDt / steps

        var paddleHitBottom = false
        var paddleHitTop = false
        var wallHit = false
        var scoredBottom = false
        var scoredTop = false
        var hitX = ballX
        var hitY = ballY

        repeat(steps) {
            if (status != PingPongStatus.PLAYING) return@repeat

            if (!twoPlayerMode) {
                updateAiPaddle(subDt)
            }

            ballX += ballVx * subDt
            ballY += ballVy * subDt

            // Side wall bounces
            if (ballX - BALL_RADIUS <= 0f) {
                ballX = BALL_RADIUS
                ballVx = abs(ballVx)
                wallHit = true
                hitX = ballX
                hitY = ballY
            } else if (ballX + BALL_RADIUS >= ARENA_WIDTH) {
                ballX = ARENA_WIDTH - BALL_RADIUS
                ballVx = -abs(ballVx)
                wallHit = true
                hitX = ballX
                hitY = ballY
            }

            // Bottom paddle collision (moving downward)
            val bottomTopEdge = BOTTOM_PADDLE_Y - PADDLE_HEIGHT * 0.5f
            if (ballVy > 0f &&
                ballY + BALL_RADIUS >= bottomTopEdge &&
                ballY - BALL_RADIUS <= BOTTOM_PADDLE_Y + PADDLE_HEIGHT * 0.5f
            ) {
                val halfW = paddleWidth * 0.5f + BALL_RADIUS * 0.65f
                if (abs(ballX - bottomPaddleX) <= halfW) {
                    val hitOffset = ((ballX - bottomPaddleX) / (paddleWidth * 0.5f)).coerceIn(-1f, 1f)
                    ballY = bottomTopEdge - BALL_RADIUS
                    deflectFromPaddle(hitOffset = hitOffset, sendUpward = true)
                    paddleHitBottom = true
                    hitX = ballX
                    hitY = bottomTopEdge
                    onVolleyHit()
                }
            }

            // Top paddle collision (moving upward)
            val topBottomEdge = TOP_PADDLE_Y + PADDLE_HEIGHT * 0.5f
            if (ballVy < 0f &&
                ballY - BALL_RADIUS <= topBottomEdge &&
                ballY + BALL_RADIUS >= TOP_PADDLE_Y - PADDLE_HEIGHT * 0.5f
            ) {
                val halfW = paddleWidth * 0.5f + BALL_RADIUS * 0.65f
                if (abs(ballX - topPaddleX) <= halfW) {
                    val hitOffset = ((ballX - topPaddleX) / (paddleWidth * 0.5f)).coerceIn(-1f, 1f)
                    ballY = topBottomEdge + BALL_RADIUS
                    deflectFromPaddle(hitOffset = hitOffset, sendUpward = false)
                    paddleHitTop = true
                    hitX = ballX
                    hitY = topBottomEdge
                    onVolleyHit()
                }
            }

            // Goal detection
            if (ballY < -BALL_RADIUS) {
                hitX = ballX.coerceIn(0f, ARENA_WIDTH)
                hitY = 0f
                scoredBottom = true
                onPointScored(PingPongSide.BOTTOM)
            } else if (ballY > ARENA_HEIGHT + BALL_RADIUS) {
                hitX = ballX.coerceIn(0f, ARENA_WIDTH)
                hitY = ARENA_HEIGHT
                scoredTop = true
                onPointScored(PingPongSide.TOP)
            }
        }

        if (status == PingPongStatus.PLAYING) {
            recordTrailPoint()
        }

        return PingPongEvent(
            paddleHitBottom = paddleHitBottom,
            paddleHitTop = paddleHitTop,
            wallHit = wallHit,
            scoredBottom = scoredBottom,
            scoredTop = scoredTop,
            hitX = hitX,
            hitY = hitY
        )
    }

    private fun onVolleyHit() {
        rally++
        if (rally > bestRally) {
            bestRally = rally
        }
    }

    private fun deflectFromPaddle(hitOffset: Float, sendUpward: Boolean) {
        val currentSpeed = hypot(ballVx, ballVy)
        val nextSpeed = min(MAX_BALL_SPEED, currentSpeed * SPEED_RAMP_FACTOR)
        val angle = hitOffset * MAX_DEFLECTION_RADIANS
        ballVx = sin(angle) * nextSpeed
        val vyMag = cos(angle) * nextSpeed
        ballVy = if (sendUpward) -abs(vyMag) else abs(vyMag)
    }

    private fun onPointScored(scorer: PingPongSide) {
        if (scorer == PingPongSide.BOTTOM) {
            bottomScore++
            nextServer = PingPongSide.TOP
        } else {
            topScore++
            nextServer = PingPongSide.BOTTOM
        }
        rally = 0
        _trail.clear()

        if (bottomScore >= TARGET_SCORE) {
            winner = PingPongSide.BOTTOM
            status = PingPongStatus.GAME_OVER
            ballVx = 0f
            ballVy = 0f
        } else if (topScore >= TARGET_SCORE) {
            winner = PingPongSide.TOP
            status = PingPongStatus.GAME_OVER
            ballVx = 0f
            ballVy = 0f
        } else {
            prepareServe(nextServer)
        }
    }

    private fun prepareServe(server: PingPongSide) {
        nextServer = server
        ballX = ARENA_WIDTH * 0.5f
        ballY = ARENA_HEIGHT * 0.5f
        ballVx = 0f
        ballVy = 0f
        serveTimer = SERVE_DELAY_SECONDS
        _trail.clear()
        status = PingPongStatus.SERVING
    }

    private fun launchServe(toward: PingPongSide) {
        val baseSpeed = when (difficulty) {
            DifficultyTier.EASY -> 0.92f
            DifficultyTier.MEDIUM -> 1.08f
            DifficultyTier.HARD -> 1.20f
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> 1.32f
        }
        val angleDeg = (random.nextFloat() * 34f) - 17f
        val angle = angleDeg * (PI.toFloat() / 180f)
        ballVx = sin(angle) * baseSpeed
        val dirY = if (toward == PingPongSide.BOTTOM) 1f else -1f
        ballVy = cos(angle) * baseSpeed * dirY
        status = PingPongStatus.PLAYING
    }

    private fun updateAiPaddle(dt: Float) {
        val maxSpeed: Float
        val decisionInterval: Float
        val maxError: Float
        val predictive: Boolean

        when (difficulty) {
            DifficultyTier.EASY -> {
                maxSpeed = 0.62f
                decisionInterval = 0.24f
                maxError = 0.085f
                predictive = false
            }
            DifficultyTier.MEDIUM -> {
                maxSpeed = 0.92f
                decisionInterval = 0.14f
                maxError = 0.052f
                predictive = false
            }
            DifficultyTier.HARD -> {
                maxSpeed = 1.28f
                decisionInterval = 0.08f
                maxError = 0.028f
                predictive = true
            }
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> {
                maxSpeed = 1.65f
                decisionInterval = 0.04f
                maxError = 0.012f
                predictive = true
            }
        }

        aiDecisionTimer -= dt
        if (aiDecisionTimer <= 0f) {
            aiDecisionTimer = decisionInterval
            aiErrorOffset = (random.nextFloat() * 2f - 1f) * maxError
            aiTargetX = if (status == PingPongStatus.SERVING) {
                ARENA_WIDTH * 0.5f
            } else if (ballVy < 0f) {
                if (predictive) predictBallXAtTop() + aiErrorOffset else ballX + aiErrorOffset
            } else {
                // Drift back toward center when ball moves away
                ARENA_WIDTH * 0.5f + (ballX - ARENA_WIDTH * 0.5f) * 0.28f
            }
        }

        val halfW = paddleWidth * 0.5f
        val clampedTarget = aiTargetX.coerceIn(halfW, ARENA_WIDTH - halfW)
        val delta = clampedTarget - topPaddleX
        val maxMove = maxSpeed * dt
        topPaddleX = when {
            abs(delta) <= maxMove -> clampedTarget
            delta > 0f -> topPaddleX + maxMove
            else -> topPaddleX - maxMove
        }.coerceIn(halfW, ARENA_WIDTH - halfW)
    }

    private fun predictBallXAtTop(): Float {
        if (ballVy >= -1e-4f) return ballX
        val timeToTop = (TOP_PADDLE_Y + PADDLE_HEIGHT * 0.5f - ballY) / ballVy
        if (timeToTop <= 0f) return ballX
        var projected = ballX + ballVx * timeToTop
        val minX = BALL_RADIUS
        val maxX = ARENA_WIDTH - BALL_RADIUS
        val span = maxX - minX
        while (projected < minX || projected > maxX) {
            if (projected < minX) projected = minX + (minX - projected)
            if (projected > maxX) projected = maxX - (projected - maxX)
            if (span <= 0f) break
        }
        return projected
    }

    private fun recordTrailPoint() {
        _trail.addLast(TrailPoint(ballX, ballY))
        while (_trail.size > MAX_TRAIL_POINTS) {
            _trail.removeFirst()
        }
    }

    companion object {
        const val ARENA_WIDTH = 1.0f
        const val ARENA_HEIGHT = 1.6f
        const val TARGET_SCORE = 7

        const val BALL_RADIUS = 0.026f
        const val PADDLE_HEIGHT = 0.032f
        const val BOTTOM_PADDLE_Y = 1.48f
        const val TOP_PADDLE_Y = 0.12f

        const val MAX_BALL_SPEED = 2.45f
        const val SPEED_RAMP_FACTOR = 1.045f
        const val MAX_DEFLECTION_RADIANS = 1.02f // ~58 degrees

        const val SERVE_DELAY_SECONDS = 0.85f
        const val MAX_TRAIL_POINTS = 12

        private const val MAX_FRAME_DT = 0.05
        private const val MAX_SUBSTEP_DT = 1f / 240f
        private const val MIN_SUBSTEPS = 3
    }
}
