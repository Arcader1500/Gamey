package com.gamey.offline.games.spatial.watersort

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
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
fun WaterSortScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current

    val engine = remember(difficulty) { WaterSortEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var selectedTube by remember { mutableStateOf<Int?>(null) }
    var resultRecorded by remember { mutableStateOf(false) }

    val tubes = remember(version) { engine.getTubes() }
    val solved = remember(version) { engine.isSolved }

    LaunchedEffect(solved) {
        if (solved && !resultRecorded) {
            resultRecorded = true
            haptics.winComplete()
            onScoreRecorded(engine.calculateScore(), true)
        }
    }

    fun restart() {
        engine.reset()
        selectedTube = null
        resultRecorded = false
        version++
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = WaterSortGame.title,
            difficulty = difficulty,
            subtitle = "${engine.config.colorCount} colors",
            onExit = onExit,
            onUndo = {
                if (engine.undo()) {
                    selectedTube = null
                    haptics.moveSnap()
                    version++
                }
            },
            undoEnabled = engine.canUndo && !solved,
            rulesSummary = WaterSortGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = "Moves", value = engine.moves.toString())
            val doneCount = tubes.indices.count { engine.isTubeComplete(it) }
            HudStatPill(label = "Sorted", value = "$doneCount/${engine.config.colorCount}")
        }

        val rows = remember(tubes.size) {
            val perRow = if (tubes.size <= 6) 3 else if (tubes.size <= 8) 4 else 5
            tubes.indices.toList().chunked(perRow)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            for (rowIndices in rows) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom
                ) {
                    for (idx in rowIndices) {
                        val isSelected = selectedTube == idx
                        val isComplete = engine.isTubeComplete(idx)
                        TubeView(
                            layers = tubes[idx],
                            capacity = engine.capacity,
                            selected = isSelected,
                            complete = isComplete,
                            palette = palette,
                            onClick = {
                                if (solved) return@TubeView
                                val current = selectedTube
                                when {
                                    current == null -> {
                                        if (tubes[idx].isNotEmpty()) {
                                            selectedTube = idx
                                            haptics.moveSnap()
                                        }
                                    }
                                    current == idx -> {
                                        selectedTube = null
                                        haptics.moveSnap()
                                    }
                                    else -> {
                                        val poured = engine.pour(current, idx)
                                        if (poured > 0) {
                                            selectedTube = null
                                            haptics.moveSnap()
                                            version++
                                        } else if (tubes[idx].isNotEmpty()) {
                                            selectedTube = idx
                                            haptics.invalidAction()
                                        } else {
                                            haptics.invalidAction()
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            FilledTonalButton(
                onClick = {
                    if (engine.addExtraTube()) {
                        selectedTube = null
                        haptics.moveSnap()
                        version++
                    }
                },
                enabled = !engine.extraTubeAdded && !solved,
                shape = PillShape
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (engine.extraTubeAdded) "Extra Tube Used" else "Add Empty Tube")
            }
        }
    }

    if (solved) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("All Tubes Sorted!") },
            text = {
                Text("Solved in ${engine.moves} moves • Score: ${engine.calculateScore()}")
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
private fun TubeView(
    layers: List<Int>,
    capacity: Int,
    selected: Boolean,
    complete: Boolean,
    palette: GamePalette,
    onClick: () -> Unit
) {
    val lift = if (selected) 0.dp else 14.dp
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        complete -> palette.accentSage
        else -> MaterialTheme.colorScheme.outline
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(top = lift)
            .clickable(onClick = onClick)
    ) {
        if (complete) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Complete",
                tint = palette.accentSage,
                modifier = Modifier
                    .size(18.dp)
                    .padding(bottom = 2.dp)
            )
        } else {
            Spacer(modifier = Modifier.height(18.dp))
        }

        Column(
            modifier = Modifier
                .width(52.dp)
                .height(140.dp)
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(
                    width = if (selected || complete) 2.5.dp else 1.5.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                )
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom)
        ) {
            for (slot in (capacity - 1) downTo 0) {
                val colorId = layers.getOrNull(slot)
                if (colorId != null) {
                    val fill = waterSortColor(colorId, palette)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(fill),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (colorId + 1).toString(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.neutralPieceDark.copy(alpha = 0.8f)
                        )
                    }
                } else {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }
}

private fun waterSortColor(index: Int, palette: GamePalette): Color = when (index % 10) {
    0 -> palette.accentBlue
    1 -> palette.accentCoral
    2 -> palette.accentAmber
    3 -> palette.accentTeal
    4 -> palette.accentPurple
    5 -> palette.accentSage
    6 -> palette.accentBlue.copy(alpha = 0.62f)
    7 -> palette.accentCoral.copy(alpha = 0.62f)
    8 -> palette.accentAmber.copy(alpha = 0.62f)
    else -> palette.accentPurple.copy(alpha = 0.62f)
}
