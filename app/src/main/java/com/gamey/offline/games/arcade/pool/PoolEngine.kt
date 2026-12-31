package com.gamey.offline.games.arcade.pool

import com.gamey.offline.registry.DifficultyTier
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

enum class PoolStatus {
    READY,
    MOVING,
    WON
}

data class PoolBall(
    val id: Int,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var pocketed: Boolean = false,
    val isCue: Boolean = false
)

data class PoolPocket(
    val x: Float,
    val y: Float,
    val radius: Float,
    val isCorner: Boolean
)

data class PocketEvent(
    val ballId: Int,
    val isCue: Boolean,
    val pocketX: Float,
    val pocketY: Float
)

data class AimPreview(
    val hitX: Float,
    val hitY: Float,
    val targetBallId: Int?,
    val objectDirX: Float = 0f,
    val objectDirY: Float = 0f
)

/**
 * Pure Kotlin fixed-timestep 2D billiards physics engine on a normalized
 * portrait table of [TABLE_WIDTH] x [TABLE_HEIGHT].
 */
class PoolEngine(val difficulty: DifficultyTier) {

    var status: PoolStatus = PoolStatus.READY
        private set

    var shots: Int = 0
        private set

    var fouls: Int = 0
        private set

    var score: Long = 0L
        private set

    var combo: Int = 0
        private set

    var pocketedCount: Int = 0
        private set

    var scratchFlashCount: Int = 0
        private set

    val pockets: List<PoolPocket> = listOf(
        PoolPocket(x = 0.0f, y = 0.0f, radius = CORNER_POCKET_RADIUS, isCorner = true),
        PoolPocket(x = TABLE_WIDTH, y = 0.0f, radius = CORNER_POCKET_RADIUS, isCorner = true),
        PoolPocket(x = -0.008f, y = TABLE_HEIGHT * 0.5f, radius = SIDE_POCKET_RADIUS, isCorner = false),
        PoolPocket(x = TABLE_WIDTH + 0.008f, y = TABLE_HEIGHT * 0.5f, radius = SIDE_POCKET_RADIUS, isCorner = false),
        PoolPocket(x = 0.0f, y = TABLE_HEIGHT, radius = CORNER_POCKET_RADIUS, isCorner = true),
        PoolPocket(x = TABLE_WIDTH, y = TABLE_HEIGHT, radius = CORNER_POCKET_RADIUS, isCorner = true)
    )

    var balls: List<PoolBall> = emptyList()
        private set

    val cueBall: PoolBall
        get() = balls.first { it.isCue }

    val objectBallCount: Int
        get() = balls.count { !it.isCue }

    val remainingObjectBalls: Int
        get() = balls.count { !it.isCue && !it.pocketed }

    val isMoving: Boolean
        get() = balls.any { !it.pocketed && (abs(it.vx) > 0f || abs(it.vy) > 0f) }

    private var ballsPocketedThisShot: Int = 0
    private var scratchedThisShot: Boolean = false

    init {
        reset()
    }

    fun reset() {
        status = PoolStatus.READY
        shots = 0
        fouls = 0
        score = 0L
        combo = 0
        pocketedCount = 0
        scratchFlashCount = 0
        ballsPocketedThisShot = 0
        scratchedThisShot = false
        balls = buildRack(difficulty)
    }

    /**
     * Launches the cue ball in the normalized direction ([dirX], [dirY])
     * with power clamped to `[0f, 1f]`.
     */
    fun shoot(dirX: Float, dirY: Float, power: Float): Boolean {
        if (status != PoolStatus.READY) return false
        val cue = cueBall
        if (cue.pocketed) return false

        val len = hypot(dirX, dirY)
        if (len < 1e-4f) return false

        val clampedPower = power.coerceIn(0f, 1f)
        if (clampedPower < MIN_SHOT_POWER) return false

        val nx = dirX / len
        val ny = dirY / len
        val speed = MIN_SHOT_SPEED + clampedPower * (MAX_SHOT_SPEED - MIN_SHOT_SPEED)
        cue.vx = nx * speed
        cue.vy = ny * speed

        shots++
        ballsPocketedThisShot = 0
        scratchedThisShot = false
        status = PoolStatus.MOVING
        return true
    }

    /**
     * Advances the physics simulation by [dtSeconds] using fixed substeps
     * to prevent tunneling and ensure elastic collision stability.
     */
    fun advance(dtSeconds: Double): List<PocketEvent> {
        if (status != PoolStatus.MOVING) return emptyList()

        val clampedDt = dtSeconds.coerceIn(0.0, MAX_FRAME_DT)
        if (clampedDt <= 0.0) return emptyList()

        val steps = max(MIN_SUBSTEPS, (clampedDt / MAX_SUBSTEP_DT).toInt() + 1)
        val subDt = (clampedDt / steps).toFloat()
        val events = mutableListOf<PocketEvent>()

        repeat(steps) {
            stepPhysics(subDt, events)
        }

        if (!isMoving) {
            finishShot()
        }

        return events
    }

    /**
     * Computes an analytical ray-circle preview from the cue ball along ([dirX], [dirY])
     * to show the ghost cue ball and first object ball deflection direction.
     */
    fun computeAimPreview(dirX: Float, dirY: Float): AimPreview? {
        val cue = cueBall
        if (cue.pocketed) return null
        val len = hypot(dirX, dirY)
        if (len < 1e-4f) return null

        val dx = dirX / len
        val dy = dirY / len

        // Distance to nearest cushion wall
        var bestT = Float.MAX_VALUE
        if (dx > 1e-5f) {
            val t = (TABLE_WIDTH - BALL_RADIUS - cue.x) / dx
            if (t > 0f && t < bestT) bestT = t
        } else if (dx < -1e-5f) {
            val t = (BALL_RADIUS - cue.x) / dx
            if (t > 0f && t < bestT) bestT = t
        }
        if (dy > 1e-5f) {
            val t = (TABLE_HEIGHT - BALL_RADIUS - cue.y) / dy
            if (t > 0f && t < bestT) bestT = t
        } else if (dy < -1e-5f) {
            val t = (BALL_RADIUS - cue.y) / dy
            if (t > 0f && t < bestT) bestT = t
        }

        val combinedRadius = BALL_RADIUS * 2f
        val combinedRadiusSq = combinedRadius * combinedRadius
        var hitBall: PoolBall? = null

        for (ball in balls) {
            if (ball.isCue || ball.pocketed) continue
            val fx = ball.x - cue.x
            val fy = ball.y - cue.y
            val proj = fx * dx + fy * dy
            if (proj <= 0f) continue

            val distSq = fx * fx + fy * fy - proj * proj
            if (distSq >= combinedRadiusSq) continue

            val thc = sqrt(max(0f, combinedRadiusSq - distSq))
            val t = proj - thc
            if (t >= 0f && t < bestT) {
                bestT = t
                hitBall = ball
            }
        }

        val hitX = (cue.x + dx * bestT).coerceIn(BALL_RADIUS, TABLE_WIDTH - BALL_RADIUS)
        val hitY = (cue.y + dy * bestT).coerceIn(BALL_RADIUS, TABLE_HEIGHT - BALL_RADIUS)

        return if (hitBall != null) {
            val odx = hitBall.x - hitX
            val ody = hitBall.y - hitY
            val olen = hypot(odx, ody).coerceAtLeast(1e-4f)
            AimPreview(
                hitX = hitX,
                hitY = hitY,
                targetBallId = hitBall.id,
                objectDirX = odx / olen,
                objectDirY = ody / olen
            )
        } else {
            AimPreview(hitX = hitX, hitY = hitY, targetBallId = null)
        }
    }

    private fun stepPhysics(dt: Float, events: MutableList<PocketEvent>) {
        // 1. Integrate positions
        for (ball in balls) {
            if (ball.pocketed) continue
            ball.x += ball.vx * dt
            ball.y += ball.vy * dt
        }

        // 2. Check pocket capture
        for (ball in balls) {
            if (ball.pocketed) continue
            val pocket = findCapturingPocket(ball.x, ball.y)
            if (pocket != null) {
                ball.pocketed = true
                ball.vx = 0f
                ball.vy = 0f
                ball.x = pocket.x
                ball.y = pocket.y
                events += PocketEvent(
                    ballId = ball.id,
                    isCue = ball.isCue,
                    pocketX = pocket.x,
                    pocketY = pocket.y
                )
                if (ball.isCue) {
                    scratchedThisShot = true
                } else {
                    pocketedCount++
                    ballsPocketedThisShot++
                }
            }
        }

        // 3. Cushion reflections (skip right inside pocket mouth to let balls drop cleanly)
        for (ball in balls) {
            if (ball.pocketed) continue
            if (isNearPocketMouth(ball.x, ball.y)) continue

            if (ball.x < BALL_RADIUS) {
                ball.x = BALL_RADIUS
                ball.vx = abs(ball.vx) * CUSHION_RESTITUTION
            } else if (ball.x > TABLE_WIDTH - BALL_RADIUS) {
                ball.x = TABLE_WIDTH - BALL_RADIUS
                ball.vx = -abs(ball.vx) * CUSHION_RESTITUTION
            }

            if (ball.y < BALL_RADIUS) {
                ball.y = BALL_RADIUS
                ball.vy = abs(ball.vy) * CUSHION_RESTITUTION
            } else if (ball.y > TABLE_HEIGHT - BALL_RADIUS) {
                ball.y = TABLE_HEIGHT - BALL_RADIUS
                ball.vy = -abs(ball.vy) * CUSHION_RESTITUTION
            }
        }

        // 4. Elastic circle-circle collisions
        val minDist = BALL_RADIUS * 2f
        val minDistSq = minDist * minDist
        val count = balls.size
        for (i in 0 until count) {
            val a = balls[i]
            if (a.pocketed) continue
            for (j in i + 1 until count) {
                val b = balls[j]
                if (b.pocketed) continue

                val dx = b.x - a.x
                val dy = b.y - a.y
                val distSq = dx * dx + dy * dy
                if (distSq >= minDistSq) continue

                val dist = sqrt(distSq)
                val nx: Float
                val ny: Float
                if (dist > 1e-5f) {
                    nx = dx / dist
                    ny = dy / dist
                } else {
                    nx = 1f
                    ny = 0f
                }

                // Positional separation
                val overlap = minDist - dist
                val push = overlap * 0.5f
                a.x -= nx * push
                a.y -= ny * push
                b.x += nx * push
                b.y += ny * push

                // Normal impulse
                val rvx = b.vx - a.vx
                val rvy = b.vy - a.vy
                val velAlongNormal = rvx * nx + rvy * ny
                if (velAlongNormal < 0f) {
                    val impulse = -(1f + BALL_RESTITUTION) * velAlongNormal * 0.5f
                    val ix = impulse * nx
                    val iy = impulse * ny
                    a.vx -= ix
                    a.vy -= iy
                    b.vx += ix
                    b.vy += iy
                }
            }
        }

        // 5. Rolling friction decay
        val viscousFactor = exp(-VISCOUS_DRAG * dt)
        for (ball in balls) {
            if (ball.pocketed) continue
            val speed = hypot(ball.vx, ball.vy)
            if (speed < STOP_SPEED) {
                ball.vx = 0f
                ball.vy = 0f
                continue
            }
            val newSpeed = max(0f, (speed - LINEAR_DRAG * dt) * viscousFactor)
            if (newSpeed < STOP_SPEED) {
                ball.vx = 0f
                ball.vy = 0f
            } else {
                val scale = newSpeed / speed
                ball.vx *= scale
                ball.vy *= scale
            }
        }
    }

    private fun finishShot() {
        if (scratchedThisShot) {
            fouls++
            shots++ // +1 penalty shot
            combo = 0
            scratchFlashCount++
            if (ballsPocketedThisShot > 0) {
                score += ballsPocketedThisShot * 50L
            }
            respawnCueBall()
        } else if (ballsPocketedThisShot > 0) {
            combo++
            score += ballsPocketedThisShot * 100L * combo
        } else {
            combo = 0
        }

        ballsPocketedThisShot = 0
        scratchedThisShot = false

        status = if (remainingObjectBalls == 0) {
            PoolStatus.WON
        } else {
            PoolStatus.READY
        }
    }

    private fun respawnCueBall() {
        val cue = cueBall
        var spawnX = CUE_START_X
        var spawnY = CUE_START_Y
        val minClear = BALL_RADIUS * 2.15f

        var attempts = 0
        while (attempts < 12) {
            val blocked = balls.any {
                !it.isCue && !it.pocketed && hypot(it.x - spawnX, it.y - spawnY) < minClear
            }
            if (!blocked) break
            spawnY -= BALL_RADIUS * 1.6f
            if (spawnY < TABLE_HEIGHT * 0.65f) {
                spawnY = CUE_START_Y
                spawnX = if (attempts % 2 == 0) CUE_START_X - (attempts + 1) * 0.06f else CUE_START_X + attempts * 0.06f
                spawnX = spawnX.coerceIn(BALL_RADIUS * 2f, TABLE_WIDTH - BALL_RADIUS * 2f)
            }
            attempts++
        }

        cue.pocketed = false
        cue.x = spawnX
        cue.y = spawnY
        cue.vx = 0f
        cue.vy = 0f
    }

    private fun findCapturingPocket(x: Float, y: Float): PoolPocket? {
        for (pocket in pockets) {
            if (hypot(x - pocket.x, y - pocket.y) <= pocket.radius) {
                return pocket
            }
        }
        return null
    }

    private fun isNearPocketMouth(x: Float, y: Float): Boolean {
        for (pocket in pockets) {
            if (hypot(x - pocket.x, y - pocket.y) <= pocket.radius * 1.12f) {
                return true
            }
        }
        return false
    }

    private fun buildRack(difficulty: DifficultyTier): List<PoolBall> {
        val rows = when (difficulty) {
            DifficultyTier.EASY -> 3   // 6 balls
            DifficultyTier.MEDIUM -> 4 // 10 balls
            DifficultyTier.HARD,
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> 5 // 15 balls
        }

        val list = mutableListOf<PoolBall>()
        list += PoolBall(id = 0, x = CUE_START_X, y = CUE_START_Y, isCue = true)

        val spacing = BALL_RADIUS * 2.04f
        val rowSpacing = spacing * (sqrt(3f) * 0.5f)
        val apexY = when (rows) {
            3 -> 0.50f
            4 -> 0.52f
            else -> 0.55f
        }

        var nextId = 1
        for (row in 0 until rows) {
            val countInRow = row + 1
            val y = apexY - row * rowSpacing
            val rowWidth = (countInRow - 1) * spacing
            val startX = TABLE_WIDTH * 0.5f - rowWidth * 0.5f
            for (col in 0 until countInRow) {
                val x = startX + col * spacing
                list += PoolBall(id = nextId, x = x, y = y, isCue = false)
                nextId++
            }
        }
        return list
    }

    companion object {
        const val TABLE_WIDTH = 1.0f
        const val TABLE_HEIGHT = 1.85f
        const val BALL_RADIUS = 0.036f
        const val CORNER_POCKET_RADIUS = 0.072f
        const val SIDE_POCKET_RADIUS = 0.068f
        const val CUE_START_X = 0.5f
        const val CUE_START_Y = 1.42f

        const val MIN_SHOT_POWER = 0.05f
        const val MIN_SHOT_SPEED = 0.45f
        const val MAX_SHOT_SPEED = 3.15f

        const val BALL_RESTITUTION = 0.96f
        const val CUSHION_RESTITUTION = 0.84f
        const val VISCOUS_DRAG = 1.05f
        const val LINEAR_DRAG = 0.22f
        const val STOP_SPEED = 0.025f

        private const val MAX_FRAME_DT = 0.05
        private const val MAX_SUBSTEP_DT = 1.0 / 240.0
        private const val MIN_SUBSTEPS = 4
    }
}
