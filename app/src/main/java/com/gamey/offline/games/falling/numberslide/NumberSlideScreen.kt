package com.gamey.offline.games.falling.numberslide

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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.core.ui.GameDialogShape
import com.gamey.offline.core.ui.GameHud
import com.gamey.offline.core.ui.GamePalette
import com.gamey.offline.core.ui.HudStatPill
import com.gamey.offline.core.ui.LocalGameHaptics
import com.gamey.offline.core.ui.LocalGamePalette
import com.gamey.offline.core.ui.PillShape
import com.gamey.offline.registry.DifficultyTier
import kotlin.math.abs

@Composable
fun NumberSlideScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current

    val engine = remember(difficulty) { NumberSlideEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var winDismissed by remember { mutableStateOf(false) }
    var resultRecorded by remember { mutableStateOf(false) }

    val board = remember(version) { engine.board() }
    val isGameOver = remember(version) { engine.isGameOver }
    val hasWon = remember(version) { engine.hasWon }

    LaunchedEffect(hasWon, isGameOver) {
        if (!resultRecorded && (hasWon || isGameOver)) {
            if (isGameOver) {
                resultRecorded = true
                if (hasWon) haptics.winComplete() else haptics.invalidAction()
                onScoreRecorded(engine.score, hasWon)
            } else if (hasWon) {
                haptics.winComplete()
            }
        }
    }

    fun slide(dir: GridDirection) {
        if (engine.slide(dir)) {
            haptics.moveSnap()
            version++
        } else {
            haptics.invalidAction()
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
            title = NumberSlideGame.title,
            difficulty = difficulty,
            subtitle = "${engine.size}×${engine.size} • Target ${engine.targetTile}",
            onExit = onExit,
            onUndo = {
                if (engine.undo()) {
                    haptics.moveSnap()
                    version++
                }
            },
            undoEnabled = engine.canUndo && !isGameOver,
            rulesSummary = NumberSlideGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = "Score", value = engine.score.toString())
            HudStatPill(label = "Best Tile", value = engine.maxTile.toString())
            HudStatPill(label = "Moves", value = engine.moves.toString())
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(18.dp)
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
            val spacing = 8.dp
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
                                val bg = numberSlideTileColor(value, palette, MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f))
                                Box(
                                    modifier = Modifier
                                        .size(tileSize)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(bg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (value > 0) {
                                        val digits = value.toString().length
                                        val scale = when (digits) {
                                            1, 2 -> 0.40f
                                            3 -> 0.32f
                                            else -> 0.25f
                                        }
                                        Text(
                                            text = value.toString(),
                                            fontSize = (tileSize.value * scale).sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (value <= 4) MaterialTheme.colorScheme.onSurface else palette.neutralPieceDark
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilledTonalIconButton(onClick = { slide(GridDirection.UP) }, enabled = !isGameOver) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Slide up")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FilledTonalIconButton(onClick = { slide(GridDirection.LEFT) }, enabled = !isGameOver) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Slide left")
                }
                Spacer(modifier = Modifier.size(48.dp))
                FilledTonalIconButton(onClick = { slide(GridDirection.RIGHT) }, enabled = !isGameOver) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Slide right")
                }
            }
            FilledTonalIconButton(onClick = { slide(GridDirection.DOWN) }, enabled = !isGameOver) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Slide down")
            }
        }
    }

    if (hasWon && !winDismissed && !isGameOver) {
        AlertDialog(
            onDismissRequest = { winDismissed = true },
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Target Reached!") },
            text = { Text("You reached ${engine.targetTile}! Score: ${engine.score}. Keep playing or finish now.") },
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
            title = { Text(if (hasWon) "Great Run!" else "No Moves Left") },
            text = { Text("Best Tile: ${engine.maxTile} • Score: ${engine.score}") },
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

private fun numberSlideTileColor(value: Int, palette: GamePalette, emptyColor: Color): Color = when (value) {
    0 -> emptyColor
    2 -> palette.neutralPieceLight.copy(alpha = 0.85f)
    4 -> palette.accentAmber.copy(alpha = 0.35f)
    8 -> palette.accentAmber.copy(alpha = 0.72f)
    16 -> palette.accentCoral.copy(alpha = 0.65f)
    32 -> palette.accentCoral.copy(alpha = 0.88f)
    64 -> palette.accentCoral
    128 -> palette.accentBlue.copy(alpha = 0.68f)
    256 -> palette.accentBlue.copy(alpha = 0.85f)
    512 -> palette.accentTeal.copy(alpha = 0.85f)
    1024 -> palette.accentPurple.copy(alpha = 0.85f)
    else -> palette.accentSage
}
