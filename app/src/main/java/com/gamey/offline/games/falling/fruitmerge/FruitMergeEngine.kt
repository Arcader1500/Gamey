package com.gamey.offline.games.falling.fruitmerge

import com.gamey.offline.registry.DifficultyTier
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Immutable definition of a single fruit tier in Fruit Merge.
 */
data class FruitTierDef(
    val tier: Int,
    val name: String,
    val radius: Float,
    val mergePoints: Int
)

/**
 * Live physics body for a fruit inside the normalized container.
 */
data class FruitBody(
    val id: Int,
    val tier: Int,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val ageSeconds: Float = 0f,
    val popTimer: Float = 0f
)

/**
 * Emitted whenever two same-tier fruits collide and merge.
 * [newTier] is null when two max-tier fruits burst together for a mega bonus.
 */
data class MergeEvent(
    val id: Int,
    val x: Float,
    val y: Float,
    val newTier: Int?,
    val points: Int
)

/**
 * Pure Kotlin 2D circle-physics engine for Suika-style Fruit Merge.
 * Container uses normalized coordinates: x in [0, CONTAINER_WIDTH], y in [0, CONTAINER_HEIGHT].
 */
class FruitMergeEngine(
    val difficulty: DifficultyTier,
    private val random: Random = Random.Default
) {
    companion object {
        const val CONTAINER_WIDTH = 1.0f
        const val CONTAINER_HEIGHT = 1.35f
        const val DANGER_LINE_Y = 0.24f
        const val DROP_Y = 0.11f
        const val MAX_TIER = 9
        const val DROP_COOLDOWN_SECONDS = 0.34f
        const val MIN_DANGER_AGE_SECONDS = 0.85f
        private const val SUBSTEPS = 4
        private const val MAX_DT_SECONDS = 0.05f
        private const val WALL_RESTITUTION = 0.25f
        private const val FLOOR_RESTITUTION = 0.16f
        private const val FLOOR_FRICTION = 0.90f
        private const val PAIR_RESTITUTION = 0.20f
        private const val PAIR_FRICTION = 0.08f
        private const val AIR_DAMPING = 0.999f
        private const val POP_DURATION_SECONDS = 0.22f
        private const val MAX_MELON_BONUS = 2048

        val TIERS: List<FruitTierDef> = listOf(
            FruitTierDef(0, "Cherry", 0.042f, 2),
            FruitTierDef(1, "Strawberry", 0.056f, 4),
            FruitTierDef(2, "Grape", 0.070f, 8),
            FruitTierDef(3, "Clementine", 0.086f, 16),
            FruitTierDef(4, "Orange", 0.102f, 32),
            FruitTierDef(5, "Apple", 0.118f, 64),
            FruitTierDef(6, "Pear", 0.136f, 128),
            FruitTierDef(7, "Peach", 0.156f, 256),
            FruitTierDef(8, "Pineapple", 0.178f, 512),
            FruitTierDef(9, "Melon", 0.205f, 1024)
        )
    }

    val maxSpawnTier: Int
    val gravity: Float
    val dangerGraceSeconds: Float

    private val bodies = mutableListOf<MutableBody>()
    private val pendingMergeEvents = mutableListOf<MergeEvent>()
    private var nextId = 1

    var score: Long = 0L
        private set
    var bestScore: Long = 0L
        private set
    var mergesCount: Int = 0
        private set
    var highestTierReached: Int = 0
        private set
    var currentTier: Int = 0
        private set
    var nextTier: Int = 0
        private set
    var aimX: Float = CONTAINER_WIDTH / 2f
        private set
    var dropCooldown: Float = 0f
        private set
    var dangerTimer: Float = 0f
        private set
    var isInDanger: Boolean = false
        private set
    var isGameOver: Boolean = false
        private set

    val canDrop: Boolean
        get() = !isGameOver && dropCooldown <= 0f

    val dangerProgress: Float
        get() = (dangerTimer / dangerGraceSeconds).coerceIn(0f, 1f)

    init {
        when (difficulty) {
            DifficultyTier.EASY -> {
                maxSpawnTier = 3
                gravity = 1.85f
                dangerGraceSeconds = 2.6f
            }
            DifficultyTier.MEDIUM -> {
                maxSpawnTier = 4
                gravity = 2.15f
                dangerGraceSeconds = 2.0f
            }
            DifficultyTier.HARD,
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> {
                maxSpawnTier = 4
                gravity = 2.45f
                dangerGraceSeconds = 1.6f
            }
        }
        reset(keepBest = false)
    }

    fun reset(keepBest: Boolean = true) {
        if (!keepBest) bestScore = 0L
        bodies.clear()
        pendingMergeEvents.clear()
        nextId = 1
        score = 0L
        mergesCount = 0
        currentTier = rollSpawnTier()
        nextTier = rollSpawnTier()
        highestTierReached = currentTier
        aimX = CONTAINER_WIDTH / 2f
        dropCooldown = 0f
        dangerTimer = 0f
        isInDanger = false
        isGameOver = false
    }

    fun fruits(): List<FruitBody> = bodies.map {
        FruitBody(
            id = it.id,
            tier = it.tier,
            x = it.x,
            y = it.y,
            vx = it.vx,
            vy = it.vy,
            radius = it.radius,
            ageSeconds = it.ageSeconds,
            popTimer = it.popTimer
        )
    }

    fun fruitCount(): Int = bodies.size

    fun consumeMergeEvents(): List<MergeEvent> {
        if (pendingMergeEvents.isEmpty()) return emptyList()
        val copy = pendingMergeEvents.toList()
        pendingMergeEvents.clear()
        return copy
    }

    fun setAimX(normalizedX: Float) {
        val r = TIERS[currentTier].radius
        aimX = normalizedX.coerceIn(r, CONTAINER_WIDTH - r)
    }

    fun dropFruit(): Boolean {
        if (!canDrop) return false
        val r = TIERS[currentTier].radius
        val x = aimX.coerceIn(r, CONTAINER_WIDTH - r)
        bodies.add(
            MutableBody(
                id = nextId++,
                tier = currentTier,
                x = x,
                y = DROP_Y,
                vx = 0f,
                vy = 0.08f,
                radius = r
            )
        )
        if (currentTier > highestTierReached) {
            highestTierReached = currentTier
        }
        currentTier = nextTier
        nextTier = rollSpawnTier()
        val nextR = TIERS[currentTier].radius
        aimX = aimX.coerceIn(nextR, CONTAINER_WIDTH - nextR)
        dropCooldown = DROP_COOLDOWN_SECONDS
        return true
    }

    /**
     * Advances the physics simulation by [dtSeconds].
     * Clamps large deltas and uses multiple substeps for stable stacking.
     */
    fun step(dtSeconds: Float) {
        if (isGameOver || dtSeconds <= 0f) return
        val dt = dtSeconds.coerceAtMost(MAX_DT_SECONDS)
        if (dropCooldown > 0f) {
            dropCooldown = (dropCooldown - dt).coerceAtLeast(0f)
        }

        val subDt = dt / SUBSTEPS
        repeat(SUBSTEPS) {
            integrate(subDt)
            resolveWallFloorCollisions()
            resolveFruitCollisions()
            resolveWallFloorCollisions()
        }

        var anyDanger = false
        for (body in bodies) {
            body.ageSeconds += dt
            if (body.popTimer > 0f) {
                body.popTimer = (body.popTimer - dt).coerceAtLeast(0f)
            }
            if (body.ageSeconds >= MIN_DANGER_AGE_SECONDS && body.y - body.radius < DANGER_LINE_Y) {
                anyDanger = true
            }
        }

        isInDanger = anyDanger
        if (anyDanger) {
            dangerTimer += dt
            if (dangerTimer >= dangerGraceSeconds) {
                dangerTimer = dangerGraceSeconds
                isGameOver = true
            }
        } else if (dangerTimer > 0f) {
            dangerTimer = (dangerTimer - dt * 2.5f).coerceAtLeast(0f)
        }
    }

    internal fun addFruitForTest(
        tier: Int,
        x: Float,
        y: Float,
        vx: Float = 0f,
        vy: Float = 0f,
        ageSeconds: Float = 0f
    ): Int {
        val clampedTier = tier.coerceIn(0, MAX_TIER)
        val r = TIERS[clampedTier].radius
        val id = nextId++
        bodies.add(
            MutableBody(
                id = id,
                tier = clampedTier,
                x = x.coerceIn(r, CONTAINER_WIDTH - r),
                y = y.coerceAtMost(CONTAINER_HEIGHT - r),
                vx = vx,
                vy = vy,
                radius = r,
                ageSeconds = ageSeconds
            )
        )
        if (clampedTier > highestTierReached) {
            highestTierReached = clampedTier
        }
        return id
    }

    private fun rollSpawnTier(): Int {
        // Weighted slightly toward smaller tiers for satisfying cascades.
        val roll = random.nextFloat()
        return when {
            roll < 0.34f -> 0
            roll < 0.62f -> 1
            roll < 0.82f -> 2
            maxSpawnTier >= 4 && roll >= 0.94f -> 4
            else -> 3.coerceAtMost(maxSpawnTier)
        }
    }

    private fun integrate(dt: Float) {
        for (b in bodies) {
            b.vy += gravity * dt
            b.vx *= AIR_DAMPING
            b.vy *= AIR_DAMPING
            b.x += b.vx * dt
            b.y += b.vy * dt
        }
    }

    private fun resolveWallFloorCollisions() {
        for (b in bodies) {
            if (b.x - b.radius < 0f) {
                b.x = b.radius
                if (b.vx < 0f) b.vx = -b.vx * WALL_RESTITUTION
            } else if (b.x + b.radius > CONTAINER_WIDTH) {
                b.x = CONTAINER_WIDTH - b.radius
                if (b.vx > 0f) b.vx = -b.vx * WALL_RESTITUTION
            }

            if (b.y + b.radius > CONTAINER_HEIGHT) {
                b.y = CONTAINER_HEIGHT - b.radius
                if (b.vy > 0f) {
                    val bounced = -b.vy * FLOOR_RESTITUTION
                    b.vy = if (abs(bounced) < 0.035f) 0f else bounced
                }
                b.vx *= FLOOR_FRICTION
                if (abs(b.vx) < 0.005f) b.vx = 0f
            }
        }
    }

    private fun resolveFruitCollisions() {
        val mergedIndices = BooleanArray(bodies.size)
        val spawned = mutableListOf<MutableBody>()

        var i = 0
        while (i < bodies.size) {
            if (mergedIndices[i]) {
                i++
                continue
            }
            val a = bodies[i]
            var j = i + 1
            while (j < bodies.size) {
                if (mergedIndices[j]) {
                    j++
                    continue
                }
                val b = bodies[j]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val minDist = a.radius + b.radius
                val distSq = dx * dx + dy * dy

                if (distSq < minDist * minDist) {
                    if (a.tier == b.tier) {
                        mergedIndices[i] = true
                        mergedIndices[j] = true
                        val midX = (a.x + b.x) * 0.5f
                        val midY = (a.y + b.y) * 0.5f
                        val avgVx = (a.vx + b.vx) * 0.3f
                        val eventId = nextId++

                        if (a.tier < MAX_TIER) {
                            val newTier = a.tier + 1
                            val def = TIERS[newTier]
                            val clampedX = midX.coerceIn(def.radius, CONTAINER_WIDTH - def.radius)
                            val clampedY = midY.coerceAtMost(CONTAINER_HEIGHT - def.radius)
                            spawned.add(
                                MutableBody(
                                    id = eventId,
                                    tier = newTier,
                                    x = clampedX,
                                    y = clampedY,
                                    vx = avgVx,
                                    vy = -0.32f,
                                    radius = def.radius,
                                    ageSeconds = 0.25f,
                                    popTimer = POP_DURATION_SECONDS
                                )
                            )
                            score += def.mergePoints
                            if (newTier > highestTierReached) {
                                highestTierReached = newTier
                            }
                            pendingMergeEvents.add(
                                MergeEvent(
                                    id = eventId,
                                    x = clampedX,
                                    y = clampedY,
                                    newTier = newTier,
                                    points = def.mergePoints
                                )
                            )
                        } else {
                            // Two melons burst together for a mega bonus.
                            score += MAX_MELON_BONUS
                            pendingMergeEvents.add(
                                MergeEvent(
                                    id = eventId,
                                    x = midX,
                                    y = midY,
                                    newTier = null,
                                    points = MAX_MELON_BONUS
                                )
                            )
                        }
                        mergesCount++
                        if (score > bestScore) {
                            bestScore = score
                        }
                        break
                    } else {
                        separateAndCollide(a, b, dx, dy, distSq, minDist)
                    }
                }
                j++
            }
            i++
        }

        if (spawned.isNotEmpty() || mergedIndices.any { it }) {
            var write = 0
            for (read in bodies.indices) {
                if (!mergedIndices[read]) {
                    bodies[write++] = bodies[read]
                }
            }
            while (bodies.size > write) {
                bodies.removeAt(bodies.lastIndex)
            }
            bodies.addAll(spawned)
        }
    }

    private fun separateAndCollide(
        a: MutableBody,
        b: MutableBody,
        dx: Float,
        dy: Float,
        distSq: Float,
        minDist: Float
    ) {
        val dist = if (distSq > 1e-8f) sqrt(distSq) else 0f
        val nx: Float
        val ny: Float
        val overlap: Float
        if (dist > 1e-6f) {
            nx = dx / dist
            ny = dy / dist
            overlap = minDist - dist
        } else {
            nx = 1f
            ny = 0f
            overlap = minDist
        }

        val massA = a.radius * a.radius
        val massB = b.radius * b.radius
        val invMassA = 1f / massA
        val invMassB = 1f / massB
        val invMassSum = invMassA + invMassB

        // Positional correction (slightly relaxed to prevent jitter in dense stacks).
        val correction = overlap * 0.86f / invMassSum
        a.x -= nx * correction * invMassA
        a.y -= ny * correction * invMassA
        b.x += nx * correction * invMassB
        b.y += ny * correction * invMassB

        // Relative velocity along normal.
        val rvx = b.vx - a.vx
        val rvy = b.vy - a.vy
        val velAlongNormal = rvx * nx + rvy * ny
        if (velAlongNormal > 0f) return

        val impulse = -(1f + PAIR_RESTITUTION) * velAlongNormal / invMassSum
        val ix = impulse * nx
        val iy = impulse * ny
        a.vx -= ix * invMassA
        a.vy -= iy * invMassA
        b.vx += ix * invMassB
        b.vy += iy * invMassB

        // Simple tangential friction for realistic rolling/stacking.
        val tx = -ny
        val ty = nx
        val velAlongTangent = rvx * tx + rvy * ty
        val frictionImpulse = (-velAlongTangent / invMassSum) * PAIR_FRICTION
        a.vx -= frictionImpulse * tx * invMassA
        a.vy -= frictionImpulse * ty * invMassA
        b.vx += frictionImpulse * tx * invMassB
        b.vy += frictionImpulse * ty * invMassB
    }

    private class MutableBody(
        val id: Int,
        val tier: Int,
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        val radius: Float,
        var ageSeconds: Float = 0f,
        var popTimer: Float = 0f
    )
}
