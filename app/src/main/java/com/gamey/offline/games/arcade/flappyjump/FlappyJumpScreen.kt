package com.gamey.offline.games.arcade.flappyjump

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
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
import com.gamey.offline.registry.DifficultyTier

@Composable
fun FlappyJumpScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()

    val engine = remember(difficulty) { FlappyJumpEngine(difficulty) }
    var frameTick by remember { mutableIntStateOf(0) }
    var bestScore by remember(difficulty) { mutableLongStateOf(0L) }
    var resultRecorded by remember { mutableStateOf(false) }
    var shakeTrigger by remember(engine) { mutableIntStateOf(0) }
    var flapTrigger by remember(engine) { mutableIntStateOf(0) }
    var particles by remember(engine) { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var playfieldSize by remember { mutableStateOf(IntSize.Zero) }

    val flapPulse = remember(engine) { Animatable(0f) }
    val scorePop = remember(engine) { Animatable(1f) }

    val status = remember(frameTick) { engine.status }
    val score = remember(frameTick) { engine.score }

    LaunchedEffect(flapTrigger, reducedMotion) {
        if (flapTrigger == 0 || reducedMotion) return@LaunchedEffect
        flapPulse.snapTo(1f)
        flapPulse.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 180, easing = GameMotion.SettleEasing)
        )
    }

    LaunchedEffect(score, reducedMotion) {
        if (score <= 0L || reducedMotion) {
            scorePop.snapTo(1f)
            return@LaunchedEffect
        }
        scorePop.snapTo(1.26f)
        scorePop.animateTo(
            targetValue = 1f,
            animationSpec = GameMotion.PopSpring
        )
    }

    LaunchedEffect(status, reducedMotion) {
        if (status == FlappyStatus.PLAYING) {
            var lastNanos = 0L
            while (engine.status == FlappyStatus.PLAYING) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = (frameNanos - lastNanos) / 1_000_000_000.0
                        val prevScore = engine.score
                        engine.advance(dt)
                        if (engine.score > prevScore) {
                            haptics.moveSnap()
                            if (!reducedMotion && playfieldSize.width > 0 && playfieldSize.height > 0) {
                                val ox = engine.birdX * playfieldSize.width
                                val oy = engine.birdY * playfieldSize.height
                                particles = particles + createParticleBurst(
                                    originX = ox,
                                    originY = oy,
                                    colors = listOf(palette.accentAmber, palette.neutralPieceLight),
                                    count = 8,
                                    speedMin = 60f,
                                    speedMax = 170f,
                                    radiusMin = 2.5f,
                                    radiusMax = 5f,
                                    gravity = 220f,
                                    lifetimeMs = 360L
                                )
                            }
                        }
                    }
                    lastNanos = frameNanos
                    frameTick++
                }
            }
        }
    }

    LaunchedEffect(status, reducedMotion) {
        if (status == FlappyStatus.GAME_OVER && !resultRecorded) {
            resultRecorded = true
            haptics.invalidAction()
            if (!reducedMotion) {
                shakeTrigger++
            }
            if (engine.score > bestScore) bestScore = engine.score
            onScoreRecorded(engine.score, engine.score > 0L)
        }
    }

    fun restart() {
        engine.reset()
        resultRecorded = false
        shakeTrigger = 0
        flapTrigger = 0
        particles = emptyList()
        frameTick++
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = FlappyJumpGame.title,
            difficulty = difficulty,
            subtitle = if (difficulty == DifficultyTier.HARD) "Moving barriers" else difficulty.displayName,
            onExit = onExit,
            rulesSummary = FlappyJumpGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(
                label = "Score",
                value = score.toString(),
                modifier = Modifier.graphicsLayer {
                    scaleX = scorePop.value
                    scaleY = scorePop.value
                }
            )
            HudStatPill(label = "Best", value = bestScore.toString())
        }

        val bgTop = MaterialTheme.colorScheme.surfaceContainerLow
        val pipeColor = palette.accentSage
        val birdColor = palette.accentAmber
        val wingColor = palette.neutralPieceLight.copy(alpha = 0.85f)
        val beakColor = palette.accentCoral
        val eyeColor = palette.neutralPieceDark

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .shakeOffset(trigger = shakeTrigger)
                .onSizeChanged { playfieldSize = it }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (engine.status != FlappyStatus.GAME_OVER) {
                        engine.flap()
                        haptics.moveSnap()
                        flapTrigger++
                        frameTick++
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Force redraw on each frameTick
                val tick = frameTick
                if (tick < 0) return@Canvas

                drawRect(color = bgTop)

                val w = size.width
                val h = size.height

                for (pipe in engine.pipes) {
                    val left = pipe.x * w
                    val pipeW = pipe.width * w
                    val gapTop = (pipe.gapCenterY - pipe.gapHeight * 0.5f) * h
                    val gapBottom = (pipe.gapCenterY + pipe.gapHeight * 0.5f) * h

                    if (gapTop > 0f) {
                        drawRoundRect(
                            color = pipeColor,
                            topLeft = Offset(left, -10f),
                            size = Size(pipeW, gapTop + 10f),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                    }
                    if (gapBottom < h) {
                        drawRoundRect(
                            color = pipeColor,
                            topLeft = Offset(left, gapBottom),
                            size = Size(pipeW, h - gapBottom + 10f),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                    }
                }

                val birdCenter = Offset(engine.birdX * w, engine.birdY * h)
                val birdR = engine.birdRadius * minOf(w, h)
                val tiltDeg = if (reducedMotion || status == FlappyStatus.READY) {
                    0f
                } else {
                    (engine.birdVelocityY * 52f).coerceIn(-30f, 68f)
                }
                val stretch = if (reducedMotion) 0f else flapPulse.value
                val rx = birdR * (1f + stretch * 0.16f)
                val ry = birdR * (1f - stretch * 0.14f)
                val wingLift = if (reducedMotion) 0f else stretch * birdR * 0.42f

                rotate(degrees = tiltDeg, pivot = birdCenter) {
                    // Beak
                    drawOval(
                        color = beakColor,
                        topLeft = Offset(birdCenter.x + rx * 0.62f, birdCenter.y - ry * 0.18f),
                        size = Size(birdR * 0.62f, birdR * 0.42f)
                    )
                    // Body
                    drawOval(
                        color = birdColor,
                        topLeft = Offset(birdCenter.x - rx, birdCenter.y - ry),
                        size = Size(rx * 2f, ry * 2f)
                    )
                    // Wing with flap pulse
                    val wingW = birdR * 0.96f
                    val wingH = birdR * 0.56f
                    drawOval(
                        color = wingColor,
                        topLeft = Offset(
                            birdCenter.x - wingW * 0.72f,
                            birdCenter.y - wingH * 0.22f - wingLift
                        ),
                        size = Size(wingW, wingH)
                    )
                    // Eye
                    drawCircle(
                        color = eyeColor,
                        radius = birdR * 0.22f,
                        center = Offset(birdCenter.x + rx * 0.34f, birdCenter.y - ry * 0.18f)
                    )
                }
            }

            if (!reducedMotion && particles.isNotEmpty()) {
                ParticleBurstOverlay(
                    particles = particles,
                    modifier = Modifier.fillMaxSize(),
                    onAllExpired = { particles = emptyList() }
                )
            }

            if (status == FlappyStatus.READY) {
                Text(
                    text = "Tap anywhere to fly",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 48.dp)
                )
            }
        }
    }

    if (status == FlappyStatus.GAME_OVER) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Run Over") },
            text = { Text("Score: $score • Best: $bestScore") },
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
