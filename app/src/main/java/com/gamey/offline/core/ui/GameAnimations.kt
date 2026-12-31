package com.gamey.offline.core.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Shared motion tokens and reusable animation helpers for all Gamey mini-games.
 * Zero external dependencies; keeps game engines pure and deterministic.
 */
object GameMotion {
    /** Snappy spring for piece pop-ins, tile merges, and selection feedback. */
    val PopSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.58f,
        stiffness = 520f
    )

    /** Soft bounce spring for landing discs, tubes, and completed cells. */
    val BounceSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.48f,
        stiffness = 380f
    )

    /** Crisp low-overshoot spring for sliding tiles, cards, and lifts. */
    val SlideSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.80f,
        stiffness = 420f
    )

    /** Gentle gravity acceleration curve for falling discs and blocks. */
    val DropGravityEasing: Easing = FastOutLinearInEasing

    /** Smooth deceleration curve for sliding/settling elements. */
    val SettleEasing: Easing = FastOutSlowInEasing

    /** Subtle overshoot curve for playful entrances. */
    val OvershootEasing: Easing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

    const val QuickMs = 150
    const val StandardMs = 240
    const val FlipDurationMs = 300
    const val PourDurationMs = 460
    const val WinPulseMs = 700
}

/**
 * Returns true when the user has disabled system animations (animator duration scale == 0).
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        } catch (_: Exception) {
            1f
        }
        scale == 0f
    }
}

/**
 * A single lightweight particle emitted by [ParticleBurstOverlay].
 */
@Immutable
data class BurstParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val color: Color,
    val createdAtMs: Long,
    val lifetimeMs: Long = 520L,
    val gravity: Float = 380f
)

/**
 * Generates a radial burst of [BurstParticle]s in pixel coordinates centered at ([originX], [originY]).
 */
fun createParticleBurst(
    originX: Float,
    originY: Float,
    colors: List<Color>,
    count: Int = 14,
    speedMin: Float = 80f,
    speedMax: Float = 260f,
    radiusMin: Float = 3.5f,
    radiusMax: Float = 7.5f,
    gravity: Float = 360f,
    lifetimeMs: Long = 520L,
    nowMs: Long = System.currentTimeMillis(),
    random: Random = Random.Default
): List<BurstParticle> {
    if (colors.isEmpty() || count <= 0) return emptyList()
    return List(count) { i ->
        val angle = (2.0 * PI * i / count) + (random.nextFloat() - 0.5f) * 0.45
        val speed = speedMin + random.nextFloat() * (speedMax - speedMin)
        BurstParticle(
            x = originX,
            y = originY,
            vx = (cos(angle) * speed).toFloat(),
            vy = (sin(angle) * speed).toFloat() - speedMax * 0.35f,
            radius = radiusMin + random.nextFloat() * (radiusMax - radiusMin),
            color = colors[i % colors.size],
            createdAtMs = nowMs,
            lifetimeMs = (lifetimeMs * (0.75f + random.nextFloat() * 0.45f)).toLong(),
            gravity = gravity
        )
    }
}

/**
 * Draws active [particles] in a non-blocking `Canvas` overlay using `withFrameNanos`.
 * Pass an immutable list snapshot; stale particles fade out automatically and invoke
 * [onAllExpired] once the burst finishes.
 */
@Composable
fun ParticleBurstOverlay(
    particles: List<BurstParticle>,
    modifier: Modifier = Modifier,
    onAllExpired: () -> Unit = {}
) {
    if (particles.isEmpty()) return
    val reducedMotion = rememberReducedMotion()
    var nowMs by remember(particles) {
        mutableLongStateOf(particles.minOf { it.createdAtMs })
    }

    LaunchedEffect(particles, reducedMotion) {
        if (reducedMotion) {
            onAllExpired()
            return@LaunchedEffect
        }
        val maxEnd = particles.maxOf { it.createdAtMs + it.lifetimeMs }
        val startWall = System.currentTimeMillis()
        val startOrigin = particles.minOf { it.createdAtMs }
        while (true) {
            var done = false
            withFrameNanos {
                val elapsed = System.currentTimeMillis() - startWall
                nowMs = startOrigin + elapsed
                if (nowMs >= maxEnd) {
                    done = true
                }
            }
            if (done) {
                onAllExpired()
                break
            }
        }
    }

    Canvas(modifier = modifier) {
        for (p in particles) {
            val ageMs = (nowMs - p.createdAtMs).coerceAtLeast(0L)
            if (ageMs >= p.lifetimeMs) continue
            val t = ageMs / 1000f
            val progress = ageMs.toFloat() / p.lifetimeMs.toFloat()
            val alpha = (1f - progress) * (1f - progress)
            val px = p.x + p.vx * t
            val py = p.y + p.vy * t + 0.5f * p.gravity * t * t
            val r = p.radius * (1f - progress * 0.45f)
            drawCircle(
                color = p.color.copy(alpha = alpha.coerceIn(0f, 1f)),
                radius = r.coerceAtLeast(1f),
                center = Offset(px, py)
            )
        }
    }
}

/**
 * Triggers a crisp horizontal damped shake whenever [trigger] changes to a non-zero value.
 */
fun Modifier.shakeOffset(
    trigger: Int,
    amplitudeDp: Float = 6f,
    durationMs: Int = 260
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }

    LaunchedEffect(trigger) {
        if (trigger == 0 || reducedMotion) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
        )
    }

    val ampPx = with(density) { amplitudeDp * this.density }
    val p = progress.value
    val offsetX = if (p in 0.001f..0.999f) {
        val decay = 1f - p
        sin(p * PI * 6.0).toFloat() * ampPx * decay
    } else {
        0f
    }

    this.graphicsLayer { translationX = offsetX }
}

/**
 * Subtle continuous breathing pulse for winning cells, discs, or highlighted game pieces.
 */
fun Modifier.winPulse(
    active: Boolean,
    minScale: Float = 0.96f,
    maxScale: Float = 1.07f
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    if (!active || reducedMotion) return@composed this

    val transition = rememberInfiniteTransition(label = "winPulse")
    val scale by transition.animateFloat(
        initialValue = minScale,
        targetValue = maxScale,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = GameMotion.WinPulseMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "winPulseScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
