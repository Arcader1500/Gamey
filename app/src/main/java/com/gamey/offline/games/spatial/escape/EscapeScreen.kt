package com.gamey.offline.games.spatial.escape

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun EscapeScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()

    val engine = remember(difficulty) { EscapeEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var resultRecorded by remember { mutableStateOf(false) }
    var showWinDialog by remember { mutableStateOf(false) }
    var boardAreaSizePx by remember { mutableStateOf(IntSize.Zero) }
    var burstParticles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }

    var draggingBlockId by remember { mutableStateOf<Int?>(null) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }

    val targetFlyOut = remember { Animatable(0f) }

    val blocks = remember(version) { engine.blocks }
    val solved = remember(version) { engine.isSolved }
    val level = remember(version) { engine.currentLevel }

    LaunchedEffect(solved, version) {
        if (!solved && engine.moves > 0) {
            while (!engine.isSolved) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    LaunchedEffect(solved) {
        if (solved && !resultRecorded) {
            resultRecorded = true
            haptics.winComplete()
            if (!reducedMotion && boardAreaSizePx.width > 0 && boardAreaSizePx.height > 0) {
                burstParticles = createParticleBurst(
                    originX = boardAreaSizePx.width * 0.85f,
                    originY = boardAreaSizePx.height * 0.45f,
                    colors = listOf(
                        palette.accentCoral,
                        palette.accentAmber,
                        palette.accentTeal,
                        palette.accentBlue
                    ),
                    count = 24
                )
            }
            if (!reducedMotion) {
                targetFlyOut.snapTo(0f)
                targetFlyOut.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 360,
                        easing = GameMotion.DropGravityEasing
                    )
                )
            } else {
                targetFlyOut.snapTo(1f)
            }
            onScoreRecorded(engine.calculateScore(elapsedSeconds), true)
            showWinDialog = true
        } else if (!solved) {
            targetFlyOut.snapTo(0f)
        }
    }

    fun blockColor(block: EscapeBlock): Color {
        if (block.isTarget) return palette.accentCoral
        val cycle = listOf(
            palette.accentBlue,
            palette.accentTeal,
            palette.accentAmber,
            palette.accentPurple,
            palette.accentSage
        )
        return cycle[(block.id - 1).coerceAtLeast(0) % cycle.size]
    }

    fun restart() {
        engine.restart()
        elapsedSeconds = 0
        resultRecorded = false
        showWinDialog = false
        burstParticles = emptyList()
        draggingBlockId = null
        dragOffsetPx = 0f
        version++
    }

    fun nextPuzzle() {
        engine.nextLevel()
        elapsedSeconds = 0
        resultRecorded = false
        showWinDialog = false
        burstParticles = emptyList()
        draggingBlockId = null
        dragOffsetPx = 0f
        version++
    }

    fun undo() {
        if (engine.undo()) {
            haptics.moveSnap()
            draggingBlockId = null
            dragOffsetPx = 0f
            version++
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = EscapeGame.title,
            difficulty = difficulty,
            subtitle = "Level ${engine.currentLevelIndex + 1}/${engine.levelCount} • ${level.name}",
            onExit = onExit,
            onUndo = ::undo,
            undoEnabled = engine.canUndo,
            rulesSummary = EscapeGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = "Moves", value = engine.moves.toString())
            HudStatPill(label = "Best", value = level.optimalMoves.toString())
            HudStatPill(label = "Time", value = "%d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60))
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(20.dp)
                .onSizeChanged { boardAreaSizePx = it },
            contentAlignment = Alignment.Center
        ) {
            val spacing = 5.dp
            val boardPadding = 10.dp
            val boardDp = minOf(maxWidth - 18.dp, maxHeight)
            val innerDp = boardDp - boardPadding * 2
            val cellSize = (innerDp - spacing * (engine.gridSize - 1)) / engine.gridSize
            val density = LocalDensity.current
            val stepPx = with(density) { (cellSize + spacing).toPx() }
            val borderShape = RoundedCornerShape(20.dp)

            Box(contentAlignment = Alignment.Center) {
                // Board frame with right exit gate cutout indicator on row 2
                Box(
                    modifier = Modifier
                        .size(boardDp)
                        .clip(borderShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = borderShape
                        )
                        .padding(boardPadding)
                ) {
                    // Subtle grid slot wells
                    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                        for (r in 0 until engine.gridSize) {
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                                for (c in 0 until engine.gridSize) {
                                    Box(
                                        modifier = Modifier
                                            .size(cellSize)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                MaterialTheme.colorScheme.surfaceContainerHighest.copy(
                                                    alpha = if (r == engine.exitRow) 0.55f else 0.36f
                                                )
                                            )
                                    )
                                }
                            }
                        }
                    }

                    // Exit gate notch drawn cleanly along the right edge of row 2
                    Box(
                        modifier = Modifier
                            .offset(
                                x = innerDp + 2.dp,
                                y = (cellSize + spacing) * engine.exitRow
                            )
                            .width(10.dp)
                            .height(cellSize)
                            .clip(RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp))
                            .background(palette.accentCoral.copy(alpha = 0.85f))
                    )

                    // Sliding blocks layer
                    for (block in blocks) {
                        key(block.id) {
                            val isDragging = draggingBlockId == block.id
                            val widthDp = if (block.orientation == Orientation.HORIZONTAL) {
                                cellSize * block.length + spacing * (block.length - 1)
                            } else {
                                cellSize
                            }
                            val heightDp = if (block.orientation == Orientation.VERTICAL) {
                                cellSize * block.length + spacing * (block.length - 1)
                            } else {
                                cellSize
                            }

                            val baseTargetX = block.col * stepPx
                            val baseTargetY = block.row * stepPx

                            val animX by animateFloatAsState(
                                targetValue = baseTargetX,
                                animationSpec = if (reducedMotion || isDragging) snap() else GameMotion.SlideSpring,
                                label = "blockX"
                            )
                            val animY by animateFloatAsState(
                                targetValue = baseTargetY,
                                animationSpec = if (reducedMotion || isDragging) snap() else GameMotion.SlideSpring,
                                label = "blockY"
                            )

                            val extraDragX = if (isDragging && block.orientation == Orientation.HORIZONTAL) dragOffsetPx else 0f
                            val extraDragY = if (isDragging && block.orientation == Orientation.VERTICAL) dragOffsetPx else 0f
                            val flyOffsetX = if (block.isTarget && solved) targetFlyOut.value * stepPx * 3.2f else 0f
                            val flyAlpha = if (block.isTarget && solved) (1f - targetFlyOut.value * 0.75f).coerceIn(0f, 1f) else 1f
                            val accent = blockColor(block)

                            Box(
                                modifier = Modifier
                                    .zIndex(if (isDragging || block.isTarget) 2f else 1f)
                                    .offset {
                                        IntOffset(
                                            x = (animX + extraDragX + flyOffsetX).roundToInt(),
                                            y = (animY + extraDragY).roundToInt()
                                        )
                                    }
                                    .width(widthDp)
                                    .height(heightDp)
                                    .graphicsLayer {
                                        alpha = flyAlpha
                                        if (isDragging && !reducedMotion) {
                                            scaleX = 1.02f
                                            scaleY = 1.02f
                                        }
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = if (block.isTarget) 0.92f else 0.82f))
                                    .border(
                                        width = if (isDragging) 2.dp else 1.2.dp,
                                        color = Color.White.copy(alpha = if (isDragging) 0.65f else 0.25f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .pointerInput(block.id, solved, stepPx, block.row, block.col) {
                                        if (solved) return@pointerInput
                                        var activeRange = IntRange.EMPTY
                                        var minDeltaPx = 0f
                                        var maxDeltaPx = 0f

                                        detectDragGestures(
                                            onDragStart = {
                                                activeRange = engine.allowedRange(block.id)
                                                val currentPos = if (block.orientation == Orientation.HORIZONTAL) {
                                                    block.col
                                                } else {
                                                    block.row
                                                }
                                                minDeltaPx = (activeRange.first - currentPos) * stepPx
                                                maxDeltaPx = (activeRange.last - currentPos) * stepPx
                                                draggingBlockId = block.id
                                                dragOffsetPx = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                val delta = if (block.orientation == Orientation.HORIZONTAL) {
                                                    dragAmount.x
                                                } else {
                                                    dragAmount.y
                                                }
                                                dragOffsetPx = (dragOffsetPx + delta).coerceIn(minDeltaPx, maxDeltaPx)
                                            },
                                            onDragEnd = {
                                                val currentPos = if (block.orientation == Orientation.HORIZONTAL) {
                                                    block.col
                                                } else {
                                                    block.row
                                                }
                                                val deltaSlots = (dragOffsetPx / stepPx).roundToInt()
                                                val targetPos = (currentPos + deltaSlots).coerceIn(
                                                    activeRange.first,
                                                    activeRange.last
                                                )
                                                draggingBlockId = null
                                                dragOffsetPx = 0f
                                                if (engine.moveBlock(block.id, targetPos)) {
                                                    haptics.moveSnap()
                                                    version++
                                                }
                                            },
                                            onDragCancel = {
                                                draggingBlockId = null
                                                dragOffsetPx = 0f
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (block.isTarget) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 18.dp, height = 6.dp)
                                                .clip(PillShape)
                                                .background(Color.White.copy(alpha = 0.55f))
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Target block",
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                } else {
                                    // Orientation grip bar for clear spatial affordance
                                    val gripW = if (block.orientation == Orientation.HORIZONTAL) 24.dp else 6.dp
                                    val gripH = if (block.orientation == Orientation.HORIZONTAL) 6.dp else 24.dp
                                    Box(
                                        modifier = Modifier
                                            .width(gripW)
                                            .height(gripH)
                                            .clip(PillShape)
                                            .background(Color.White.copy(alpha = 0.35f))
                                    )
                                }
                            }
                        }
                    }
                }

                // Exit gate chevron indicator right outside the board border on row 2
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Exit gate",
                    tint = palette.accentCoral,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(
                            x = 20.dp,
                            y = boardPadding + (cellSize + spacing) * engine.exitRow + (cellSize - 24.dp) / 2
                        )
                        .size(24.dp)
                )
            }

            ParticleBurstOverlay(
                particles = burstParticles,
                modifier = Modifier.matchParentSize(),
                onAllExpired = { burstParticles = emptyList() }
            )
        }
    }

    if (showWinDialog) {
        val score = engine.calculateScore(elapsedSeconds)
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Escaped!") },
            text = {
                Text(
                    "Level ${engine.currentLevelIndex + 1} solved in ${engine.moves} moves (best: ${level.optimalMoves}) • Time %d:%02d • Score: $score"
                        .format(elapsedSeconds / 60, elapsedSeconds % 60)
                )
            },
            confirmButton = {
                Button(onClick = ::nextPuzzle, shape = PillShape) {
                    Text("Next Puzzle")
                }
            },
            dismissButton = {
                TextButton(onClick = ::restart) {
                    Text("Play Again")
                }
            }
        )
    }
}
