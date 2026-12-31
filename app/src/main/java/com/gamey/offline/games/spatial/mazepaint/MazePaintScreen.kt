package com.gamey.offline.games.spatial.mazepaint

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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.core.ui.GameDialogShape
import com.gamey.offline.core.ui.GameHud
import com.gamey.offline.core.ui.HudStatPill
import com.gamey.offline.core.ui.LocalGameHaptics
import com.gamey.offline.core.ui.LocalGamePalette
import com.gamey.offline.core.ui.PillShape
import com.gamey.offline.registry.DifficultyTier
import kotlin.math.abs

@Composable
fun MazePaintScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current

    val engine = remember(difficulty) { MazePaintEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var resultRecorded by remember { mutableStateOf(false) }

    val board = remember(version) { engine.board() }
    val playerPos = remember(version) { engine.playerPos }
    val solved = remember(version) { engine.isSolved }

    LaunchedEffect(solved) {
        if (solved && !resultRecorded) {
            resultRecorded = true
            haptics.winComplete()
            onScoreRecorded(engine.calculateScore(), true)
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
        resultRecorded = false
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

            Column(
                verticalArrangement = Arrangement.spacedBy(spacing),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                for (r in 0 until engine.rows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        for (c in 0 until engine.cols) {
                            val tile = board[r, c]
                            val isPlayer = playerPos == CellPos(r, c)
                            val bg = when (tile) {
                                MazeTile.WALL -> MaterialTheme.colorScheme.surfaceContainerHighest
                                MazeTile.UNPAINTED -> MaterialTheme.colorScheme.surfaceContainerLowest
                                MazeTile.PAINTED -> palette.accentTeal
                            }
                            Box(
                                modifier = Modifier
                                    .size(cellSize)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(bg)
                                    .border(
                                        0.5.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                        RoundedCornerShape(4.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isPlayer) {
                                    Box(
                                        modifier = Modifier
                                            .size(cellSize * 0.68f)
                                            .clip(CircleShape)
                                            .background(palette.accentAmber)
                                            .border(2.dp, palette.neutralPieceLight, CircleShape)
                                    )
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
