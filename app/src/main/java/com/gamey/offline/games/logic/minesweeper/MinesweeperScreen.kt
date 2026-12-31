package com.gamey.offline.games.logic.minesweeper

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamey.offline.core.engine.grid.CellPos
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
import kotlin.math.abs
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MinesweeperScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()

    val engine = remember(difficulty) { MinesweeperEngine(difficulty) }
    var boardVersion by remember { mutableIntStateOf(0) }
    var flagMode by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var hintCell by remember { mutableStateOf<CellPos?>(null) }
    var resultRecorded by remember { mutableStateOf(false) }
    var lastTapPos by remember { mutableStateOf<CellPos?>(null) }
    var mineShakeTrigger by remember { mutableIntStateOf(0) }
    var boardSizePx by remember { mutableStateOf(IntSize.Zero) }
    var burstParticles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }
    val mineFlashAlpha = remember { Animatable(0f) }

    val status = remember(boardVersion) { engine.status }
    val board = remember(boardVersion) { engine.board() }

    LaunchedEffect(status, boardVersion) {
        if (status == MinesweeperStatus.PLAYING) {
            while (engine.status == MinesweeperStatus.PLAYING) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    LaunchedEffect(status) {
        if (!resultRecorded && (status == MinesweeperStatus.WON || status == MinesweeperStatus.LOST)) {
            resultRecorded = true
            val score = engine.calculateScore(elapsedSeconds)
            if (status == MinesweeperStatus.WON) {
                haptics.winComplete()
                if (!reducedMotion && boardSizePx.width > 0 && boardSizePx.height > 0) {
                    burstParticles = createParticleBurst(
                        originX = boardSizePx.width / 2f,
                        originY = boardSizePx.height / 2f,
                        colors = listOf(
                            palette.accentSage,
                            palette.accentBlue,
                            palette.accentAmber,
                            palette.accentTeal
                        ),
                        count = 20
                    )
                }
            } else {
                haptics.invalidAction()
                mineShakeTrigger++
                if (!reducedMotion) {
                    mineFlashAlpha.snapTo(0.32f)
                    mineFlashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 360))
                }
            }
            onScoreRecorded(score, status == MinesweeperStatus.WON)
        }
    }

    fun restart() {
        engine.reset()
        flagMode = false
        elapsedSeconds = 0
        hintCell = null
        resultRecorded = false
        lastTapPos = null
        burstParticles = emptyList()
        boardVersion++
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = MinesweeperGame.title,
            difficulty = difficulty,
            subtitle = "${engine.rows}×${engine.cols} • ${engine.mineCount} mines",
            onExit = onExit,
            rulesSummary = MinesweeperGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = "Mines", value = engine.minesRemaining.toString())
            HudStatPill(label = "Time", value = formatClock(elapsedSeconds))
            HudStatPill(label = "Cleared", value = "${engine.revealedSafeCount}/${engine.safeCellCount}")
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .onSizeChanged { boardSizePx = it },
            contentAlignment = Alignment.Center
        ) {
            val spacing = 2.dp
            val maxW = (maxWidth - spacing * (engine.cols - 1)) / engine.cols
            val maxH = (maxHeight - spacing * (engine.rows - 1)) / engine.rows
            val cellSize = minOf(maxW, maxH).coerceAtLeast(18.dp)

            Column(
                verticalArrangement = Arrangement.spacedBy(spacing),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.shakeOffset(trigger = mineShakeTrigger, amplitudeDp = 8f, durationMs = 300)
            ) {
                for (r in 0 until engine.rows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        for (c in 0 until engine.cols) {
                            val cell = board[r, c]
                            val isHint = hintCell == CellPos(r, c)
                            val numberColor = minesweeperNumberColor(cell.adjacentMines, palette)
                            val distance = lastTapPos?.let { abs(it.row - r) + abs(it.col - c) } ?: 0
                            val revealDelayMs = if (reducedMotion) 0 else (distance.coerceAtMost(8)) * 20

                            val targetBgColor = when {
                                cell.isExploded -> palette.accentCoral
                                cell.isRevealed && cell.isMine -> palette.accentCoral.copy(alpha = 0.28f)
                                cell.isRevealed -> MaterialTheme.colorScheme.surfaceContainerLowest
                                isHint -> palette.accentAmber.copy(alpha = 0.32f)
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            }

                            val bgColor by animateColorAsState(
                                targetValue = targetBgColor,
                                animationSpec = if (reducedMotion) {
                                    snap()
                                } else {
                                    tween(durationMillis = GameMotion.QuickMs, delayMillis = if (cell.isRevealed) revealDelayMs else 0)
                                },
                                label = "mineCellBg"
                            )

                            val targetBorderColor = when {
                                isHint -> palette.accentAmber
                                cell.isRevealed -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }

                            val borderColor by animateColorAsState(
                                targetValue = targetBorderColor,
                                animationSpec = if (reducedMotion) snap() else tween(durationMillis = GameMotion.QuickMs),
                                label = "mineCellBorder"
                            )

                            val revealProgress by animateFloatAsState(
                                targetValue = if (cell.isRevealed) 1f else 0f,
                                animationSpec = if (reducedMotion) {
                                    snap()
                                } else {
                                    tween(
                                        durationMillis = GameMotion.QuickMs,
                                        delayMillis = if (cell.isRevealed) revealDelayMs else 0,
                                        easing = GameMotion.SettleEasing
                                    )
                                },
                                label = "mineReveal"
                            )

                            val flagScale by animateFloatAsState(
                                targetValue = if (!cell.isRevealed && cell.isFlagged) 1f else 0f,
                                animationSpec = if (reducedMotion) snap() else GameMotion.PopSpring,
                                label = "mineFlagScale"
                            )

                            Box(
                                modifier = Modifier
                                    .size(cellSize)
                                    .graphicsLayer {
                                        val s = if (cell.isRevealed && !reducedMotion) {
                                            0.88f + 0.12f * revealProgress
                                        } else {
                                            1f
                                        }
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(bgColor)
                                    .border(1.dp, borderColor, RoundedCornerShape(4.dp))
                                    .combinedClickable(
                                        enabled = status == MinesweeperStatus.READY || status == MinesweeperStatus.PLAYING,
                                        onClick = {
                                            hintCell = null
                                            lastTapPos = CellPos(r, c)
                                            val changed = if (cell.isRevealed) {
                                                engine.chordReveal(r, c)
                                            } else if (flagMode) {
                                                engine.toggleFlag(r, c)
                                            } else {
                                                engine.reveal(r, c)
                                            }
                                            if (changed) {
                                                haptics.moveSnap()
                                                boardVersion++
                                            } else {
                                                haptics.invalidAction()
                                            }
                                        },
                                        onLongClick = {
                                            hintCell = null
                                            lastTapPos = CellPos(r, c)
                                            if (engine.toggleFlag(r, c)) {
                                                haptics.moveSnap()
                                                boardVersion++
                                            }
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    cell.isRevealed && cell.isMine -> {
                                        Text(
                                            text = "●",
                                            color = if (cell.isExploded) palette.neutralPieceLight else palette.accentCoral,
                                            fontSize = (cellSize.value * 0.5f).sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.graphicsLayer { alpha = revealProgress }
                                        )
                                    }
                                    cell.isRevealed && cell.adjacentMines > 0 -> {
                                        Text(
                                            text = cell.adjacentMines.toString(),
                                            color = numberColor,
                                            fontSize = (cellSize.value * 0.52f).sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.graphicsLayer { alpha = revealProgress }
                                        )
                                    }
                                    !cell.isRevealed && (cell.isFlagged || flagScale > 0.01f) -> {
                                        Icon(
                                            imageVector = Icons.Rounded.Flag,
                                            contentDescription = "Flagged",
                                            tint = palette.accentCoral,
                                            modifier = Modifier
                                                .size(cellSize * 0.62f)
                                                .graphicsLayer {
                                                    scaleX = flagScale
                                                    scaleY = flagScale
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (mineFlashAlpha.value > 0.005f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(palette.accentCoral.copy(alpha = mineFlashAlpha.value))
                )
            }

            ParticleBurstOverlay(
                particles = burstParticles,
                modifier = Modifier.matchParentSize(),
                onAllExpired = { burstParticles = emptyList() }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            FilledTonalButton(
                onClick = {
                    haptics.moveSnap()
                    flagMode = !flagMode
                },
                shape = PillShape
            ) {
                Icon(
                    imageVector = if (flagMode) Icons.Rounded.Flag else Icons.Rounded.TouchApp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (flagMode) palette.accentCoral else MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = if (flagMode) "Flag Mode" else "Reveal Mode")
            }

            FilledTonalButton(
                onClick = {
                    val hint = engine.findHint()
                    if (hint != null) {
                        hintCell = hint
                        haptics.moveSnap()
                    } else {
                        haptics.invalidAction()
                    }
                },
                shape = PillShape,
                enabled = status == MinesweeperStatus.READY || status == MinesweeperStatus.PLAYING
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Hint")
            }
        }
    }

    if (status == MinesweeperStatus.WON || status == MinesweeperStatus.LOST) {
        val won = status == MinesweeperStatus.WON
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(text = if (won) "Field Cleared!" else "Mine Detonated") },
            text = {
                Text(
                    text = if (won) {
                        "Cleared in ${formatClock(elapsedSeconds)} • Score: ${engine.calculateScore(elapsedSeconds)}"
                    } else {
                        "Cleared ${engine.revealedSafeCount} of ${engine.safeCellCount} safe tiles."
                    }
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

private fun minesweeperNumberColor(count: Int, palette: com.gamey.offline.core.ui.GamePalette): Color = when (count) {
    1 -> palette.accentBlue
    2 -> palette.accentSage
    3 -> palette.accentCoral
    4 -> palette.accentPurple
    5 -> palette.accentAmber
    6 -> palette.accentTeal
    7 -> palette.neutralPieceDark
    else -> palette.accentCoral
}

private fun formatClock(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
