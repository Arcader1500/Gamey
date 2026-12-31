package com.gamey.offline.games.logic.slidingpuzzle

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.gamey.offline.core.ui.winPulse
import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.delay

@Composable
fun SlidingPuzzleScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()

    val engine = remember(difficulty) { SlidingPuzzleEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var resultRecorded by remember { mutableStateOf(false) }
    var boardSizePx by remember { mutableStateOf(IntSize.Zero) }
    var burstParticles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }

    val board = remember(version) { engine.board() }
    val solved = remember(version) { engine.isSolved }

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
            onScoreRecorded(engine.calculateScore(elapsedSeconds), true)
        }
    }

    fun restart() {
        engine.reset()
        elapsedSeconds = 0
        resultRecorded = false
        burstParticles = emptyList()
        version++
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = SlidingPuzzleGame.title,
            difficulty = difficulty,
            subtitle = "${engine.size}×${engine.size} grid",
            onExit = onExit,
            rulesSummary = SlidingPuzzleGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = "Moves", value = engine.moves.toString())
            HudStatPill(label = "Time", value = "%d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60))
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(20.dp)
                .onSizeChanged { boardSizePx = it },
            contentAlignment = Alignment.Center
        ) {
            val spacing = 6.dp
            val boardDp = minOf(maxWidth, maxHeight)
            val innerDp = boardDp - 16.dp
            val tileSize = (innerDp - spacing * (engine.size - 1)) / engine.size
            val stepPx = with(LocalDensity.current) { (tileSize + spacing).toPx() }

            val tilePositions = remember(board) {
                val map = mutableMapOf<Int, Pair<Int, Int>>()
                for (r in 0 until engine.size) {
                    for (c in 0 until engine.size) {
                        val v = board[r, c]
                        if (v != 0) map[v] = r to c
                    }
                }
                map
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(18.dp)
                    )
                    .padding(8.dp)
            ) {
                Box(modifier = Modifier.size(innerDp)) {
                    // Subtle empty slot wells beneath sliding tiles
                    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                        for (r in 0 until engine.size) {
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                                for (c in 0 until engine.size) {
                                    Box(
                                        modifier = Modifier
                                            .size(tileSize)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f))
                                    )
                                }
                            }
                        }
                    }

                    // Smoothly sliding numbered tiles
                    for (value in 1 until engine.size * engine.size) {
                        val pos = tilePositions[value] ?: continue
                        val r = pos.first
                        val c = pos.second
                        val expectedRow = (value - 1) / engine.size
                        val expectedCol = (value - 1) % engine.size
                        val inPlace = r == expectedRow && c == expectedCol

                        key(value) {
                            val targetX = c * stepPx
                            val targetY = r * stepPx
                            val animX by animateFloatAsState(
                                targetValue = targetX,
                                animationSpec = if (reducedMotion) snap() else GameMotion.SlideSpring,
                                label = "tileX"
                            )
                            val animY by animateFloatAsState(
                                targetValue = targetY,
                                animationSpec = if (reducedMotion) snap() else GameMotion.SlideSpring,
                                label = "tileY"
                            )
                            val bgColor by animateColorAsState(
                                targetValue = if (inPlace) {
                                    palette.accentSage.copy(alpha = 0.22f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                animationSpec = if (reducedMotion) snap() else tween(durationMillis = GameMotion.QuickMs),
                                label = "tileBg"
                            )
                            val borderColor by animateColorAsState(
                                targetValue = if (inPlace) {
                                    palette.accentSage
                                } else {
                                    palette.accentBlue.copy(alpha = 0.5f)
                                },
                                animationSpec = if (reducedMotion) snap() else tween(durationMillis = GameMotion.QuickMs),
                                label = "tileBorder"
                            )

                            Box(
                                modifier = Modifier
                                    .size(tileSize)
                                    .graphicsLayer {
                                        translationX = animX
                                        translationY = animY
                                    }
                                    .winPulse(active = solved, minScale = 0.96f, maxScale = 1.04f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bgColor)
                                    .border(
                                        width = if (inPlace) 1.5.dp else 1.dp,
                                        color = borderColor,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable(enabled = !solved) {
                                        if (engine.moveTile(r, c)) {
                                            haptics.moveSnap()
                                            version++
                                        } else {
                                            haptics.invalidAction()
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = value.toString(),
                                    fontSize = (tileSize.value * 0.36f).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (inPlace) palette.accentSage else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            ParticleBurstOverlay(
                particles = burstParticles,
                modifier = Modifier.matchParentSize(),
                onAllExpired = { burstParticles = emptyList() }
            )
        }
    }

    if (solved) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Puzzle Solved!") },
            text = {
                Text("Solved in ${engine.moves} moves • Time %d:%02d • Score: ${engine.calculateScore(elapsedSeconds)}".format(elapsedSeconds / 60, elapsedSeconds % 60))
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
