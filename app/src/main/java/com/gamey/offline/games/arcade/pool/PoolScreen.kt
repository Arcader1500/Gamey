package com.gamey.offline.games.arcade.pool

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextMeasurer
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
import kotlin.math.hypot

@Composable
fun PoolScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()
    val textMeasurer = rememberTextMeasurer()

    val engine = remember(difficulty) { PoolEngine(difficulty) }
    var frameTick by remember { mutableIntStateOf(0) }
    var resultRecorded by remember { mutableStateOf(false) }
    var shakeTrigger by remember(engine) { mutableIntStateOf(0) }
    var lastScratchCount by remember(engine) { mutableIntStateOf(0) }
    var particles by remember(engine) { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var tableSize by remember { mutableStateOf(IntSize.Zero) }

    // Slingshot aim state
    var isAiming by remember { mutableStateOf(false) }
    var dragStart by remember { mutableStateOf(Offset.Zero) }
    var dragCurrent by remember { mutableStateOf(Offset.Zero) }
    var aimDirX by remember { mutableFloatStateOf(0f) }
    var aimDirY by remember { mutableFloatStateOf(-1f) }
    var aimPower by remember { mutableFloatStateOf(0f) }

    val scorePop = remember(engine) { Animatable(1f) }
    val scratchFlash = remember(engine) { Animatable(0f) }

    val status = remember(frameTick) { engine.status }
    val shots = remember(frameTick) { engine.shots }
    val score = remember(frameTick) { engine.score }
    val combo = remember(frameTick) { engine.combo }
    val remaining = remember(frameTick) { engine.remainingObjectBalls }
    val scratchCount = remember(frameTick) { engine.scratchFlashCount }

    LaunchedEffect(score, reducedMotion) {
        if (score <= 0L || reducedMotion) {
            scorePop.snapTo(1f)
            return@LaunchedEffect
        }
        scorePop.snapTo(1.22f)
        scorePop.animateTo(1f, animationSpec = GameMotion.PopSpring)
    }

    LaunchedEffect(scratchCount, reducedMotion) {
        if (scratchCount > lastScratchCount) {
            lastScratchCount = scratchCount
            haptics.invalidAction()
            if (!reducedMotion) {
                shakeTrigger++
                scratchFlash.snapTo(0.85f)
                scratchFlash.animateTo(0f, tween(durationMillis = 480, easing = GameMotion.SettleEasing))
            }
        }
    }

    LaunchedEffect(status, reducedMotion) {
        if (status == PoolStatus.MOVING) {
            var lastNanos = 0L
            while (engine.status == PoolStatus.MOVING) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = (frameNanos - lastNanos) / 1_000_000_000.0
                        val events = engine.advance(dt)
                        if (events.isNotEmpty()) {
                            for (event in events) {
                                if (!event.isCue) {
                                    haptics.moveSnap()
                                }
                                if (!reducedMotion && tableSize.width > 0 && tableSize.height > 0) {
                                    val railPx = minOf(tableSize.width, tableSize.height) * RAIL_FRACTION
                                    val feltW = tableSize.width - railPx * 2f
                                    val feltH = tableSize.height - railPx * 2f
                                    val ox = railPx + (event.pocketX / PoolEngine.TABLE_WIDTH) * feltW
                                    val oy = railPx + (event.pocketY / PoolEngine.TABLE_HEIGHT) * feltH
                                    val colors = if (event.isCue) {
                                        listOf(palette.accentCoral, palette.neutralPieceLight)
                                    } else {
                                        listOf(
                                            ballColorFor(event.ballId),
                                            palette.accentAmber,
                                            palette.neutralPieceLight
                                        )
                                    }
                                    particles = particles + createParticleBurst(
                                        originX = ox,
                                        originY = oy,
                                        colors = colors,
                                        count = 14,
                                        speedMin = 70f,
                                        speedMax = 210f,
                                        radiusMin = 3f,
                                        radiusMax = 6f,
                                        gravity = 180f,
                                        lifetimeMs = 460L
                                    )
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

    LaunchedEffect(status) {
        if (status == PoolStatus.WON && !resultRecorded) {
            resultRecorded = true
            haptics.winComplete()
            onScoreRecorded(engine.score, true)
        }
    }

    fun restart() {
        engine.reset()
        isAiming = false
        aimPower = 0f
        resultRecorded = false
        shakeTrigger = 0
        lastScratchCount = 0
        particles = emptyList()
        frameTick++
    }

    val tableSubtitle = when (difficulty) {
        DifficultyTier.EASY -> "6-ball rack"
        DifficultyTier.MEDIUM -> "10-ball rack"
        else -> "15-ball rack"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameHud(
            title = PoolGame.title,
            difficulty = difficulty,
            subtitle = tableSubtitle,
            onExit = onExit,
            rulesSummary = PoolGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = "Left", value = remaining.toString())
            HudStatPill(label = "Shots", value = shots.toString())
            HudStatPill(
                label = "Score",
                value = score.toString(),
                modifier = Modifier.graphicsLayer {
                    scaleX = scorePop.value
                    scaleY = scorePop.value
                }
            )
            HudStatPill(
                label = "Streak",
                value = if (combo > 0) "x$combo" else "—"
            )
        }

        // Table container
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .aspectRatio(PoolEngine.TABLE_WIDTH / PoolEngine.TABLE_HEIGHT)
                    .fillMaxHeight()
                    .shakeOffset(trigger = shakeTrigger)
                    .onSizeChanged { tableSize = it }
                    .pointerInput(engine) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                if (engine.status == PoolStatus.READY) {
                                    isAiming = true
                                    dragStart = startOffset
                                    dragCurrent = startOffset
                                    aimPower = 0f
                                }
                            },
                            onDrag = { change, _ ->
                                if (!isAiming || engine.status != PoolStatus.READY) return@detectDragGestures
                                change.consume()
                                dragCurrent = change.position
                                val pullX = dragStart.x - dragCurrent.x
                                val pullY = dragStart.y - dragCurrent.y
                                val dist = hypot(pullX, pullY)
                                val maxDrag = (size.width * 0.42f).coerceAtLeast(120f)
                                if (dist > 6f) {
                                    aimDirX = pullX / dist
                                    aimDirY = pullY / dist
                                    aimPower = (dist / maxDrag).coerceIn(0f, 1f)
                                } else {
                                    aimPower = 0f
                                }
                            },
                            onDragEnd = {
                                if (isAiming && engine.status == PoolStatus.READY && aimPower >= PoolEngine.MIN_SHOT_POWER) {
                                    if (engine.shoot(aimDirX, aimDirY, aimPower)) {
                                        haptics.moveSnap()
                                    }
                                }
                                isAiming = false
                                aimPower = 0f
                                frameTick++
                            },
                            onDragCancel = {
                                isAiming = false
                                aimPower = 0f
                            }
                        )
                    }
            ) {
                val cueColor = palette.neutralPieceLight
                val accentAmber = palette.accentAmber
                val accentCoral = palette.accentCoral

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val tick = frameTick
                    if (tick < 0) return@Canvas

                    val rail = minOf(size.width, size.height) * RAIL_FRACTION
                    val feltRect = Rect(
                        left = rail,
                        top = rail,
                        right = size.width - rail,
                        bottom = size.height - rail
                    )
                    val feltW = feltRect.width
                    val feltH = feltRect.height
                    val scale = feltW / PoolEngine.TABLE_WIDTH

                    drawPoolTable(feltRect = feltRect, rail = rail, tableWidth = size.width, tableHeight = size.height)

                    // Aiming guide & cue stick behind the cue ball
                    val cue = engine.cueBall
                    if (isAiming && status == PoolStatus.READY && !cue.pocketed && aimPower > 0.01f) {
                        val cueScreen = Offset(
                            feltRect.left + cue.x * scale,
                            feltRect.top + cue.y * scale
                        )
                        val ballR = PoolEngine.BALL_RADIUS * scale
                        val preview = engine.computeAimPreview(aimDirX, aimDirY)
                        if (preview != null) {
                            val hitScreen = Offset(
                                feltRect.left + preview.hitX * scale,
                                feltRect.top + preview.hitY * scale
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.72f),
                                start = cueScreen,
                                end = hitScreen,
                                strokeWidth = 2.4f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.8f),
                                radius = ballR,
                                center = hitScreen,
                                style = Stroke(width = 2.2f)
                            )
                            if (preview.targetBallId != null) {
                                val objEnd = Offset(
                                    hitScreen.x + preview.objectDirX * ballR * 3.8f,
                                    hitScreen.y + preview.objectDirY * ballR * 3.8f
                                )
                                drawLine(
                                    color = accentAmber.copy(alpha = 0.85f),
                                    start = hitScreen,
                                    end = objEnd,
                                    strokeWidth = 3f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        // Power ring around cue ball
                        val ringColor = if (aimPower > 0.75f) accentCoral else accentAmber
                        drawArc(
                            color = ringColor.copy(alpha = 0.85f),
                            startAngle = -90f,
                            sweepAngle = 360f * aimPower,
                            useCenter = false,
                            topLeft = Offset(cueScreen.x - ballR * 1.55f, cueScreen.y - ballR * 1.55f),
                            size = Size(ballR * 3.1f, ballR * 3.1f),
                            style = Stroke(width = 4f, cap = StrokeCap.Round)
                        )

                        // Sleek cue stick rotated behind the cue ball
                        val pullGap = ballR * 1.35f + aimPower * (ballR * 2.8f)
                        val stickLen = feltW * 0.62f
                        val tip = Offset(
                            cueScreen.x - aimDirX * pullGap,
                            cueScreen.y - aimDirY * pullGap
                        )
                        val butt = Offset(
                            cueScreen.x - aimDirX * (pullGap + stickLen),
                            cueScreen.y - aimDirY * (pullGap + stickLen)
                        )
                        drawLine(
                            color = Color.Black.copy(alpha = 0.35f),
                            start = Offset(tip.x + 2f, tip.y + 4f),
                            end = Offset(butt.x + 2f, butt.y + 4f),
                            strokeWidth = ballR * 0.48f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFFF3E2C7), Color(0xFFC48B52), Color(0xFF4A2C1A)),
                                start = tip,
                                end = butt
                            ),
                            start = tip,
                            end = butt,
                            strokeWidth = ballR * 0.44f,
                            cap = StrokeCap.Round
                        )
                        // Blue chalk tip
                        val chalkEnd = Offset(
                            tip.x - aimDirX * (ballR * 0.36f),
                            tip.y - aimDirY * (ballR * 0.36f)
                        )
                        drawLine(
                            color = Color(0xFF3E8ED0),
                            start = tip,
                            end = chalkEnd,
                            strokeWidth = ballR * 0.44f,
                            cap = StrokeCap.Round
                        )
                    }

                    // Draw pockets after rail so rim sits crisply
                    for (pocket in engine.pockets) {
                        val center = Offset(
                            feltRect.left + pocket.x * scale,
                            feltRect.top + pocket.y * scale
                        )
                        val r = pocket.radius * scale
                        // Brass rim highlight
                        drawCircle(
                            color = Color(0xFF2B1C12),
                            radius = r * 1.14f,
                            center = center
                        )
                        // Deep pocket well
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF040706), Color(0xFF121C18)),
                                center = center,
                                radius = r
                            ),
                            radius = r,
                            center = center
                        )
                    }

                    // Draw active balls
                    val ballRadiusPx = PoolEngine.BALL_RADIUS * scale
                    for (ball in engine.balls) {
                        if (ball.pocketed) continue
                        val center = Offset(
                            feltRect.left + ball.x * scale,
                            feltRect.top + ball.y * scale
                        )
                        drawPoolBall(
                            ball = ball,
                            center = center,
                            radius = ballRadiusPx,
                            cueColor = cueColor,
                            textMeasurer = textMeasurer
                        )
                    }

                    // Brief coral flash on scratch
                    if (scratchFlash.value > 0.01f) {
                        drawRoundRect(
                            color = accentCoral.copy(alpha = scratchFlash.value * 0.35f),
                            topLeft = feltRect.topLeft,
                            size = feltRect.size,
                            cornerRadius = CornerRadius(12f, 12f),
                            style = Stroke(width = 10f)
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
            }
        }

        // Compact power meter + hint footer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val powerColor = if (aimPower > 0.75f) palette.accentCoral else palette.accentAmber
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(8.dp)
                    .clip(PillShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (isAiming) aimPower else 0f)
                        .fillMaxHeight()
                        .clip(PillShape)
                        .background(powerColor)
                )
            }
            Text(
                text = when {
                    status == PoolStatus.WON -> "Table cleared!"
                    isAiming -> "Power ${(aimPower * 100).toInt()}% • Release to shoot"
                    status == PoolStatus.MOVING -> "Rolling…"
                    else -> "Drag back anywhere to aim & shoot"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (status == PoolStatus.WON) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = "Rack Cleared!",
                    modifier = Modifier.winPulse(active = true, minScale = 0.98f, maxScale = 1.04f)
                )
            },
            text = {
                val foulLabel = if (engine.fouls == 1) "1 scratch" else "${engine.fouls} scratches"
                Text("Score: $score • Shots: $shots • $foulLabel")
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

private fun DrawScope.drawPoolTable(
    feltRect: Rect,
    rail: Float,
    tableWidth: Float,
    tableHeight: Float
) {
    val corner = CornerRadius(rail * 0.9f, rail * 0.9f)

    // Outer wood frame
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF5D3A22), Color(0xFF3E2414), Color(0xFF2E190C))
        ),
        topLeft = Offset.Zero,
        size = Size(tableWidth, tableHeight),
        cornerRadius = corner
    )

    // Inner felt highlight border
    drawRoundRect(
        color = Color(0xFF0A4D33),
        topLeft = Offset(feltRect.left - 3f, feltRect.top - 3f),
        size = Size(feltRect.width + 6f, feltRect.height + 6f),
        cornerRadius = CornerRadius(12f, 12f)
    )

    // Classic felt green surface
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF1A8455), Color(0xFF126943), Color(0xFF0B4E31)),
            center = Offset(feltRect.center.x, feltRect.center.y),
            radius = maxOf(feltRect.width, feltRect.height) * 0.72f
        ),
        topLeft = feltRect.topLeft,
        size = feltRect.size,
        cornerRadius = CornerRadius(10f, 10f)
    )

    // Head string & break spot
    val headY = feltRect.top + (PoolEngine.CUE_START_Y / PoolEngine.TABLE_HEIGHT) * feltRect.height
    drawLine(
        color = Color.White.copy(alpha = 0.16f),
        start = Offset(feltRect.left + 8f, headY),
        end = Offset(feltRect.right - 8f, headY),
        strokeWidth = 1.6f
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.22f),
        radius = 4f,
        center = Offset(feltRect.center.x, headY)
    )
    // Foot spot mark
    val footY = feltRect.top + (0.52f / PoolEngine.TABLE_HEIGHT) * feltRect.height
    drawCircle(
        color = Color.White.copy(alpha = 0.18f),
        radius = 4f,
        center = Offset(feltRect.center.x, footY)
    )

    // Diamond rail sights
    val sightColor = Color(0xFFD9C7A3).copy(alpha = 0.65f)
    for (frac in listOf(0.25f, 0.5f, 0.75f)) {
        val sx = feltRect.left + feltRect.width * frac
        drawCircle(sightColor, radius = 2.6f, center = Offset(sx, rail * 0.45f))
        drawCircle(sightColor, radius = 2.6f, center = Offset(sx, tableHeight - rail * 0.45f))
    }
    for (frac in listOf(0.18f, 0.34f, 0.66f, 0.82f)) {
        val sy = feltRect.top + feltRect.height * frac
        drawCircle(sightColor, radius = 2.6f, center = Offset(rail * 0.45f, sy))
        drawCircle(sightColor, radius = 2.6f, center = Offset(tableWidth - rail * 0.45f, sy))
    }
}

private fun DrawScope.drawPoolBall(
    ball: PoolBall,
    center: Offset,
    radius: Float,
    cueColor: Color,
    textMeasurer: TextMeasurer
) {
    // Grounded soft shadow
    drawCircle(
        color = Color.Black.copy(alpha = 0.32f),
        radius = radius * 0.96f,
        center = Offset(center.x + radius * 0.18f, center.y + radius * 0.24f)
    )

    val baseColor = if (ball.isCue) cueColor else ballColorFor(ball.id)

    if (!ball.isCue && ball.id > 8) {
        // Striped ball: ivory shell with colored center band
        drawCircle(color = Color(0xFFF6F5F0), radius = radius, center = center)
        drawRoundRect(
            color = baseColor,
            topLeft = Offset(center.x - radius * 0.92f, center.y - radius * 0.48f),
            size = Size(radius * 1.84f, radius * 0.96f),
            cornerRadius = CornerRadius(radius * 0.35f, radius * 0.35f)
        )
    } else {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(baseColor.copy(alpha = 1f), baseColor.darken(0.28f)),
                center = Offset(center.x - radius * 0.28f, center.y - radius * 0.28f),
                radius = radius * 1.4f
            ),
            radius = radius,
            center = center
        )
    }

    // Number badge for object balls
    if (!ball.isCue) {
        val badgeRadius = radius * 0.48f
        drawCircle(color = Color.White.copy(alpha = 0.94f), radius = badgeRadius, center = center)
        val label = ball.id.toString()
        val fontSize = (radius * 0.68f).toSp()
        val measured = textMeasurer.measure(
            text = label,
            style = TextStyle(
                color = Color(0xFF121820),
                fontSize = fontSize,
                fontWeight = FontWeight.Bold
            )
        )
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(
                center.x - measured.size.width * 0.5f,
                center.y - measured.size.height * 0.5f
            )
        )
    }

    // Specular glossy highlight
    drawCircle(
        color = Color.White.copy(alpha = 0.42f),
        radius = radius * 0.26f,
        center = Offset(center.x - radius * 0.32f, center.y - radius * 0.34f)
    )
}

private fun ballColorFor(id: Int): Color = when (id) {
    1, 9 -> Color(0xFFF2C12E)   // Yellow
    2, 10 -> Color(0xFF1F66C2)  // Blue
    3, 11 -> Color(0xFFD63B32)  // Red
    4, 12 -> Color(0xFF7244A8)  // Purple
    5, 13 -> Color(0xFFE87A24)  // Orange
    6, 14 -> Color(0xFF1E8A4C)  // Green
    7, 15 -> Color(0xFF8C2633)  // Maroon
    8 -> Color(0xFF1A1E24)      // 8-ball black
    else -> Color(0xFF607D8B)
}

private fun Color.darken(factor: Float): Color = Color(
    red = (red * (1f - factor)).coerceIn(0f, 1f),
    green = (green * (1f - factor)).coerceIn(0f, 1f),
    blue = (blue * (1f - factor)).coerceIn(0f, 1f),
    alpha = alpha
)

private const val RAIL_FRACTION = 0.062f
