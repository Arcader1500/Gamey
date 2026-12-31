package com.gamey.offline.games.falling.tetris

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamey.offline.core.ui.BurstParticle
import com.gamey.offline.core.ui.GameDialogShape
import com.gamey.offline.core.ui.GameHud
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
import kotlin.math.abs

@Composable
fun TetrisScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()

    val engine = remember(difficulty) { TetrisEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var resultRecorded by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var particles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var boardWidthPx by remember { mutableFloatStateOf(0f) }
    var boardHeightPx by remember { mutableFloatStateOf(0f) }
    var flashRows by remember { mutableStateOf<List<Int>>(emptyList()) }
    var clearBanner by remember { mutableStateOf<String?>(null) }
    val flashAlpha = remember { Animatable(0f) }

    var lastHandledClearNonce by remember(engine) { mutableIntStateOf(0) }
    var lastHandledHardDropNonce by remember(engine) { mutableIntStateOf(0) }

    // 60fps loop driving deterministic step(dtMs).
    LaunchedEffect(engine) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtMs = ((frameNanos - lastNanos) / 1_000_000L).coerceIn(0L, 100L)
                    if (!engine.isPaused && !engine.isGameOver) {
                        engine.step(dtMs)
                        version++
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    val clearNonce = remember(version) { engine.lastClearNonce }
    val hardDropNonce = remember(version) { engine.hardDropNonce }
    val isGameOver = remember(version) { engine.isGameOver }
    val isPaused = remember(version) { engine.isPaused }

    LaunchedEffect(clearNonce) {
        if (clearNonce > lastHandledClearNonce) {
            lastHandledClearNonce = clearNonce
            val rows = engine.lastClearedRows
            flashRows = rows
            clearBanner = engine.lastClearLabel
            haptics.winComplete()
            if (!reducedMotion && boardWidthPx > 0f && boardHeightPx > 0f && rows.isNotEmpty()) {
                val cellH = boardHeightPx / TetrisEngine.ROWS
                val newParticles = mutableListOf<BurstParticle>()
                val burstColors = listOf(
                    palette.accentTeal,
                    palette.accentAmber,
                    palette.accentCoral,
                    palette.neutralPieceLight
                )
                for (r in rows) {
                    val y = (r + 0.5f) * cellH
                    newParticles += createParticleBurst(
                        originX = boardWidthPx * 0.28f,
                        originY = y,
                        colors = burstColors,
                        count = 8,
                        speedMin = 70f,
                        speedMax = 210f,
                        lifetimeMs = 460L
                    )
                    newParticles += createParticleBurst(
                        originX = boardWidthPx * 0.72f,
                        originY = y,
                        colors = burstColors,
                        count = 8,
                        speedMin = 70f,
                        speedMax = 210f,
                        lifetimeMs = 460L
                    )
                }
                particles = (particles + newParticles).takeLast(80)
                flashAlpha.snapTo(0.85f)
                flashAlpha.animateTo(0f, animationSpec = tween(260))
            }
            flashRows = emptyList()
        }
    }

    LaunchedEffect(hardDropNonce) {
        if (hardDropNonce > lastHandledHardDropNonce) {
            lastHandledHardDropNonce = hardDropNonce
            shakeTrigger++
        }
    }

    LaunchedEffect(isGameOver) {
        if (isGameOver && !resultRecorded) {
            resultRecorded = true
            haptics.invalidAction()
            shakeTrigger++
            onScoreRecorded(engine.score, false)
        }
    }

    fun restart() {
        engine.reset(keepBest = true)
        resultRecorded = false
        particles = emptyList()
        flashRows = emptyList()
        clearBanner = null
        lastHandledClearNonce = 0
        lastHandledHardDropNonce = 0
        version++
    }

    val board = remember(version) { engine.boardSnapshot() }
    val activeCells = remember(version) { engine.activeCells() }
    val activeType = remember(version) { engine.activePiece.type }
    val ghostCells = remember(version) { engine.ghostCells() }
    val nextType = remember(version) { engine.nextType }
    val holdType = remember(version) { engine.holdType }
    val canHold = remember(version) { engine.canHold }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = TetrisGame.title,
            difficulty = difficulty,
            subtitle = "Level ${engine.level} • ${engine.linesCleared} lines",
            onExit = onExit,
            rulesSummary = TetrisGame.rulesSummary,
            onRestart = ::restart,
            actions = {
                IconButton(
                    onClick = {
                        engine.togglePause()
                        version++
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (isPaused) "Resume" else "Pause",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        )

        // Compact stats + Hold / Next preview bar.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniPiecePreview(
                label = "Hold",
                type = holdType,
                dimmed = !canHold,
                palette = palette
            )
            HudStatPill(label = "Score", value = engine.score.toString())
            HudStatPill(label = "Best", value = engine.bestScore.toString())
            MiniPiecePreview(
                label = "Next",
                type = nextType,
                dimmed = false,
                palette = palette
            )
        }

        // Main 10x20 Tetris board with swipe/tap controls.
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val boardBg = MaterialTheme.colorScheme.surfaceContainerLow
            val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
            val boardBorder = MaterialTheme.colorScheme.outlineVariant
            val boardShape = RoundedCornerShape(16.dp)

            Box(
                modifier = Modifier
                    .aspectRatio(TetrisEngine.COLS.toFloat() / TetrisEngine.ROWS.toFloat())
                    .shakeOffset(trigger = shakeTrigger, amplitudeDp = 5.5f, durationMs = 220)
                    .clip(boardShape)
                    .background(boardBg)
                    .border(2.dp, boardBorder, boardShape)
                    .onSizeChanged { size ->
                        boardWidthPx = size.width.toFloat()
                        boardHeightPx = size.height.toFloat()
                    }
                    .pointerInput(engine) {
                        detectTapGestures {
                            if (!engine.isPaused && !engine.isGameOver && engine.rotateCW()) {
                                haptics.moveSnap()
                                version++
                            }
                        }
                    }
                    .pointerInput(engine) {
                        var accumX = 0f
                        var accumY = 0f
                        var hardDroppedThisGesture = false
                        detectDragGestures(
                            onDragStart = {
                                accumX = 0f
                                accumY = 0f
                                hardDroppedThisGesture = false
                            },
                            onDrag = { change, dragAmount ->
                                if (engine.isPaused || engine.isGameOver || hardDroppedThisGesture) return@detectDragGestures
                                change.consume()
                                val stepX = (size.width / TetrisEngine.COLS.toFloat()).coerceAtLeast(18f) * 0.85f
                                val stepY = (size.height / TetrisEngine.ROWS.toFloat()).coerceAtLeast(18f) * 0.85f

                                accumX += dragAmount.x
                                accumY += dragAmount.y

                                // Horizontal sliding per column step.
                                while (accumX >= stepX) {
                                    accumX -= stepX
                                    if (engine.moveRight()) {
                                        haptics.moveSnap()
                                        version++
                                    }
                                }
                                while (accumX <= -stepX) {
                                    accumX += stepX
                                    if (engine.moveLeft()) {
                                        haptics.moveSnap()
                                        version++
                                    }
                                }

                                // Downward swipe soft-drops.
                                while (accumY >= stepY) {
                                    accumY -= stepY
                                    if (engine.softDrop()) {
                                        version++
                                    }
                                }

                                // Quick upward swipe hard-drops.
                                if (accumY <= -stepY * 1.8f && abs(dragAmount.y) > abs(dragAmount.x)) {
                                    hardDroppedThisGesture = true
                                    engine.hardDrop()
                                    haptics.moveSnap()
                                    version++
                                }
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cellW = size.width / TetrisEngine.COLS
                    val cellH = size.height / TetrisEngine.ROWS

                    // Subtle grid lines.
                    for (c in 1 until TetrisEngine.COLS) {
                        val x = c * cellW
                        drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    }
                    for (r in 1 until TetrisEngine.ROWS) {
                        val y = r * cellH
                        drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    }

                    // Locked blocks.
                    for (r in 0 until TetrisEngine.ROWS) {
                        for (c in 0 until TetrisEngine.COLS) {
                            val t = board[r][c] ?: continue
                            drawBeveledBlock(
                                row = r,
                                col = c,
                                cellW = cellW,
                                cellH = cellH,
                                color = tetrominoColor(t, palette)
                            )
                        }
                    }

                    // Ghost piece outline.
                    if (!isGameOver) {
                        val ghostColor = tetrominoColor(activeType, palette)
                        for (g in ghostCells) {
                            if (g.row < 0) continue
                            val pad = 2f
                            drawRoundRect(
                                color = ghostColor.copy(alpha = 0.28f),
                                topLeft = Offset(g.col * cellW + pad, g.row * cellH + pad),
                                size = Size(cellW - pad * 2, cellH - pad * 2),
                                cornerRadius = CornerRadius(cellW * 0.18f, cellH * 0.18f),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }

                    // Active falling piece.
                    if (!isGameOver) {
                        val activeColor = tetrominoColor(activeType, palette)
                        for (cell in activeCells) {
                            if (cell.row < 0) continue
                            drawBeveledBlock(
                                row = cell.row,
                                col = cell.col,
                                cellW = cellW,
                                cellH = cellH,
                                color = activeColor
                            )
                        }
                    }

                    // Line clear flash overlay.
                    if (flashAlpha.value > 0.01f && flashRows.isNotEmpty()) {
                        for (r in flashRows) {
                            drawRect(
                                color = Color.White.copy(alpha = flashAlpha.value),
                                topLeft = Offset(0f, r * cellH),
                                size = Size(size.width, cellH)
                            )
                        }
                    }
                }

                ParticleBurstOverlay(
                    particles = particles,
                    modifier = Modifier.matchParentSize(),
                    onAllExpired = { particles = emptyList() }
                )

                if (isPaused) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Paused",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Button(
                                onClick = {
                                    engine.resume()
                                    version++
                                },
                                shape = PillShape
                            ) {
                                Text("Resume")
                            }
                        }
                    }
                } else if (clearBanner != null && flashAlpha.value > 0.05f) {
                    Text(
                        text = clearBanner.orEmpty(),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.accentAmber,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                                shape = PillShape
                            )
                            .padding(horizontal = 18.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Compact one-handed bottom action bar (no clunky D-pad).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = {
                    if (engine.holdPiece()) {
                        haptics.moveSnap()
                        version++
                    } else {
                        haptics.invalidAction()
                    }
                },
                enabled = canHold && !isPaused && !isGameOver,
                shape = PillShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Hold", fontWeight = FontWeight.SemiBold)
            }
            FilledTonalButton(
                onClick = {
                    if (engine.rotateCW()) {
                        haptics.moveSnap()
                        version++
                    }
                },
                enabled = !isPaused && !isGameOver,
                shape = PillShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Rotate", fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = {
                    engine.hardDrop()
                    haptics.moveSnap()
                    version++
                },
                enabled = !isPaused && !isGameOver,
                shape = PillShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Drop", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (isGameOver) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Game Over") },
            text = {
                Text(
                    "Score: ${engine.score} • Best: ${engine.bestScore}\n" +
                        "Lines: ${engine.linesCleared} • Level: ${engine.level}"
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

@Composable
private fun MiniPiecePreview(
    label: String,
    type: TetrominoType?,
    dimmed: Boolean,
    palette: GamePalette
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Canvas(modifier = Modifier.size(34.dp)) {
            if (type == null) return@Canvas
            val cells = TetrisEngine.cellsFor(type, 0)
            val minR = cells.minOf { it.row }
            val maxR = cells.maxOf { it.row }
            val minC = cells.minOf { it.col }
            val maxC = cells.maxOf { it.col }
            val pieceW = maxC - minC + 1
            val pieceH = maxR - minR + 1
            val cellSize = minOf(size.width / 4.2f, size.height / 3.2f)
            val offsetX = (size.width - pieceW * cellSize) / 2f
            val offsetY = (size.height - pieceH * cellSize) / 2f
            val baseColor = tetrominoColor(type, palette).let {
                if (dimmed) it.copy(alpha = 0.4f) else it
            }

            for (cell in cells) {
                val x = offsetX + (cell.col - minC) * cellSize
                val y = offsetY + (cell.row - minR) * cellSize
                drawRoundRect(
                    color = baseColor,
                    topLeft = Offset(x + 1f, y + 1f),
                    size = Size(cellSize - 2f, cellSize - 2f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
        }
    }
}

private fun DrawScope.drawBeveledBlock(
    row: Int,
    col: Int,
    cellW: Float,
    cellH: Float,
    color: Color
) {
    val pad = 1.5f
    val x = col * cellW + pad
    val y = row * cellH + pad
    val w = cellW - pad * 2
    val h = cellH - pad * 2
    val corner = CornerRadius(cellW * 0.16f, cellH * 0.16f)

    // Outer darker bevel.
    drawRoundRect(
        color = lerp(color, Color.Black, 0.28f),
        topLeft = Offset(x, y),
        size = Size(w, h),
        cornerRadius = corner
    )
    // Inner bright face.
    val inset = (w * 0.12f).coerceAtLeast(1.5f)
    drawRoundRect(
        color = color,
        topLeft = Offset(x + inset, y + inset),
        size = Size(w - inset * 2, h - inset * 2),
        cornerRadius = CornerRadius(cellW * 0.12f, cellH * 0.12f)
    )
    // Subtle top glossy highlight.
    drawRoundRect(
        color = Color.White.copy(alpha = 0.26f),
        topLeft = Offset(x + inset, y + inset),
        size = Size(w - inset * 2, (h - inset * 2) * 0.30f),
        cornerRadius = CornerRadius(cellW * 0.10f, cellH * 0.10f)
    )
}

private fun tetrominoColor(type: TetrominoType, palette: GamePalette): Color = when (type) {
    TetrominoType.I -> palette.accentTeal
    TetrominoType.O -> palette.accentAmber
    TetrominoType.T -> palette.accentPurple
    TetrominoType.S -> palette.accentSage
    TetrominoType.Z -> palette.accentCoral
    TetrominoType.J -> palette.accentBlue
    TetrominoType.L -> lerp(palette.accentAmber, palette.accentCoral, 0.52f)
}
