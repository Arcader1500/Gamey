package com.gamey.offline.games.falling.numbermerge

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamey.offline.core.ui.GameDialogShape
import com.gamey.offline.core.ui.GameHud
import com.gamey.offline.core.ui.GamePalette
import com.gamey.offline.core.ui.HudStatPill
import com.gamey.offline.core.ui.LocalGameHaptics
import com.gamey.offline.core.ui.LocalGamePalette
import com.gamey.offline.core.ui.PillShape
import com.gamey.offline.registry.DifficultyTier

@Composable
fun NumberMergeScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current

    val engine = remember(difficulty) { NumberMergeEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var winDismissed by remember { mutableStateOf(false) }
    var resultRecorded by remember { mutableStateOf(false) }

    val board = remember(version) { engine.board() }
    val isGameOver = remember(version) { engine.isGameOver }
    val hasWon = remember(version) { engine.hasWon }

    LaunchedEffect(hasWon, isGameOver) {
        if (!resultRecorded && isGameOver) {
            resultRecorded = true
            if (hasWon) haptics.winComplete() else haptics.invalidAction()
            onScoreRecorded(engine.score, hasWon)
        } else if (hasWon && !winDismissed) {
            haptics.winComplete()
        }
    }

    fun restart() {
        engine.reset()
        winDismissed = false
        resultRecorded = false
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
            HudStatPill(label = "Highest", value = engine.maxTile.toString())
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
            val boardPx = minOf(maxWidth, maxHeight)
            val tileSize = (boardPx - spacing * (engine.cols - 1) - 16.dp) / engine.cols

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
                    for (r in 0 until engine.rows) {
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                            for (c in 0 until engine.cols) {
                                val value = board[r, c]
                                val mergeable = engine.groupAt(r, c).size >= 2
                                val bg = numberMergeColor(value, palette)

                                Box(
                                    modifier = Modifier
                                        .size(tileSize)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(bg)
                                        .border(
                                            width = if (mergeable) 2.dp else 0.5.dp,
                                            color = if (mergeable) palette.neutralPieceLight.copy(alpha = 0.85f)
                                            else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable(enabled = !isGameOver) {
                                            if (engine.tapMerge(r, c)) {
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
                                        fontSize = (tileSize.value * 0.40f).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.neutralPieceDark
                                    )
                                }
                            }
                        }
                    }
                }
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

private fun numberMergeColor(value: Int, palette: GamePalette): Color = when ((value - 1).coerceAtLeast(0) % 6) {
    0 -> palette.accentBlue
    1 -> palette.accentTeal
    2 -> palette.accentSage
    3 -> palette.accentAmber
    4 -> palette.accentCoral
    else -> palette.accentPurple
}
