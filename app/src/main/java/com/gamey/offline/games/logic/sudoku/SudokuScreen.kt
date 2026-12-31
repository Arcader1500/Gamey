package com.gamey.offline.games.logic.sudoku

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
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
import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun SudokuScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val palette = LocalGamePalette.current
    val haptics = LocalGameHaptics.current
    val reducedMotion = rememberReducedMotion()

    var gameNumber by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<SudokuState?>(null) }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var scoreSubmitted by remember { mutableStateOf(false) }
    var conflictCell by remember { mutableStateOf<CellPos?>(null) }
    var conflictTrigger by remember { mutableIntStateOf(0) }
    var boardSizePx by remember { mutableStateOf(IntSize.Zero) }
    var burstParticles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }

    // Generate puzzles off the main thread so Ultra Hard uniqueness checks stay silky smooth.
    LaunchedEffect(difficulty, gameNumber) {
        state = null
        elapsedSeconds = 0L
        scoreSubmitted = false
        conflictCell = null
        burstParticles = emptyList()
        val generated = withContext(Dispatchers.Default) {
            SudokuEngine.newGame(difficulty)
        }
        state = generated
    }

    // Live game timer while actively playing.
    LaunchedEffect(state?.isSolved, gameNumber, state != null) {
        val activeState = state ?: return@LaunchedEffect
        if (activeState.isSolved) return@LaunchedEffect
        while (true) {
            delay(1000L)
            elapsedSeconds += 1L
        }
    }

    // Record score and fire completion haptic exactly once when solved.
    LaunchedEffect(state?.isSolved) {
        val current = state ?: return@LaunchedEffect
        if (current.isSolved && !scoreSubmitted) {
            scoreSubmitted = true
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
                    count = 22
                )
            }
            onScoreRecorded(current.computeScore(elapsedSeconds), true)
        }
    }

    val currentState = state

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = "Sudoku",
            difficulty = difficulty,
            onExit = onExit,
            subtitle = difficulty.displayName,
            onUndo = {
                val active = state ?: return@GameHud
                if (active.undoStack.isNotEmpty() && !active.isSolved) {
                    haptics.moveSnap()
                    state = SudokuEngine.undo(active)
                }
            },
            undoEnabled = currentState != null && currentState.undoStack.isNotEmpty() && !currentState.isSolved,
            rulesSummary = SudokuGame.rulesSummary,
            onRestart = { gameNumber++ }
        )

        if (currentState == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Generating ${difficulty.displayName} puzzle…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top stat pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HudStatPill(
                    label = "Time",
                    value = formatElapsed(elapsedSeconds),
                    modifier = Modifier.weight(1f)
                )
                HudStatPill(
                    label = "Mistakes",
                    value = currentState.mistakes.toString(),
                    modifier = Modifier.weight(1f)
                )
                HudStatPill(
                    label = "Hints",
                    value = currentState.hintsUsed.toString(),
                    modifier = Modifier.weight(1f)
                )
                HudStatPill(
                    label = "Left",
                    value = currentState.remainingCells().toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            // Interactive 9x9 Sudoku board
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .onSizeChanged { boardSizePx = it },
                contentAlignment = Alignment.Center
            ) {
                SudokuBoard(
                    state = currentState,
                    palette = palette,
                    reducedMotion = reducedMotion,
                    conflictCell = conflictCell,
                    conflictTrigger = conflictTrigger,
                    onCellClick = { pos ->
                        haptics.moveSnap()
                        state = SudokuEngine.selectCell(currentState, pos)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                ParticleBurstOverlay(
                    particles = burstParticles,
                    modifier = Modifier.matchParentSize(),
                    onAllExpired = { burstParticles = emptyList() }
                )
            }

            // Action toolbar + Number pad
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SudokuToolButton(
                        icon = Icons.Rounded.Backspace,
                        label = "Erase",
                        enabled = currentState.selected != null && !currentState.isSolved,
                        active = false,
                        onClick = {
                            haptics.moveSnap()
                            state = SudokuEngine.eraseSelected(currentState)
                        }
                    )
                    SudokuToolButton(
                        icon = Icons.Rounded.Edit,
                        label = if (currentState.isNotesMode) "Notes ON" else "Notes",
                        enabled = !currentState.isSolved,
                        active = currentState.isNotesMode,
                        onClick = {
                            haptics.moveSnap()
                            state = SudokuEngine.toggleNotesMode(currentState)
                        }
                    )
                    SudokuToolButton(
                        icon = Icons.Rounded.Lightbulb,
                        label = "Hint",
                        enabled = !currentState.isSolved,
                        active = false,
                        onClick = {
                            haptics.moveSnap()
                            state = SudokuEngine.applyHint(currentState)
                        }
                    )
                }

                // Number pad 1-9
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (digit in 1..9) {
                        val remaining = (9 - currentState.digitCount(digit)).coerceAtLeast(0)
                        val isComplete = remaining == 0
                        val selectedValue = currentState.selected?.let { currentState.board[it] } ?: 0
                        val highlighted = selectedValue == digit

                        Surface(
                            onClick = {
                                val next = SudokuEngine.enterDigit(currentState, digit)
                                val selectedPos = currentState.selected
                                val hasNewConflict = next.mistakes > currentState.mistakes ||
                                    (selectedPos != null && selectedPos in next.conflicts && selectedPos !in currentState.conflicts)
                                if (hasNewConflict) {
                                    haptics.invalidAction()
                                    conflictCell = selectedPos
                                    conflictTrigger++
                                } else if (next != currentState) {
                                    haptics.moveSnap()
                                }
                                state = next
                            },
                            enabled = !isComplete && !currentState.isSolved,
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isComplete -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                highlighted -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = digit.toString(),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isComplete -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                        highlighted -> MaterialTheme.colorScheme.onPrimary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = if (isComplete) "✓" else remaining.toString(),
                                    fontSize = 10.sp,
                                    color = when {
                                        isComplete -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                        highlighted -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (currentState.isSolved) {
            val finalScore = currentState.computeScore(elapsedSeconds)
            AlertDialog(
                onDismissRequest = {},
                shape = GameDialogShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                title = { Text("Puzzle Solved") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Difficulty: ${difficulty.displayName}")
                        Text("Time: ${formatElapsed(elapsedSeconds)}")
                        Text("Mistakes: ${currentState.mistakes}")
                        Text("Hints used: ${currentState.hintsUsed}")
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Score: $finalScore",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentSage
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { gameNumber++ },
                        shape = PillShape
                    ) {
                        Text("Play Again")
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = onExit,
                        shape = PillShape
                    ) {
                        Text("Done")
                    }
                }
            )
        }
    }
}

@Composable
private fun SudokuBoard(
    state: SudokuState,
    palette: GamePalette,
    reducedMotion: Boolean,
    conflictCell: CellPos?,
    conflictTrigger: Int,
    onCellClick: (CellPos) -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = state.selected
    val selectedValue = selected?.let { state.board[it] } ?: 0
    val borderColor = MaterialTheme.colorScheme.outline
    val thickLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
    val thinLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)

    val selectedBg = MaterialTheme.colorScheme.primaryContainer
    val peerBg = palette.accentBlue.copy(alpha = 0.08f)
    val sameDigitBg = palette.accentBlue.copy(alpha = 0.18f)
    val conflictBg = palette.accentCoral.copy(alpha = 0.18f)
    val cellBg = MaterialTheme.colorScheme.surface

    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(2.dp, borderColor),
        color = cellBg,
        tonalElevation = 1.dp,
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            for (r in 0 until SudokuEngine.SIZE) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    for (c in 0 until SudokuEngine.SIZE) {
                        val pos = CellPos(r, c)
                        val value = state.board[pos]
                        val isGiven = state.isGiven(pos)
                        val isSelected = selected == pos
                        val isConflict = pos in state.conflicts
                        val isPeer = selected != null && !isSelected && (
                            selected.row == r ||
                                selected.col == c ||
                                SudokuEngine.sameBox(selected, pos)
                            )
                        val isSameDigit = selectedValue != 0 && value == selectedValue && !isSelected
                        val cellNotes = state.notes[pos] ?: emptySet()

                        val targetBackground = when {
                            isSelected -> selectedBg
                            isConflict -> conflictBg
                            isSameDigit -> sameDigitBg
                            isPeer -> peerBg
                            else -> cellBg
                        }

                        val background by animateColorAsState(
                            targetValue = targetBackground,
                            animationSpec = if (reducedMotion) snap() else tween(durationMillis = GameMotion.QuickMs),
                            label = "sudokuCellBg"
                        )

                        val textColor = when {
                            isConflict -> palette.accentCoral
                            isGiven -> MaterialTheme.colorScheme.onSurface
                            else -> palette.accentSage
                        }

                        val digitScale = remember { Animatable(1f) }
                        LaunchedEffect(value, reducedMotion) {
                            if (value != SudokuEngine.EMPTY && !isGiven && !reducedMotion) {
                                digitScale.snapTo(0.76f)
                                digitScale.animateTo(1f, animationSpec = GameMotion.PopSpring)
                            } else {
                                digitScale.snapTo(1f)
                            }
                        }

                        val topThick = r == 3 || r == 6
                        val leftThick = c == 3 || c == 6

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .shakeOffset(
                                    trigger = if (pos == conflictCell) conflictTrigger else 0,
                                    amplitudeDp = 5f,
                                    durationMs = 240
                                )
                                .background(background)
                                .clickable { onCellClick(pos) }
                                .drawBehind {
                                    val w = size.width
                                    val h = size.height
                                    if (r > 0) {
                                        drawLine(
                                            color = if (topThick) thickLineColor else thinLineColor,
                                            start = Offset(0f, 0f),
                                            end = Offset(w, 0f),
                                            strokeWidth = if (topThick) 4f else 1.5f
                                        )
                                    }
                                    if (c > 0) {
                                        drawLine(
                                            color = if (leftThick) thickLineColor else thinLineColor,
                                            start = Offset(0f, 0f),
                                            end = Offset(0f, h),
                                            strokeWidth = if (leftThick) 4f else 1.5f
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (value != SudokuEngine.EMPTY) {
                                Text(
                                    text = value.toString(),
                                    fontSize = 20.sp,
                                    fontWeight = if (isGiven) FontWeight.Bold else FontWeight.SemiBold,
                                    color = textColor,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = digitScale.value
                                        scaleY = digitScale.value
                                    }
                                )
                            } else if (cellNotes.isNotEmpty()) {
                                CellNotesGrid(notes = cellNotes)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CellNotesGrid(notes: Set<Int>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(2.dp),
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        for (nr in 0 until 3) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (nc in 0 until 3) {
                    val d = nr * 3 + nc + 1
                    Text(
                        text = if (d in notes) d.toString() else " ",
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SudokuToolButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    active: Boolean,
    onClick: () -> Unit
) {
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (active) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .border(
                width = if (active) 1.dp else 0.dp,
                color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .width(62.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1
        )
    }
}

private fun formatElapsed(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return "%02d:%02d".format(mins, secs)
}
