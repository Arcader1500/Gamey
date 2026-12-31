package com.gamey.offline.games.logic.slidingpuzzle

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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamey.offline.core.ui.GameDialogShape
import com.gamey.offline.core.ui.GameHud
import com.gamey.offline.core.ui.HudStatPill
import com.gamey.offline.core.ui.LocalGameHaptics
import com.gamey.offline.core.ui.LocalGamePalette
import com.gamey.offline.core.ui.PillShape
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

    val engine = remember(difficulty) { SlidingPuzzleEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var resultRecorded by remember { mutableStateOf(false) }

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
            onScoreRecorded(engine.calculateScore(elapsedSeconds), true)
        }
    }

    fun restart() {
        engine.reset()
        elapsedSeconds = 0
        resultRecorded = false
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
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            val spacing = 6.dp
            val boardPx = minOf(maxWidth, maxHeight)
            val tileSize = (boardPx - spacing * (engine.size - 1) - 16.dp) / engine.size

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
                Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                    for (r in 0 until engine.size) {
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                            for (c in 0 until engine.size) {
                                val value = board[r, c]
                                val expected = if (r == engine.size - 1 && c == engine.size - 1) 0 else r * engine.size + c + 1
                                val inPlace = value != 0 && value == expected

                                if (value == 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(tileSize)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(tileSize)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (inPlace) palette.accentSage.copy(alpha = 0.22f)
                                                else MaterialTheme.colorScheme.surfaceContainerHigh
                                            )
                                            .border(
                                                width = if (inPlace) 1.5.dp else 1.dp,
                                                color = if (inPlace) palette.accentSage else palette.accentBlue.copy(alpha = 0.5f),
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
                }
            }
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
