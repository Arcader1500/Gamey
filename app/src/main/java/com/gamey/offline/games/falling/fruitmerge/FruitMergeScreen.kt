package com.gamey.offline.games.falling.fruitmerge

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamey.offline.core.ui.BurstParticle
import com.gamey.offline.core.ui.GameDialogShape
import com.gamey.offline.core.ui.GameHud
import com.gamey.offline.core.ui.GameMotion
import com.gamey.offline.core.ui.GamePalette
import com.gamey.offline.core.ui.HudStatPill
import com.gamey.offline.core.ui.LocalGameHaptics
import com.gamey.offline.core.ui.LocalGamePalette
import com.gamey.offline.core.ui.ParticleBurstOverlay
import com.gamey.offline.core.ui.PillShape
import com.gamey.offline.core.ui.createParticleBurst
import com.gamey.offline.core.ui.rememberReducedMotion
import com.gamey.offline.core.ui.shakeOffset
import com.gamey.offline.registry.DifficultyTier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FruitMergeScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()

    val engine = remember(difficulty) { FruitMergeEngine(difficulty) }
    var frameTick by remember { mutableIntStateOf(0) }
    var resultRecorded by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var particles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "dangerPulse")
    val dangerPulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = GameMotion.WinPulseMs / 2),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dangerPulseAlpha"
    )

    // 60fps physics loop driven by withFrameNanos.
    LaunchedEffect(engine) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    engine.step(dt)
                    val merges = engine.consumeMergeEvents()
                    if (merges.isNotEmpty()) {
                        haptics.moveSnap()
                        var megaBurst = false
                        val newParticles = mutableListOf<BurstParticle>()
                        for (m in merges) {
                            if (m.newTier == null) megaBurst = true
                            if (!reducedMotion && containerWidthPx > 0f && containerHeightPx > 0f) {
                                val px = (m.x / FruitMergeEngine.CONTAINER_WIDTH) * containerWidthPx
                                val py = (m.y / FruitMergeEngine.CONTAINER_HEIGHT) * containerHeightPx
                                val color = fruitColors(m.newTier ?: FruitMergeEngine.MAX_TIER, palette).first
                                newParticles += createParticleBurst(
                                    originX = px,
                                    originY = py,
                                    colors = listOf(color, palette.accentAmber, palette.neutralPieceLight),
                                    count = if (m.newTier == null) 28 else 12 + (m.newTier.coerceAtMost(6)),
                                    speedMin = if (m.newTier == null) 140f else 80f,
                                    speedMax = if (m.newTier == null) 380f else 240f,
                                    radiusMin = 3f,
                                    radiusMax = if (m.newTier == null) 8.5f else 6f,
                                    lifetimeMs = if (m.newTier == null) 720L else 460L
                                )
                            }
                        }
                        if (newParticles.isNotEmpty()) {
                            particles = (particles + newParticles).takeLast(90)
                        }
                        if (megaBurst) {
                            shakeTrigger++
                        }
                    }
                    frameTick++
                }
                lastNanos = frameNanos
            }
        }
    }

    val isGameOver = remember(frameTick) { engine.isGameOver }
    LaunchedEffect(isGameOver) {
        if (isGameOver && !resultRecorded) {
            resultRecorded = true
            haptics.invalidAction()
            shakeTrigger++
            onScoreRecorded(engine.score, engine.highestTierReached >= FruitMergeEngine.MAX_TIER)
        }
    }

    fun restart() {
        engine.reset(keepBest = true)
        resultRecorded = false
        particles = emptyList()
        isDragging = false
        frameTick++
    }

    val currentFruits = remember(frameTick) { engine.fruits() }
    val score = remember(frameTick) { engine.score }
    val bestScore = remember(frameTick) { engine.bestScore }
    val nextTier = remember(frameTick) { engine.nextTier }
    val currentTier = remember(frameTick) { engine.currentTier }
    val aimX = remember(frameTick) { engine.aimX }
    val canDrop = remember(frameTick) { engine.canDrop }
    val isInDanger = remember(frameTick) { engine.isInDanger }
    val dangerProgress = remember(frameTick) { engine.dangerProgress }

    val containerShape = RoundedCornerShape(
        topStart = 12.dp,
        topEnd = 12.dp,
        bottomStart = 24.dp,
        bottomEnd = 24.dp
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = FruitMergeGame.title,
            difficulty = difficulty,
            subtitle = "Best Fruit: ${FruitMergeEngine.TIERS[engine.highestTierReached].name}",
            onExit = onExit,
            rulesSummary = FruitMergeGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HudStatPill(label = "Score", value = score.toString())
            HudStatPill(label = "Best", value = bestScore.toString())
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Next",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Canvas(modifier = Modifier.size(28.dp)) {
                    drawFruit(
                        tier = nextTier,
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.42f,
                        palette = palette
                    )
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            val jarBg = MaterialTheme.colorScheme.surfaceContainerLow
            val jarBorder = if (isInDanger) palette.accentCoral else MaterialTheme.colorScheme.outlineVariant
            val dangerColor = palette.accentCoral
            val guideColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDragging) 0.28f else 0.14f)

            Box(
                modifier = Modifier
                    .aspectRatio(FruitMergeEngine.CONTAINER_WIDTH / FruitMergeEngine.CONTAINER_HEIGHT)
                    .shakeOffset(trigger = shakeTrigger, amplitudeDp = 6f, durationMs = 260)
                    .clip(containerShape)
                    .background(jarBg)
                    .border(width = if (isInDanger) 2.5.dp else 2.dp, color = jarBorder, shape = containerShape)
                    .onSizeChanged { size ->
                        containerWidthPx = size.width.toFloat()
                        containerHeightPx = size.height.toFloat()
                    }
                    .pointerInput(engine, isGameOver) {
                        if (isGameOver) return@pointerInput
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: continue
                                val normX = (change.position.x / size.width.toFloat().coerceAtLeast(1f)) *
                                    FruitMergeEngine.CONTAINER_WIDTH
                                when (event.type) {
                                    PointerEventType.Press -> {
                                        isDragging = true
                                        engine.setAimX(normX)
                                        change.consume()
                                    }
                                    PointerEventType.Move -> {
                                        if (isDragging) {
                                            engine.setAimX(normX)
                                            change.consume()
                                        }
                                    }
                                    PointerEventType.Release -> {
                                        if (isDragging) {
                                            engine.setAimX(normX)
                                            if (engine.dropFruit()) {
                                                haptics.moveSnap()
                                            }
                                            isDragging = false
                                            change.consume()
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val scaleX = size.width / FruitMergeEngine.CONTAINER_WIDTH
                    val scaleY = size.height / FruitMergeEngine.CONTAINER_HEIGHT
                    val scale = minOf(scaleX, scaleY)

                    // Subtle jar sheen on left wall.
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.06f), Color.Transparent),
                            startX = 0f,
                            endX = size.width * 0.14f
                        )
                    )

                    // Dashed danger line near top.
                    val dangerY = FruitMergeEngine.DANGER_LINE_Y * scaleY
                    val lineAlpha = if (isInDanger) {
                        if (reducedMotion) 0.9f else dangerPulseAlpha
                    } else {
                        0.32f
                    }
                    drawLine(
                        color = dangerColor.copy(alpha = lineAlpha),
                        start = Offset(0f, dangerY),
                        end = Offset(size.width, dangerY),
                        strokeWidth = if (isInDanger) 3.dp.toPx() else 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                    )

                    // Subtle progress bar along danger line when counting down.
                    if (dangerProgress > 0.01f) {
                        drawRect(
                            color = dangerColor.copy(alpha = 0.72f),
                            topLeft = Offset(0f, dangerY - 2.dp.toPx()),
                            size = Size(size.width * dangerProgress, 4.dp.toPx())
                        )
                    }

                    // Drop preview guide and fruit.
                    if (!isGameOver && canDrop) {
                        val previewX = aimX * scaleX
                        val previewY = FruitMergeEngine.DROP_Y * scaleY
                        val previewR = FruitMergeEngine.TIERS[currentTier].radius * scale
                        drawLine(
                            color = guideColor,
                            start = Offset(previewX, previewY + previewR * 0.9f),
                            end = Offset(previewX, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                        )
                        drawFruit(
                            tier = currentTier,
                            center = Offset(previewX, previewY),
                            radius = previewR,
                            palette = palette
                        )
                    }

                    // Active physics fruits.
                    for (fruit in currentFruits) {
                        val cx = fruit.x * scaleX
                        val cy = fruit.y * scaleY
                        val popScale = if (!reducedMotion && fruit.popTimer > 0f) {
                            1f + sin((fruit.popTimer / 0.22f) * PI).toFloat() * 0.20f
                        } else {
                            1f
                        }
                        drawFruit(
                            tier = fruit.tier,
                            center = Offset(cx, cy),
                            radius = fruit.radius * scale * popScale,
                            palette = palette
                        )
                    }
                }

                ParticleBurstOverlay(
                    particles = particles,
                    modifier = Modifier.matchParentSize(),
                    onAllExpired = { particles = emptyList() }
                )
            }
        }

        Text(
            text = "Drag to aim • Release to drop",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 14.dp)
        )
    }

    if (isGameOver) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Jar Overflowed") },
            text = {
                Text(
                    "Score: $score • Best: $bestScore\n" +
                        "Highest Fruit: ${FruitMergeEngine.TIERS[engine.highestTierReached].name} " +
                        "• Merges: ${engine.mergesCount}"
                )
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

private fun fruitColors(tier: Int, palette: GamePalette): Pair<Color, Color> = when (tier) {
    0 -> Color(0xFFE53935) to Color(0xFFB71C1C) // Cherry
    1 -> Color(0xFFF06292) to Color(0xFFC2185B) // Strawberry
    2 -> Color(0xFF9C6ADE) to Color(0xFF5E35B1) // Grape
    3 -> Color(0xFFFF9800) to Color(0xFFE65100) // Clementine
    4 -> Color(0xFFFFB74D) to Color(0xFFEF6C00) // Orange
    5 -> Color(0xFFEF5350) to Color(0xFFC62828) // Apple
    6 -> Color(0xFFAED581) to Color(0xFF689F38) // Pear
    7 -> Color(0xFFFFAB91) to Color(0xFFD84315) // Peach
    8 -> Color(0xFFFFD54F) to Color(0xFFF9A825) // Pineapple
    else -> palette.accentSage to Color(0xFF2E7D32) // Melon
}

private fun DrawScope.drawFruit(
    tier: Int,
    center: Offset,
    radius: Float,
    palette: GamePalette
) {
    val (fill, rim) = fruitColors(tier, palette)
    val leafGreen = Color(0xFF4CAF50)
    val stemBrown = Color(0xFF6D4C41)

    // Main body with subtle radial gradient.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.28f), fill, rim),
            center = Offset(center.x - radius * 0.28f, center.y - radius * 0.28f),
            radius = radius * 1.4f
        ),
        radius = radius,
        center = center
    )

    // Tier-specific vector details.
    when (tier) {
        0 -> { // Cherry stem
            drawLine(
                color = stemBrown,
                start = Offset(center.x, center.y - radius * 0.85f),
                end = Offset(center.x + radius * 0.22f, center.y - radius * 1.32f),
                strokeWidth = (radius * 0.14f).coerceAtLeast(1.5f),
                cap = StrokeCap.Round
            )
        }
        1 -> { // Strawberry seeds + tiny cap
            val seedColor = Color(0xFFFFEB3B).copy(alpha = 0.85f)
            for (i in 0 until 5) {
                val a = (i / 5f) * (2 * PI).toFloat()
                drawCircle(
                    color = seedColor,
                    radius = (radius * 0.08f).coerceAtLeast(1f),
                    center = Offset(
                        center.x + cos(a) * radius * 0.48f,
                        center.y + sin(a) * radius * 0.42f + radius * 0.08f
                    )
                )
            }
            drawOval(
                color = leafGreen,
                topLeft = Offset(center.x - radius * 0.34f, center.y - radius * 1.05f),
                size = Size(radius * 0.68f, radius * 0.3f)
            )
        }
        2 -> { // Grape highlight cluster bubbles
            val bubble = Color.White.copy(alpha = 0.18f)
            drawCircle(bubble, radius * 0.24f, Offset(center.x - radius * 0.26f, center.y - radius * 0.1f))
            drawCircle(bubble, radius * 0.22f, Offset(center.x + radius * 0.22f, center.y - radius * 0.22f))
        }
        3, 4 -> { // Citrus leaf
            drawOval(
                color = leafGreen,
                topLeft = Offset(center.x, center.y - radius * 1.12f),
                size = Size(radius * 0.42f, radius * 0.24f)
            )
        }
        5, 6, 7 -> { // Apple / Pear / Peach stem + leaf
            drawLine(
                color = stemBrown,
                start = Offset(center.x, center.y - radius * 0.78f),
                end = Offset(center.x + radius * 0.08f, center.y - radius * 1.18f),
                strokeWidth = (radius * 0.10f).coerceAtLeast(2f),
                cap = StrokeCap.Round
            )
            drawOval(
                color = leafGreen,
                topLeft = Offset(center.x + radius * 0.04f, center.y - radius * 1.14f),
                size = Size(radius * 0.38f, radius * 0.2f)
            )
        }
        8 -> { // Pineapple crosshatch + spiky crown
            val hatch = Color(0xFFE65100).copy(alpha = 0.32f)
            drawLine(hatch, Offset(center.x - radius * 0.55f, center.y - radius * 0.3f), Offset(center.x + radius * 0.55f, center.y + radius * 0.45f), 2f)
            drawLine(hatch, Offset(center.x + radius * 0.55f, center.y - radius * 0.3f), Offset(center.x - radius * 0.55f, center.y + radius * 0.45f), 2f)
            val crown = Path().apply {
                moveTo(center.x - radius * 0.35f, center.y - radius * 0.85f)
                lineTo(center.x - radius * 0.15f, center.y - radius * 1.24f)
                lineTo(center.x, center.y - radius * 0.95f)
                lineTo(center.x + radius * 0.15f, center.y - radius * 1.24f)
                lineTo(center.x + radius * 0.35f, center.y - radius * 0.85f)
                close()
            }
            drawPath(crown, color = leafGreen)
        }
        else -> { // Melon dark stripes
            val stripe = Color(0xFF1B5E20).copy(alpha = 0.55f)
            val stroke = Stroke(width = (radius * 0.12f).coerceAtLeast(2f), cap = StrokeCap.Round)
            drawArc(
                color = stripe,
                startAngle = 115f,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = Offset(center.x - radius * 0.82f, center.y - radius * 0.92f),
                size = Size(radius * 0.8f, radius * 1.84f),
                style = stroke
            )
            drawArc(
                color = stripe,
                startAngle = -65f,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = Offset(center.x + radius * 0.02f, center.y - radius * 0.92f),
                size = Size(radius * 0.8f, radius * 1.84f),
                style = stroke
            )
        }
    }

    // Crisp rim outline.
    drawCircle(
        color = rim.copy(alpha = 0.72f),
        radius = radius,
        center = center,
        style = Stroke(width = (radius * 0.06f).coerceAtLeast(1.2f))
    )

    // Glossy top-left sheen.
    drawCircle(
        color = Color.White.copy(alpha = 0.34f),
        radius = radius * 0.24f,
        center = Offset(center.x - radius * 0.34f, center.y - radius * 0.34f)
    )

    // Subtle friendly face on tier >= 1.
    if (tier >= 1 && radius >= 12f) {
        val eyeColor = Color(0xFF1E293B).copy(alpha = 0.75f)
        val eyeR = (radius * 0.07f).coerceAtLeast(1.4f)
        val eyeY = center.y + radius * 0.04f
        val eyeDx = radius * 0.24f
        drawCircle(eyeColor, eyeR, Offset(center.x - eyeDx, eyeY))
        drawCircle(eyeColor, eyeR, Offset(center.x + eyeDx, eyeY))
        drawArc(
            color = eyeColor,
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.14f, eyeY + radius * 0.04f),
            size = Size(radius * 0.28f, radius * 0.18f),
            style = Stroke(width = (radius * 0.045f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
        )
    }
}
