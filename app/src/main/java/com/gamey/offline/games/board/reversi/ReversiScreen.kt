package com.gamey.offline.games.board.reversi

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.core.ui.GameDialogShape
import com.gamey.offline.core.ui.GameHud
import com.gamey.offline.core.ui.HudStatPill
import com.gamey.offline.core.ui.LocalGameHaptics
import com.gamey.offline.core.ui.LocalGamePalette
import com.gamey.offline.core.ui.PillShape
import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun ReversiScreen(
    difficulty: DifficultyTier,
    vsBot: Boolean,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current

    var state by remember(difficulty, vsBot) { mutableStateOf(ReversiState()) }
    var resultRecorded by remember { mutableStateOf(false) }

    val isBotTurn = vsBot && !state.isTerminal && state.currentPlayer == ReversiState.WHITE
    val validMoves = remember(state) { state.validMovesSet() }

    LaunchedEffect(state, isBotTurn) {
        if (isBotTurn) {
            delay(260L)
            val botMove = withContext(Dispatchers.Default) {
                ReversiBot.chooseMove(state, difficulty)
            }
            if (botMove != null) {
                state = state.applyMove(botMove)
                haptics.moveSnap()
            }
        }
    }

    LaunchedEffect(state.isTerminal) {
        if (state.isTerminal && !resultRecorded) {
            resultRecorded = true
            when (state.winner) {
                ReversiState.BLACK -> haptics.winComplete()
                ReversiState.WHITE -> if (vsBot) haptics.invalidAction() else haptics.winComplete()
                else -> {}
            }
            onScoreRecorded(
                ReversiBot.matchScore(state, difficulty, vsBot),
                state.winner == ReversiState.BLACK
            )
        }
    }

    fun restart() {
        state = ReversiState()
        resultRecorded = false
    }

    val statusText = when {
        state.isTerminal -> when (state.winner) {
            ReversiState.BLACK -> if (vsBot) "You Win!" else "Dark Wins!"
            ReversiState.WHITE -> if (vsBot) "Bot Wins" else "Light Wins!"
            else -> "Draw"
        }
        isBotTurn -> "Bot thinking…"
        state.lastMovePassed -> if (state.currentPlayer == ReversiState.BLACK) "Light passed • Dark's turn" else "Dark passed • Light's turn"
        state.currentPlayer == ReversiState.BLACK -> if (vsBot) "Your Turn (Dark)" else "Dark's Turn"
        else -> "Light's Turn"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = ReversiGame.title,
            difficulty = difficulty,
            subtitle = if (vsBot) "Vs. Bot • ${difficulty.displayName}" else "Pass & Play",
            onExit = onExit,
            rulesSummary = ReversiGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = if (vsBot) "You (Dark)" else "Dark", value = state.blackCount.toString())
            HudStatPill(label = if (vsBot) "Bot (Light)" else "Light", value = state.whiteCount.toString())
        }

        Text(
            text = statusText,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 4.dp)
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            val spacing = 2.dp
            val boardPx = minOf(maxWidth, maxHeight)
            val cellSize = (boardPx - spacing * (ReversiState.SIZE - 1) - 12.dp) / ReversiState.SIZE

            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.accentSage.copy(alpha = 0.25f))
                    .border(1.5.dp, palette.accentSage.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                for (r in 0 until ReversiState.SIZE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        for (c in 0 until ReversiState.SIZE) {
                            val pos = CellPos(r, c)
                            val cell = state.cellAt(r, c)
                            val isValid = !isBotTurn && pos in validMoves

                            Box(
                                modifier = Modifier
                                    .size(cellSize)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.accentSage.copy(alpha = 0.42f))
                                    .border(0.5.dp, palette.neutralPieceDark.copy(alpha = 0.22f), RoundedCornerShape(4.dp))
                                    .clickable(enabled = isValid && !state.isTerminal) {
                                        state = state.applyMove(pos)
                                        haptics.moveSnap()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    cell == ReversiState.BLACK -> {
                                        Box(
                                            modifier = Modifier
                                                .size(cellSize * 0.78f)
                                                .clip(CircleShape)
                                                .background(palette.neutralPieceDark)
                                                .border(1.dp, palette.neutralPieceLight.copy(alpha = 0.3f), CircleShape)
                                        )
                                    }
                                    cell == ReversiState.WHITE -> {
                                        Box(
                                            modifier = Modifier
                                                .size(cellSize * 0.78f)
                                                .clip(CircleShape)
                                                .background(palette.neutralPieceLight)
                                                .border(1.dp, palette.neutralPieceDark.copy(alpha = 0.4f), CircleShape)
                                        )
                                    }
                                    isValid -> {
                                        Box(
                                            modifier = Modifier
                                                .size(cellSize * 0.24f)
                                                .clip(CircleShape)
                                                .background(palette.accentAmber.copy(alpha = 0.85f))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (state.isTerminal) {
        val title = when (state.winner) {
            ReversiState.BLACK -> if (vsBot) "Victory!" else "Dark Wins!"
            ReversiState.WHITE -> if (vsBot) "Bot Wins" else "Light Wins!"
            else -> "It's a Draw!"
        }
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(title) },
            text = {
                Text("Dark ${state.blackCount} – ${state.whiteCount} Light • Score: ${ReversiBot.matchScore(state, difficulty, vsBot)}")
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
