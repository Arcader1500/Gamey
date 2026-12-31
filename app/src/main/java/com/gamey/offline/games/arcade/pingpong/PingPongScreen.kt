package com.gamey.offline.games.arcade.pingpong

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.gamey.offline.core.ui.BurstParticle
import com.gamey.offline.core.ui.GameDialogShape
import com.gamey.offline.core.ui.GameHud
import com.gamey.offline.core.ui.GameMotion
import com.gamey.offline.core.ui.HudStatPill
import com.gamey.offline.core.ui.LocalGameHaptics
import com.gamey.offline.core.ui.LocalGamePalette
import com.gamey.offline.core.ui.ParticleBurstOverlay
import com.gamey.offline.core.ui.PillShape
import com.gamey.offline.core.ui.createParticleBurst
import com.gamey.offline.core.ui.rememberReducedMotion
import com.gamey.offline.core.ui.shakeOffset
import com.gamey.offline.core.ui.winPulse
import com.gamey.offline.registry.DifficultyTier
import kotlin.math.ceil

@Composable
fun PingPongScreen(
    difficulty: DifficultyTier,
    twoPlayerMode: Boolean,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()
    val textMeasurer = rememberTextMeasurer()

    val engine = remember(difficulty, twoPlayerMode) {
        PingPongEngine(difficulty = difficulty, twoPlayerMode = twoPlayerMode)
    }

    var frameTick by remember { mutableIntStateOf(0) }
    var resultRecorded by remember { mutableStateOf(false) }
    var shakeTrigger by remember(engine) { mutableIntStateOf(0) }
    var particles by remember(engine) { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var arenaSize by remember { mutableStateOf(IntSize.Zero) }

    val bottomHitPulse = remember(engine) { Animatable(0f) }
    val topHitPulse = remember(engine) { Animatable(0f) }
    val goalFlash = remember(engine) { Animatable(0f) }
    var goalFlashColor by remember(engine) { mutableStateOf(palette.accentTeal) }
    var bottomHitCounter by remember(engine) { mutableIntStateOf(0) }
    var topHitCounter by remember(engine) { mutableIntStateOf(0) }

    val status = remember(frameTick) { engine.status }
    val bottomScore = remember(frameTick) { engine.bottomScore }
    val topScore = remember(frameTick) { engine.topScore }
    val rally = remember(frameTick) { engine.rally }

    LaunchedEffect(bottomHitCounter, reducedMotion) {
        if (bottomHitCounter == 0 || reducedMotion) return@LaunchedEffect
        bottomHitPulse.snapTo(1f)
        bottomHitPulse.animateTo(0f, tween(durationMillis = 190, easing = GameMotion.SettleEasing))
    }

    LaunchedEffect(topHitCounter, reducedMotion) {
        if (topHitCounter == 0 || reducedMotion) return@LaunchedEffect
        topHitPulse.snapTo(1f)
        topHitPulse.animateTo(0f, tween(durationMillis = 190, easing = GameMotion.SettleEasing))
    }

    LaunchedEffect(status, reducedMotion) {
        if (status == PingPongStatus.SERVING || status == PingPongStatus.PLAYING) {
            var lastNanos = 0L
            while (engine.status == PingPongStatus.SERVING || engine.status == PingPongStatus.PLAYING) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = (frameNanos - lastNanos) / 1_000_000_000.0
                        val event = engine.advance(dt)
                        if (event.hasAny) {
                            if (event.paddleHitBottom) {
                                haptics.moveSnap()
                                bottomHitCounter++
                            }
                            if (event.paddleHitTop) {
                                haptics.moveSnap()
                                topHitCounter++
                            }
                            if (event.scoredBottom || event.scoredTop) {
                                val isBottomPoint = event.scoredBottom
                                if (isBottomPoint) {
                                    haptics.moveSnap()
                                    goalFlashColor = palette.accentTeal
                                } else {
                                    haptics.invalidAction()
                                    goalFlashColor = palette.accentCoral
                                }
                                if (!reducedMotion) {
                                    shakeTrigger++
                                    if (arenaSize.width > 0 && arenaSize.height > 0) {
                                        val ox = (event.hitX / PingPongEngine.ARENA_WIDTH) * arenaSize.width
                                        val oy = (event.hitY / PingPongEngine.ARENA_HEIGHT) * arenaSize.height
                                        particles = particles + createParticleBurst(
                                            originX = ox,
                                            originY = oy,
                                            colors = listOf(goalFlashColor, palette.accentAmber, Color.White),
                                            count = 16,
                                            speedMin = 90f,
                                            speedMax = 250f,
                                            radiusMin = 3f,
                                            radiusMax = 6.5f,
                                            gravity = 160f,
                                            lifetimeMs = 500L
                                        )
                                    }
                                }
                            }
                        }
                    }
                    lastNanos = frameNanos
                    frameTick++
                }
            }
        }
    }

    LaunchedEffect(bottomScore, topScore, reducedMotion) {
        if ((bottomScore > 0 || topScore > 0) && !reducedMotion) {
            goalFlash.snapTo(0.45f)
            goalFlash.animateTo(0f, tween(durationMillis = 360, easing = GameMotion.SettleEasing))
        }
    }

    LaunchedEffect(status) {
        if (status == PingPongStatus.GAME_OVER && !resultRecorded) {
            resultRecorded = true
            val won = engine.winner == PingPongSide.BOTTOM
            if (won || twoPlayerMode) {
                haptics.winComplete()
            } else {
                haptics.invalidAction()
            }
            onScoreRecorded(engine.bottomScore.toLong() * 100L + engine.bestRally * 15L, won)
        }
    }

    fun restart() {
        engine.reset()
        resultRecorded = false
        shakeTrigger = 0
        bottomHitCounter = 0
        topHitCounter = 0
        particles = emptyList()
        frameTick++
    }

    val topLabel = if (twoPlayerMode) "P2" else "Bot"
    val bottomLabel = if (twoPlayerMode) "P1" else "You"
    val isPaused = status == PingPongStatus.PAUSED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameHud(
            title = PingPongGame.title,
            difficulty = difficulty,
            subtitle = if (twoPlayerMode) "Pass & Play • First to ${PingPongEngine.TARGET_SCORE}" else "${difficulty.displayName} • First to ${PingPongEngine.TARGET_SCORE}",
            onExit = onExit,
            rulesSummary = PingPongGame.rulesSummary,
            onRestart = ::restart,
            actions = {
                IconButton(
                    onClick = {
                        engine.togglePause()
                        frameTick++
                    },
                    enabled = status != PingPongStatus.GAME_OVER,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (isPaused) "Resume" else "Pause",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = topLabel, value = topScore.toString())
            HudStatPill(label = "Rally", value = rally.toString())
            HudStatPill(label = bottomLabel, value = bottomScore.toString())
        }

        val arenaSurfaceTop = MaterialTheme.colorScheme.surfaceContainerLow
        val arenaSurfaceBottom = MaterialTheme.colorScheme.surfaceContainer
        val borderColor = MaterialTheme.colorScheme.outlineVariant
        val bottomPaddleColor = palette.accentTeal
        val topPaddleColor = palette.accentCoral
        val ballColor = palette.neutralPieceLight
        val glowColor = palette.accentAmber
        val watermarkColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        val netColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .aspectRatio(PingPongEngine.ARENA_WIDTH / PingPongEngine.ARENA_HEIGHT)
                    .fillMaxHeight()
                    .shakeOffset(trigger = shakeTrigger)
                    .onSizeChanged { arenaSize = it }
                    .pointerInput(engine, twoPlayerMode) {
                        awaitEachGesture {
                            while (true) {
                                val event = awaitPointerEvent()
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                var anyPressed = false
                                for (change in event.changes) {
                                    if (change.pressed) {
                                        anyPressed = true
                                        val normX = (change.position.x / w) * PingPongEngine.ARENA_WIDTH
                                        if (twoPlayerMode && change.position.y < h * 0.5f) {
                                            engine.moveTopPaddle(normX)
                                        } else {
                                            engine.moveBottomPaddle(normX)
                                        }
                                        change.consume()
                                    }
                                }
                                if (!anyPressed) break
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val tick = frameTick
                    if (tick < 0) return@Canvas

                    val w = size.width
                    val h = size.height
                    val scaleX = w / PingPongEngine.ARENA_WIDTH
                    val scaleY = h / PingPongEngine.ARENA_HEIGHT
                    val corner = CornerRadius(24f, 24f)

                    // Court background
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(arenaSurfaceTop, arenaSurfaceBottom)),
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = corner
                    )

                    // Goal flash wash
                    if (goalFlash.value > 0.01f) {
                        drawRoundRect(
                            color = goalFlashColor.copy(alpha = goalFlash.value * 0.28f),
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = corner
                        )
                    }

                    // Watermark scores on top and bottom halves
                    val scoreFontSize = (minOf(w, h) * 0.26f).toSp()
                    val topMeasured = textMeasurer.measure(
                        text = topScore.toString(),
                        style = TextStyle(
                            color = watermarkColor,
                            fontSize = scoreFontSize,
                            fontWeight = FontWeight.Black
                        )
                    )
                    drawText(
                        textLayoutResult = topMeasured,
                        topLeft = Offset(
                            w * 0.5f - topMeasured.size.width * 0.5f,
                            h * 0.25f - topMeasured.size.height * 0.5f
                        )
                    )
                    val bottomMeasured = textMeasurer.measure(
                        text = bottomScore.toString(),
                        style = TextStyle(
                            color = watermarkColor,
                            fontSize = scoreFontSize,
                            fontWeight = FontWeight.Black
                        )
                    )
                    drawText(
                        textLayoutResult = bottomMeasured,
                        topLeft = Offset(
                            w * 0.5f - bottomMeasured.size.width * 0.5f,
                            h * 0.75f - bottomMeasured.size.height * 0.5f
                        )
                    )

                    // Center circle & dashed net
                    drawCircle(
                        color = netColor.copy(alpha = 0.22f),
                        radius = w * 0.14f,
                        center = Offset(w * 0.5f, h * 0.5f),
                        style = Stroke(width = 3f)
                    )
                    drawLine(
                        color = netColor,
                        start = Offset(16f, h * 0.5f),
                        end = Offset(w - 16f, h * 0.5f),
                        strokeWidth = 3.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
                    )

                    // Outer court border
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = corner,
                        style = Stroke(width = 4f)
                    )

                    // Fading motion trail
                    val trail = engine.trail
                    val ballR = PingPongEngine.BALL_RADIUS * minOf(scaleX, scaleY)
                    for (i in trail.indices) {
                        val pt = trail[i]
                        val progress = (i + 1).toFloat() / (trail.size + 1).toFloat()
                        drawCircle(
                            color = glowColor.copy(alpha = progress * 0.34f),
                            radius = ballR * (0.35f + progress * 0.55f),
                            center = Offset(pt.x * scaleX, pt.y * scaleY)
                        )
                    }

                    // Top paddle with hit glow/pulse
                    val pW = engine.paddleWidth * scaleX
                    val pH = PingPongEngine.PADDLE_HEIGHT * scaleY
                    val topPulse = if (reducedMotion) 0f else topHitPulse.value
                    val topW = pW * (1f + topPulse * 0.12f)
                    val topH = pH * (1f + topPulse * 0.25f)
                    val topCx = engine.topPaddleX * scaleX
                    val topCy = PingPongEngine.TOP_PADDLE_Y * scaleY
                    if (topPulse > 0.02f) {
                        drawRoundRect(
                            color = topPaddleColor.copy(alpha = topPulse * 0.38f),
                            topLeft = Offset(topCx - topW * 0.56f, topCy - topH * 0.8f),
                            size = Size(topW * 1.12f, topH * 1.6f),
                            cornerRadius = CornerRadius(topH, topH)
                        )
                    }
                    drawRoundRect(
                        color = topPaddleColor,
                        topLeft = Offset(topCx - topW * 0.5f, topCy - topH * 0.5f),
                        size = Size(topW, topH),
                        cornerRadius = CornerRadius(topH * 0.5f, topH * 0.5f)
                    )

                    // Bottom paddle with hit glow/pulse
                    val botPulse = if (reducedMotion) 0f else bottomHitPulse.value
                    val botW = pW * (1f + botPulse * 0.12f)
                    val botH = pH * (1f + botPulse * 0.25f)
                    val botCx = engine.bottomPaddleX * scaleX
                    val botCy = PingPongEngine.BOTTOM_PADDLE_Y * scaleY
                    if (botPulse > 0.02f) {
                        drawRoundRect(
                            color = bottomPaddleColor.copy(alpha = botPulse * 0.38f),
                            topLeft = Offset(botCx - botW * 0.56f, botCy - botH * 0.8f),
                            size = Size(botW * 1.12f, botH * 1.6f),
                            cornerRadius = CornerRadius(botH, botH)
                        )
                    }
                    drawRoundRect(
                        color = bottomPaddleColor,
                        topLeft = Offset(botCx - botW * 0.5f, botCy - botH * 0.5f),
                        size = Size(botW, botH),
                        cornerRadius = CornerRadius(botH * 0.5f, botH * 0.5f)
                    )

                    // Glowing ball
                    val ballCenter = Offset(engine.ballX * scaleX, engine.ballY * scaleY)
                    drawCircle(
                        color = glowColor.copy(alpha = 0.28f),
                        radius = ballR * 1.85f,
                        center = ballCenter
                    )
                    drawCircle(
                        color = ballColor,
                        radius = ballR,
                        center = ballCenter
                    )
                }

                if (!reducedMotion && particles.isNotEmpty()) {
                    ParticleBurstOverlay(
                        particles = particles,
                        modifier = Modifier.fillMaxSize(),
                        onAllExpired = { particles = emptyList() }
                    )
                }

                if (status == PingPongStatus.SERVING) {
                    val count = ceil(engine.serveTimer).toInt().coerceAtLeast(1)
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Text(
                            text = if (count <= 1) "Ready!" else "$count",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }
                }

                if (isPaused) {
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Text(
                            text = "Paused",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = if (twoPlayerMode) {
                "Each player drags their half horizontally"
            } else {
                "Drag horizontally to move your paddle"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )
    }

    if (status == PingPongStatus.GAME_OVER) {
        val winnerTitle = when {
            twoPlayerMode && engine.winner == PingPongSide.BOTTOM -> "Player 1 Wins!"
            twoPlayerMode && engine.winner == PingPongSide.TOP -> "Player 2 Wins!"
            engine.winner == PingPongSide.BOTTOM -> "You Win!"
            else -> "Bot Wins"
        }
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = winnerTitle,
                    modifier = Modifier.winPulse(
                        active = engine.winner == PingPongSide.BOTTOM || twoPlayerMode,
                        minScale = 0.98f,
                        maxScale = 1.04f
                    )
                )
            },
            text = {
                Text("Final Score: $bottomScore – $topScore • Best Rally: ${engine.bestRally}")
            },
            confirmButton = {
                Button(onClick = ::restart, shape = PillShape) {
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
