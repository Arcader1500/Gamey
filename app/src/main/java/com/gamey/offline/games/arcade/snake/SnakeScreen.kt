package com.gamey.offline.games.arcade.snake

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.core.ui.BurstParticle
import com.gamey.offline.core.ui.GameDialogShape
import com.gamey.offline.core.ui.GameHud
import com.gamey.offline.core.ui.GameMotion
import com.gamey.offline.core.ui.HudStatPill
import com.gamey.offline.core.ui.LocalGameHaptics
import com.gamey.offline.core.ui.LocalGamePalette
import com.gamey.offline.core.ui.ParticleBurstOverlay
import com.gamey.offline.core.ui.createParticleBurst
import com.gamey.offline.core.ui.rememberReducedMotion
import com.gamey.offline.core.ui.shakeOffset
import com.gamey.offline.registry.DifficultyTier
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun SnakeScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val engine = remember(difficulty) { SnakeEngine(difficulty) }
    var snapshot by remember(engine) { mutableStateOf(engine.snapshot()) }
    var prevSnapshot by remember(engine) { mutableStateOf(snapshot) }
    var interpT by remember(engine) { mutableFloatStateOf(1f) }
    var bestScore by remember(difficulty) { mutableLongStateOf(0L) }
    var showDpad by remember { mutableStateOf(true) }
    var recordedRun by remember(engine) { mutableStateOf(false) }
    var particles by remember(engine) { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var boardSize by remember { mutableStateOf(IntSize.Zero) }
    var shakeTrigger by remember(engine) { mutableIntStateOf(0) }
    val flashAlpha = remember(engine) { Animatable(0f) }

    val reducedMotion = rememberReducedMotion()
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalGamePalette.current
    val haptics = LocalGameHaptics.current

    val foodPulsePhase = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "snakeFoodPulse")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "snakeFoodPulsePhase"
        )
        phase
    }

    val boardBg = colorScheme.surfaceVariant
    val boardLine = colorScheme.outline.copy(alpha = 0.2f)
    val snakeHeadColor = palette.accentTeal
    val snakeBodyColor = palette.accentTeal.copy(alpha = 0.78f)
    val foodColor = palette.accentCoral
    val foodHighlightColor = palette.neutralPieceLight.copy(alpha = 0.5f)
    val obstacleColor = colorScheme.outline
    val eyeColor = palette.neutralPieceDark
    val wallBorderColor = if (snapshot.wrapAround) {
        palette.accentTeal.copy(alpha = 0.45f)
    } else {
        palette.accentCoral
    }

    LaunchedEffect(engine, snapshot.status, reducedMotion) {
        if (snapshot.status == SnakeStatus.RUNNING) {
            var lastNanos = 0L
            var elapsedMs = 0f
            while (engine.snapshot().status == SnakeStatus.RUNNING) {
                withFrameNanos { frameNanos ->
                    if (lastNanos == 0L) {
                        lastNanos = frameNanos
                    } else {
                        val deltaMs = ((frameNanos - lastNanos) / 1_000_000f).coerceIn(0f, 100f)
                        lastNanos = frameNanos
                        elapsedMs += deltaMs
                    }

                    val tickMs = snapshot.tickIntervalMs.coerceAtLeast(1L).toFloat()
                    if (elapsedMs >= tickMs) {
                        elapsedMs -= tickMs
                        if (elapsedMs > tickMs) {
                            elapsedMs = 0f
                        }

                        val before = snapshot
                        val prevApples = before.applesEaten
                        val eatenFood = before.food
                        val next = engine.step()
                        prevSnapshot = before
                        snapshot = next
                        if (next.score > bestScore) {
                            bestScore = next.score
                        }

                        if (next.status == SnakeStatus.WON && !recordedRun) {
                            recordedRun = true
                            haptics.winComplete()
                            onScoreRecorded(next.score, true)
                        } else if (next.status == SnakeStatus.GAME_OVER && !recordedRun) {
                            recordedRun = true
                            haptics.invalidAction()
                            if (!reducedMotion) {
                                shakeTrigger++
                            }
                            onScoreRecorded(next.score, false)
                        } else if (next.applesEaten > prevApples) {
                            haptics.moveSnap()
                            if (!reducedMotion && eatenFood != null && boardSize.width > 0 && boardSize.height > 0) {
                                val cellW = boardSize.width.toFloat() / before.cols
                                val cellH = boardSize.height.toFloat() / before.rows
                                val originX = (eatenFood.col + 0.5f) * cellW
                                val originY = (eatenFood.row + 0.5f) * cellH
                                particles = particles + createParticleBurst(
                                    originX = originX,
                                    originY = originY,
                                    colors = listOf(foodColor, palette.accentAmber, foodHighlightColor),
                                    count = 14,
                                    speedMin = 70f,
                                    speedMax = 210f,
                                    radiusMin = 3f,
                                    radiusMax = 6.5f,
                                    gravity = 320f,
                                    lifetimeMs = 460L
                                )
                            }
                        }
                    }

                    val activeTickMs = snapshot.tickIntervalMs.coerceAtLeast(1L).toFloat()
                    interpT = if (snapshot.status == SnakeStatus.RUNNING && !reducedMotion) {
                        (elapsedMs / activeTickMs).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                }
            }
        } else {
            interpT = 1f
        }
    }

    LaunchedEffect(snapshot.status, reducedMotion) {
        if (snapshot.status == SnakeStatus.GAME_OVER && !reducedMotion) {
            flashAlpha.snapTo(0.3f)
            flashAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = GameMotion.StandardMs, easing = GameMotion.SettleEasing)
            )
        } else {
            flashAlpha.snapTo(0f)
        }
    }

    fun restart() {
        recordedRun = false
        val fresh = engine.reset()
        prevSnapshot = fresh
        snapshot = fresh
        interpT = 1f
        particles = emptyList()
        shakeTrigger = 0
    }

    fun onDirection(direction: GridDirection) {
        if (engine.queueDirection(direction)) {
            snapshot = engine.snapshot()
        }
    }

    val subtitle = difficulty.displayName + (if (snapshot.wrapAround) " • Wrap" else " • Walls")

    Scaffold(
        topBar = {
            GameHud(
                title = "Snake",
                difficulty = difficulty,
                subtitle = subtitle,
                onExit = onExit,
                rulesSummary = SnakeGame.rulesSummary,
                onRestart = { restart() },
                actions = {
                    IconButton(onClick = { showDpad = !showDpad }) {
                        Icon(
                            imageVector = Icons.Rounded.Gamepad,
                            contentDescription = "Toggle D-Pad",
                            tint = if (showDpad) colorScheme.primary else colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            engine.togglePause()
                            snapshot = engine.snapshot()
                        },
                        enabled = snapshot.status != SnakeStatus.GAME_OVER && snapshot.status != SnakeStatus.WON
                    ) {
                        Icon(
                            imageVector = if (snapshot.status == SnakeStatus.RUNNING) {
                                Icons.Rounded.Pause
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = if (snapshot.status == SnakeStatus.RUNNING) "Pause" else "Play"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HudStatPill(label = "Score", value = snapshot.score.toString(), modifier = Modifier.weight(1f))
                HudStatPill(label = "Best", value = bestScore.toString(), modifier = Modifier.weight(1f))
                HudStatPill(label = "Speed", value = "${snapshot.tickIntervalMs}ms", modifier = Modifier.weight(1f))
                HudStatPill(label = "Apples", value = snapshot.applesEaten.toString(), modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(snapshot.cols.toFloat() / snapshot.rows.toFloat())
                        .shakeOffset(trigger = shakeTrigger)
                        .clip(RoundedCornerShape(14.dp))
                        .background(boardBg)
                        .border(2.dp, wallBorderColor, RoundedCornerShape(14.dp))
                        .onSizeChanged { boardSize = it }
                        .pointerInput(engine) {
                            var accumulatedX = 0f
                            var accumulatedY = 0f
                            val threshold = 32f
                            detectDragGestures(
                                onDragStart = {
                                    accumulatedX = 0f
                                    accumulatedY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    accumulatedX += dragAmount.x
                                    accumulatedY += dragAmount.y
                                    if (abs(accumulatedX) > threshold || abs(accumulatedY) > threshold) {
                                        val dir = if (abs(accumulatedX) > abs(accumulatedY)) {
                                            if (accumulatedX > 0) GridDirection.RIGHT else GridDirection.LEFT
                                        } else {
                                            if (accumulatedY > 0) GridDirection.DOWN else GridDirection.UP
                                        }
                                        onDirection(dir)
                                        accumulatedX = 0f
                                        accumulatedY = 0f
                                    }
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cellW = size.width / snapshot.cols
                        val cellH = size.height / snapshot.rows

                        // Subtle grid lines
                        for (c in 1 until snapshot.cols) {
                            drawLine(
                                color = boardLine,
                                start = Offset(c * cellW, 0f),
                                end = Offset(c * cellW, size.height),
                                strokeWidth = 1f
                            )
                        }
                        for (r in 1 until snapshot.rows) {
                            drawLine(
                                color = boardLine,
                                start = Offset(0f, r * cellH),
                                end = Offset(size.width, r * cellH),
                                strokeWidth = 1f
                            )
                        }

                        // Obstacle pillars
                        val obsPad = minOf(cellW, cellH) * 0.08f
                        for (obs in snapshot.obstacles) {
                            drawRoundRect(
                                color = obstacleColor,
                                topLeft = Offset(obs.col * cellW + obsPad, obs.row * cellH + obsPad),
                                size = Size(cellW - obsPad * 2f, cellH - obsPad * 2f),
                                cornerRadius = CornerRadius(minOf(cellW, cellH) * 0.22f)
                            )
                        }

                        // Food apple with gentle sine pulse
                        snapshot.food?.let { apple ->
                            val center = Offset((apple.col + 0.5f) * cellW, (apple.row + 0.5f) * cellH)
                            val baseRadius = minOf(cellW, cellH) * 0.36f
                            val pulseFactor = if (reducedMotion) 0f else (sin(foodPulsePhase) + 1f) * 0.5f
                            val radius = baseRadius * (0.94f + pulseFactor * 0.12f)
                            val glowRadius = baseRadius * (1.25f + pulseFactor * 0.35f)
                            drawCircle(
                                color = foodColor.copy(alpha = 0.18f + pulseFactor * 0.18f),
                                radius = glowRadius,
                                center = center
                            )
                            drawCircle(
                                color = foodColor,
                                radius = radius,
                                center = center
                            )
                            drawCircle(
                                color = foodHighlightColor,
                                radius = radius * 0.25f,
                                center = Offset(center.x - radius * 0.28f, center.y - radius * 0.28f)
                            )
                        }

                        // Snake segments (smoothly interpolated between ticks)
                        val segPad = minOf(cellW, cellH) * 0.1f
                        val t = if (reducedMotion) 1f else interpT
                        snapshot.snake.forEachIndexed { index, seg ->
                            val prevSeg = prevSnapshot.snake.getOrNull(index)
                            val drawCol: Float
                            val drawRow: Float
                            if (prevSeg != null && t < 1f) {
                                val dc = seg.col - prevSeg.col
                                val dr = seg.row - prevSeg.row
                                if (abs(dc) <= 1 && abs(dr) <= 1) {
                                    drawCol = prevSeg.col + dc * t
                                    drawRow = prevSeg.row + dr * t
                                } else {
                                    drawCol = seg.col.toFloat()
                                    drawRow = seg.row.toFloat()
                                }
                            } else {
                                drawCol = seg.col.toFloat()
                                drawRow = seg.row.toFloat()
                            }

                            val isHead = index == 0
                            val color = if (isHead) snakeHeadColor else {
                                val fade = 1f - (index.toFloat() / (snapshot.snake.size + 4f)).coerceAtMost(0.45f)
                                snakeBodyColor.copy(alpha = fade)
                            }
                            val topLeft = Offset(drawCol * cellW + segPad, drawRow * cellH + segPad)
                            val segSize = Size(cellW - segPad * 2f, cellH - segPad * 2f)
                            drawRoundRect(
                                color = color,
                                topLeft = topLeft,
                                size = segSize,
                                cornerRadius = CornerRadius(minOf(cellW, cellH) * if (isHead) 0.35f else 0.25f)
                            )

                            if (isHead) {
                                val eyeR = minOf(cellW, cellH) * 0.1f
                                val cx = (drawCol + 0.5f) * cellW
                                val cy = (drawRow + 0.5f) * cellH
                                val dx = cellW * 0.18f
                                val dy = cellH * 0.18f
                                val (e1, e2) = when (snapshot.direction) {
                                    GridDirection.RIGHT -> Offset(cx + dx, cy - dy) to Offset(cx + dx, cy + dy)
                                    GridDirection.LEFT -> Offset(cx - dx, cy - dy) to Offset(cx - dx, cy + dy)
                                    GridDirection.UP -> Offset(cx - dx, cy - dy) to Offset(cx + dx, cy - dy)
                                    else -> Offset(cx - dx, cy + dy) to Offset(cx + dx, cy + dy)
                                }
                                drawCircle(eyeColor, eyeR, e1)
                                drawCircle(eyeColor, eyeR, e2)
                            }
                        }
                    }

                    if (!reducedMotion && particles.isNotEmpty()) {
                        ParticleBurstOverlay(
                            particles = particles,
                            modifier = Modifier.fillMaxSize(),
                            onAllExpired = { particles = emptyList() }
                        )
                    }

                    if (flashAlpha.value > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.accentCoral.copy(alpha = flashAlpha.value))
                        )
                    }

                    if (snapshot.status == SnakeStatus.READY || snapshot.status == SnakeStatus.PAUSED) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(colorScheme.surface.copy(alpha = 0.88f))
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (snapshot.status == SnakeStatus.READY) "Swipe or tap D-pad" else "Paused",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(onClick = {
                                    engine.start()
                                    snapshot = engine.snapshot()
                                }) {
                                    Text(if (snapshot.status == SnakeStatus.READY) "Start" else "Resume")
                                }
                            }
                        }
                    }
                }
            }

            if (showDpad) {
                Spacer(modifier = Modifier.height(10.dp))
                CompactDpad(onDirection = ::onDirection)
            }
        }
    }

    if (snapshot.status == SnakeStatus.GAME_OVER || snapshot.status == SnakeStatus.WON) {
        val won = snapshot.status == SnakeStatus.WON
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            title = {
                Text(if (won) "Board Cleared!" else "Game Over")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Score: ${snapshot.score}", style = MaterialTheme.typography.titleMedium)
                    Text("Apples eaten: ${snapshot.applesEaten}")
                    Text("Length: ${snapshot.snake.size}")
                }
            },
            confirmButton = {
                Button(onClick = { restart() }) {
                    Text("Play Again")
                }
            },
            dismissButton = {
                TextButton(onClick = onExit) {
                    Text("Done")
                }
            }
        )
    }
}

@Composable
private fun CompactDpad(onDirection: (GridDirection) -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DpadButton(Icons.Rounded.KeyboardArrowUp, "Up") { onDirection(GridDirection.UP) }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DpadButton(Icons.Rounded.KeyboardArrowLeft, "Left") { onDirection(GridDirection.LEFT) }
            Spacer(modifier = Modifier.width(36.dp))
            DpadButton(Icons.Rounded.KeyboardArrowRight, "Right") { onDirection(GridDirection.RIGHT) }
        }
        DpadButton(Icons.Rounded.KeyboardArrowDown, "Down") { onDirection(GridDirection.DOWN) }
    }
}

@Composable
private fun DpadButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier.size(50.dp),
        shape = CircleShape
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(28.dp)
        )
    }
}
