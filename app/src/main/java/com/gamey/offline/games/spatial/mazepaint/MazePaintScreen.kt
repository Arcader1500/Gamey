package com.gamey.offline.games.spatial.mazepaint

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.core.engine.grid.GridDirection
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun MazePaintScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current

    val engine = remember(difficulty) { MazePaintEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var resultRecorded by remember { mutableStateOf(false) }
    var wallBumpTrigger by remember { mutableIntStateOf(0) }
    var lastBumpDir by remember { mutableStateOf<GridDirection?>(null) }
    var lastSlideDir by remember { mutableStateOf<GridDirection?>(null) }
    var lastSlideOrigin by remember(difficulty) { mutableStateOf(engine.playerPos) }
    var particles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var mazeWidthPx by remember { mutableFloatStateOf(0f) }
    var mazeHeightPx by remember { mutableFloatStateOf(0f) }
    var cellSizePx by remember { mutableFloatStateOf(0f) }
    var spacingPx by remember { mutableFloatStateOf(0f) }

    val board = remember(version) { engine.board() }
    val playerPos = remember(version) { engine.playerPos }
    val solved = remember(version) { engine.isSolved }

    LaunchedEffect(solved) {
        if (solved && !resultRecorded) {
            resultRecorded = true
            haptics.winComplete()
            if (!reducedMotion && mazeWidthPx > 0f && mazeHeightPx > 0f) {
                val step = cellSizePx + spacingPx
                val playerOriginX = playerPos.col * step + cellSizePx / 2f
                val playerOriginY = playerPos.row * step + cellSizePx / 2f
                val colors = listOf(
                    palette.accentTeal,
                    palette.accentAmber,
                    palette.accentCoral,
                    palette.accentBlue,
                    palette.accentSage
                )
                particles = createParticleBurst(
                    originX = mazeWidthPx / 2f,
                    originY = mazeHeightPx / 2f,
                    colors = colors,
                    count = 26,
                    speedMin = 120f,
                    speedMax = 380f,
                    radiusMin = 4f,
                    radiusMax = 8.5f,
                    lifetimeMs = 780L
                ) + createParticleBurst(
                    originX = playerOriginX,
                    originY = playerOriginY,
                    colors = colors,
                    count = 16,
                    speedMin = 80f,
                    speedMax = 260f,
                    radiusMin = 3.5f,
                    radiusMax = 7f,
                    lifetimeMs = 620L
                )
            }
            onScoreRecorded(engine.calculateScore(), true)
        }
    }

    fun slide(dir: GridDirection) {
        val origin = engine.playerPos
        if (engine.slide(dir)) {
            haptics.moveSnap()
            lastSlideOrigin = origin
            lastSlideDir = dir
            version++
        } else {
            haptics.invalidAction()
            lastBumpDir = dir
            wallBumpTrigger++
        }
    }

    fun restart() {
        engine.reset()
        resultRecorded = false
        lastSlideOrigin = engine.playerPos
        lastSlideDir = null
        lastBumpDir = null
        particles = emptyList()
        version++
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = MazePaintGame.title,
            difficulty = difficulty,
            subtitle = "${engine.rows}×${engine.cols} maze",
            onExit = onExit,
            onUndo = {
                if (engine.undo()) {
                    haptics.moveSnap()
                    lastSlideOrigin = engine.playerPos
                    lastSlideDir = null
                    version++
                }
            },
            undoEnabled = engine.canUndo && !solved,
            rulesSummary = MazePaintGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = "Painted", value = "${engine.paintedTiles}/${engine.totalFloorTiles}")
            HudStatPill(label = "Moves", value = engine.moves.toString())
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp)
                .pointerInput(difficulty) {
                    var dragX = 0f
                    var dragY = 0f
                    var triggered = false
                    detectDragGestures(
                        onDragStart = {
                            dragX = 0f
                            dragY = 0f
                            triggered = false
                        },
                        onDrag = { _, dragAmount ->
                            if (triggered) return@detectDragGestures
                            dragX += dragAmount.x
                            dragY += dragAmount.y
                            val threshold = 42f
                            if (abs(dragX) > threshold || abs(dragY) > threshold) {
                                triggered = true
                                val dir = if (abs(dragX) > abs(dragY)) {
                                    if (dragX > 0) GridDirection.RIGHT else GridDirection.LEFT
                                } else {
                                    if (dragY > 0) GridDirection.DOWN else GridDirection.UP
                                }
                                slide(dir)
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val spacing = 2.dp
            val maxW = (maxWidth - spacing * (engine.cols - 1)) / engine.cols
            val maxH = (maxHeight - spacing * (engine.rows - 1)) / engine.rows
            val cellSize = minOf(maxW, maxH).coerceAtLeast(16.dp)
            val ballSize = cellSize * 0.68f
            val stepPxLocal = with(density) { (cellSize + spacing).toPx() }
            val cellPxLocal = with(density) { cellSize.toPx() }
            val ballPxLocal = with(density) { ballSize.toPx() }
            val centerOffsetPx = (cellPxLocal - ballPxLocal) / 2f

            cellSizePx = cellPxLocal
            spacingPx = with(density) { spacing.toPx() }

            val ballX = remember(difficulty) { Animatable(playerPos.col * stepPxLocal + centerOffsetPx) }
            val ballY = remember(difficulty) { Animatable(playerPos.row * stepPxLocal + centerOffsetPx) }
            val ballScaleX = remember(difficulty) { Animatable(1f) }
            val ballScaleY = remember(difficulty) { Animatable(1f) }

            // Smoothly slide the ball between the previous stop cell and the new stop cell.
            LaunchedEffect(playerPos, stepPxLocal, centerOffsetPx, reducedMotion) {
                val targetX = playerPos.col * stepPxLocal + centerOffsetPx
                val targetY = playerPos.row * stepPxLocal + centerOffsetPx
                val slideDir = lastSlideDir

                if (reducedMotion || slideDir == null) {
                    ballX.snapTo(targetX)
                    ballY.snapTo(targetY)
                    ballScaleX.snapTo(1f)
                    ballScaleY.snapTo(1f)
                    return@LaunchedEffect
                }

                val distCells = abs(playerPos.row - lastSlideOrigin.row) +
                    abs(playerPos.col - lastSlideOrigin.col)
                val durationMs = (80 + distCells * 34).coerceIn(110, 300)
                val spec = tween<Float>(durationMillis = durationMs, easing = GameMotion.SettleEasing)

                val jobX = launch { ballX.animateTo(targetX, spec) }
                val jobY = launch { ballY.animateTo(targetY, spec) }
                jobX.join()
                jobY.join()

                // Tiny squash-and-bounce upon stopping against a wall.
                val horizontal = slideDir == GridDirection.LEFT || slideDir == GridDirection.RIGHT
                if (horizontal) {
                    ballScaleX.snapTo(0.84f)
                    ballScaleY.snapTo(1.16f)
                } else {
                    ballScaleX.snapTo(1.16f)
                    ballScaleY.snapTo(0.84f)
                }
                launch { ballScaleX.animateTo(1f, GameMotion.BounceSpring) }
                launch { ballScaleY.animateTo(1f, GameMotion.BounceSpring) }
            }

            // Tiny bump nudge when sliding directly into a wall.
            LaunchedEffect(wallBumpTrigger, reducedMotion) {
                val dir = lastBumpDir ?: return@LaunchedEffect
                if (wallBumpTrigger == 0 || reducedMotion) return@LaunchedEffect
                val baseX = playerPos.col * stepPxLocal + centerOffsetPx
                val baseY = playerPos.row * stepPxLocal + centerOffsetPx
                val nudge = cellPxLocal * 0.14f
                val nudgeX = when (dir) {
                    GridDirection.LEFT -> -nudge
                    GridDirection.RIGHT -> nudge
                    else -> 0f
                }
                val nudgeY = when (dir) {
                    GridDirection.UP -> -nudge
                    GridDirection.DOWN -> nudge
                    else -> 0f
                }
                ballX.snapTo(baseX + nudgeX)
                ballY.snapTo(baseY + nudgeY)
                launch { ballX.animateTo(baseX, GameMotion.PopSpring) }
                launch { ballY.animateTo(baseY, GameMotion.PopSpring) }
            }

            val wallColor = MaterialTheme.colorScheme.surfaceContainerHighest
            val unpaintedColor = MaterialTheme.colorScheme.surfaceContainerLowest
            val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

            Box(
                modifier = Modifier
                    .shakeOffset(trigger = wallBumpTrigger, amplitudeDp = 4.5f, durationMs = 220)
                    .onSizeChanged { size ->
                        mazeWidthPx = size.width.toFloat()
                        mazeHeightPx = size.height.toFloat()
                    }
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(spacing),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    for (r in 0 until engine.rows) {
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                            for (c in 0 until engine.cols) {
                                val tile = board[r, c]
                                val staggerDelayMs = if (lastSlideDir != null && !reducedMotion) {
                                    val d = abs(r - lastSlideOrigin.row) + abs(c - lastSlideOrigin.col)
                                    (d * 20L).coerceAtMost(180L)
                                } else {
                                    0L
                                }
                                MazePaintCell(
                                    tile = tile,
                                    cellSize = cellSize,
                                    wallColor = wallColor,
                                    unpaintedColor = unpaintedColor,
                                    paintedColor = palette.accentTeal,
                                    borderColor = borderColor,
                                    staggerDelayMs = staggerDelayMs,
                                    reducedMotion = reducedMotion
                                )
                            }
                        }
                    }
                }

                // Floating player ball gliding smoothly over the painted grid.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .graphicsLayer {
                            translationX = ballX.value
                            translationY = ballY.value
                            scaleX = ballScaleX.value
                            scaleY = ballScaleY.value
                        }
                        .winPulse(active = solved, minScale = 0.94f, maxScale = 1.12f)
                        .size(ballSize)
                        .clip(CircleShape)
                        .background(palette.accentAmber)
                        .border(2.dp, palette.neutralPieceLight, CircleShape)
                )

                ParticleBurstOverlay(
                    particles = particles,
                    modifier = Modifier.matchParentSize(),
                    onAllExpired = { particles = emptyList() }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilledTonalIconButton(onClick = { slide(GridDirection.UP) }, enabled = !solved) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Up")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FilledTonalIconButton(onClick = { slide(GridDirection.LEFT) }, enabled = !solved) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Left")
                }
                Spacer(modifier = Modifier.size(48.dp))
                FilledTonalIconButton(onClick = { slide(GridDirection.RIGHT) }, enabled = !solved) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Right")
                }
            }
            FilledTonalIconButton(onClick = { slide(GridDirection.DOWN) }, enabled = !solved) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Down")
            }
        }
    }

    if (solved) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Maze Painted!") },
            text = {
                Text("Covered all ${engine.totalFloorTiles} tiles in ${engine.moves} moves • Score: ${engine.calculateScore()}")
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
private fun MazePaintCell(
    tile: MazeTile,
    cellSize: Dp,
    wallColor: Color,
    unpaintedColor: Color,
    paintedColor: Color,
    borderColor: Color,
    staggerDelayMs: Long,
    reducedMotion: Boolean
) {
    val targetBg = when (tile) {
        MazeTile.WALL -> wallColor
        MazeTile.UNPAINTED -> unpaintedColor
        MazeTile.PAINTED -> paintedColor
    }
    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else GameMotion.StandardMs,
            delayMillis = if (tile == MazeTile.PAINTED && !reducedMotion) staggerDelayMs.toInt() else 0,
            easing = GameMotion.SettleEasing
        ),
        label = "mazePaintCellBg"
    )

    val scaleAnim = remember { Animatable(1f) }
    var previousTile by remember { mutableStateOf(tile) }

    LaunchedEffect(tile, reducedMotion) {
        val prev = previousTile
        previousTile = tile
        if (reducedMotion) {
            scaleAnim.snapTo(1f)
            return@LaunchedEffect
        }
        if (prev != MazeTile.PAINTED && tile == MazeTile.PAINTED) {
            if (staggerDelayMs > 0L) delay(staggerDelayMs)
            scaleAnim.snapTo(0.80f)
            scaleAnim.animateTo(1f, animationSpec = GameMotion.PopSpring)
        }
    }

    Box(
        modifier = Modifier
            .size(cellSize)
            .graphicsLayer {
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
            }
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .border(0.5.dp, borderColor, RoundedCornerShape(4.dp))
    )
}
