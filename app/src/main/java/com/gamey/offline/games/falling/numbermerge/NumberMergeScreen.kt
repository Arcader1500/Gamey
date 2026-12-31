package com.gamey.offline.games.falling.numbermerge

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamey.offline.core.engine.grid.CellPos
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
import com.gamey.offline.core.ui.winPulse
import com.gamey.offline.registry.DifficultyTier

@Composable
fun NumberMergeScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current

    val engine = remember(difficulty) { NumberMergeEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var winDismissed by remember { mutableStateOf(false) }
    var resultRecorded by remember { mutableStateOf(false) }
    var invalidShakeTrigger by remember { mutableIntStateOf(0) }
    var dropOffsets by remember { mutableStateOf<Map<CellPos, Int>>(emptyMap()) }
    var mergedCell by remember { mutableStateOf<CellPos?>(null) }
    var particles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var boardWidthPx by remember { mutableFloatStateOf(0f) }
    var boardHeightPx by remember { mutableFloatStateOf(0f) }
    var tileSizePx by remember { mutableFloatStateOf(0f) }
    var spacingPx by remember { mutableFloatStateOf(0f) }
    var boardPaddingPx by remember { mutableFloatStateOf(0f) }

    val board = remember(version) { engine.board() }
    val isGameOver = remember(version) { engine.isGameOver }
    val hasWon = remember(version) { engine.hasWon }
    val maxTile = remember(version) { engine.maxTile }

    var prevHasWon by remember(difficulty) { mutableStateOf(false) }

    LaunchedEffect(hasWon, isGameOver) {
        if (hasWon && !prevHasWon && !reducedMotion && boardWidthPx > 0f && boardHeightPx > 0f) {
            particles = (particles + createParticleBurst(
                originX = boardWidthPx / 2f,
                originY = boardHeightPx / 2f,
                colors = listOf(
                    palette.accentAmber,
                    palette.accentTeal,
                    palette.accentCoral,
                    palette.accentBlue,
                    palette.accentPurple,
                    palette.accentSage
                ),
                count = 30,
                speedMin = 130f,
                speedMax = 390f,
                radiusMin = 4f,
                radiusMax = 8.5f,
                lifetimeMs = 780L
            )).takeLast(70)
        }
        prevHasWon = hasWon

        if (!resultRecorded && isGameOver) {
            resultRecorded = true
            if (hasWon) haptics.winComplete() else haptics.invalidAction()
            onScoreRecorded(engine.score, hasWon)
        } else if (hasWon && !winDismissed) {
            haptics.winComplete()
        }
    }

    fun emitMergeBurst(cell: CellPos, newValue: Int, groupSize: Int, isNewHigh: Boolean) {
        if (reducedMotion || tileSizePx <= 0f) return
        val originX = boardPaddingPx + cell.col * (tileSizePx + spacingPx) + tileSizePx / 2f
        val originY = boardPaddingPx + cell.row * (tileSizePx + spacingPx) + tileSizePx / 2f
        val tileColor = numberMergeColor(newValue, palette)
        val count = when {
            isNewHigh -> 22
            groupSize >= 4 -> 18
            else -> 12
        }
        val burst = createParticleBurst(
            originX = originX,
            originY = originY,
            colors = listOf(tileColor, palette.neutralPieceLight, palette.accentAmber),
            count = count,
            speedMin = if (isNewHigh) 110f else 80f,
            speedMax = if (isNewHigh) 300f else 220f,
            radiusMin = 3.5f,
            radiusMax = if (isNewHigh) 7.5f else 6f,
            lifetimeMs = if (isNewHigh) 640L else 480L
        )
        particles = (particles + burst).takeLast(64)
    }

    fun handleTapMerge(r: Int, c: Int) {
        val group = engine.groupAt(r, c)
        val beforeMax = engine.maxTile
        val tappedPos = CellPos(r, c)

        if (engine.tapMerge(r, c)) {
            haptics.moveSnap()
            val afterBoard = engine.board()
            val removedSet = group.toSet()
            val drops = mutableMapOf<CellPos, Int>()
            var landingPos: CellPos? = null

            for (col in 0 until engine.cols) {
                val removedInCol = removedSet.filter { it.col == col }
                if (removedInCol.isEmpty()) continue
                val removedCount = removedInCol.size
                val removedExceptTap = removedInCol.filter { it != tappedPos }
                val keepCount = if (tappedPos.col == col) removedCount - 1 else removedCount

                // Track where each surviving tile lands (from bottom up).
                var targetRow = engine.rows - 1
                for (srcRow in engine.rows - 1 downTo 0) {
                    val srcPos = CellPos(srcRow, col)
                    val survives = srcPos == tappedPos || srcPos !in removedSet
                    if (survives) {
                        val delta = targetRow - srcRow
                        if (delta > 0) {
                            drops[CellPos(targetRow, col)] = delta
                        }
                        if (srcPos == tappedPos) {
                            landingPos = CellPos(targetRow, col)
                        }
                        targetRow--
                    }
                }

                // Newly spawned tiles at the top drop in from above the board.
                for (newRow in 0..targetRow) {
                    drops[CellPos(newRow, col)] = keepCount.coerceAtLeast(1) + (targetRow - newRow).coerceAtMost(1)
                }
                if (removedExceptTap.isNotEmpty() && landingPos == null && tappedPos.col == col) {
                    landingPos = tappedPos
                }
            }

            dropOffsets = drops
            mergedCell = landingPos ?: tappedPos

            val burstPos = mergedCell ?: tappedPos
            val newValue = afterBoard[burstPos.row, burstPos.col]
            emitMergeBurst(
                cell = burstPos,
                newValue = newValue,
                groupSize = group.size,
                isNewHigh = engine.maxTile > beforeMax
            )
            version++
        } else {
            haptics.invalidAction()
            invalidShakeTrigger++
        }
    }

    fun restart() {
        engine.reset()
        winDismissed = false
        resultRecorded = false
        prevHasWon = false
        dropOffsets = emptyMap()
        mergedCell = null
        particles = emptyList()
        version++
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = NumberMergeGame.title,
            difficulty = difficulty,
            subtitle = "${engine.rows}×${engine.cols} • Target ${engine.targetValue}",
            onExit = onExit,
            onUndo = {
                if (engine.undo()) {
                    haptics.moveSnap()
                    dropOffsets = emptyMap()
                    mergedCell = null
                    particles = emptyList()
                    version++
                }
            },
            undoEnabled = engine.canUndo && !isGameOver,
            rulesSummary = NumberMergeGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = "Score", value = engine.score.toString())
            HudStatPill(label = "Highest", value = maxTile.toString())
            HudStatPill(label = "Moves", value = engine.moves.toString())
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            val spacing = 6.dp
            val boardPadding = 8.dp
            val boardPx = minOf(maxWidth, maxHeight)
            val tileSize = (boardPx - spacing * (engine.cols - 1) - boardPadding * 2) / engine.cols

            tileSizePx = with(density) { tileSize.toPx() }
            spacingPx = with(density) { spacing.toPx() }
            boardPaddingPx = with(density) { boardPadding.toPx() }
            val stepPx = tileSizePx + spacingPx

            Box(
                modifier = Modifier
                    .shakeOffset(trigger = invalidShakeTrigger, amplitudeDp = 4.5f, durationMs = 220)
                    .onSizeChanged { size ->
                        boardWidthPx = size.width.toFloat()
                        boardHeightPx = size.height.toFloat()
                    }
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(18.dp)
                        )
                        .padding(boardPadding)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                        for (r in 0 until engine.rows) {
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                                for (c in 0 until engine.cols) {
                                    val pos = CellPos(r, c)
                                    val value = board[r, c]
                                    val mergeable = engine.groupAt(r, c).size >= 2

                                    NumberMergeTile(
                                        value = value,
                                        tileSize = tileSize,
                                        stepPx = stepPx,
                                        dropRows = dropOffsets[pos] ?: 0,
                                        isMerged = mergedCell == pos,
                                        moveNonce = version,
                                        mergeable = mergeable,
                                        isWinningTile = hasWon && value == maxTile,
                                        palette = palette,
                                        reducedMotion = reducedMotion,
                                        enabled = !isGameOver,
                                        onClick = { handleTapMerge(r, c) }
                                    )
                                }
                            }
                        }
                    }
                }

                ParticleBurstOverlay(
                    particles = particles,
                    modifier = Modifier.matchParentSize(),
                    onAllExpired = { particles = emptyList() }
                )
            }
        }
    }

    if (hasWon && !winDismissed && !isGameOver) {
        AlertDialog(
            onDismissRequest = { winDismissed = true },
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Target Reached!") },
            text = { Text("You merged up to ${engine.targetValue}! Score: ${engine.score}.") },
            confirmButton = {
                Button(onClick = { winDismissed = true }, shape = PillShape) {
                    Text("Keep Playing")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (!resultRecorded) {
                            resultRecorded = true
                            onScoreRecorded(engine.score, true)
                        }
                        onExit()
                    }
                ) {
                    Text("Done")
                }
            }
        )
    } else if (isGameOver) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(if (hasWon) "Great Run!" else "No Merges Left") },
            text = { Text("Highest Tile: ${engine.maxTile} • Score: ${engine.score}") },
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
private fun NumberMergeTile(
    value: Int,
    tileSize: Dp,
    stepPx: Float,
    dropRows: Int,
    isMerged: Boolean,
    moveNonce: Int,
    mergeable: Boolean,
    isWinningTile: Boolean,
    palette: GamePalette,
    reducedMotion: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = numberMergeColor(value, palette),
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else GameMotion.QuickMs),
        label = "numberMergeBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (mergeable) palette.neutralPieceLight.copy(alpha = 0.85f) else Color.Transparent,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else GameMotion.QuickMs),
        label = "numberMergeBorder"
    )

    val translationYAnim = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(1f) }

    LaunchedEffect(moveNonce, reducedMotion) {
        if (reducedMotion || moveNonce == 0) {
            translationYAnim.snapTo(0f)
            scaleAnim.snapTo(1f)
            return@LaunchedEffect
        }
        if (dropRows > 0 && stepPx > 0f) {
            translationYAnim.snapTo(-dropRows * stepPx)
            translationYAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = (140 + dropRows * 42).coerceIn(160, 360),
                    easing = GameMotion.DropGravityEasing
                )
            )
        } else {
            translationYAnim.snapTo(0f)
        }
    }

    LaunchedEffect(moveNonce, isMerged, reducedMotion) {
        if (reducedMotion || moveNonce == 0 || !isMerged) {
            if (!isMerged) scaleAnim.snapTo(1f)
            return@LaunchedEffect
        }
        scaleAnim.snapTo(1.24f)
        scaleAnim.animateTo(1f, animationSpec = GameMotion.PopSpring)
    }

    Box(
        modifier = Modifier
            .size(tileSize)
            .winPulse(active = isWinningTile, minScale = 0.96f, maxScale = 1.07f)
            .graphicsLayer {
                translationY = translationYAnim.value
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
            }
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(
                width = if (mergeable) 2.dp else 0.5.dp,
                color = borderColor,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = value.toString(),
            fontSize = (tileSize.value * 0.40f).sp,
            fontWeight = FontWeight.Bold,
            color = palette.neutralPieceDark
        )
    }
}

private fun numberMergeColor(value: Int, palette: GamePalette): Color = when ((value - 1).coerceAtLeast(0) % 6) {
    0 -> palette.accentBlue
    1 -> palette.accentTeal
    2 -> palette.accentSage
    3 -> palette.accentAmber
    4 -> palette.accentCoral
    else -> palette.accentPurple
}
