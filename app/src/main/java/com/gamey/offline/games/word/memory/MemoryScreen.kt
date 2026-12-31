package com.gamey.offline.games.word.memory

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Anchor
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamey.offline.core.ui.GameDialogShape
import com.gamey.offline.core.ui.GameHud
import com.gamey.offline.core.ui.GamePalette
import com.gamey.offline.core.ui.HudStatPill
import com.gamey.offline.core.ui.LocalGameHaptics
import com.gamey.offline.core.ui.LocalGamePalette
import com.gamey.offline.core.ui.PillShape
import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.delay

@Composable
fun MemoryScreen(
    difficulty: DifficultyTier,
    vsBot: Boolean,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current

    val engine = remember(difficulty, vsBot) { MemoryEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var resultRecorded by remember { mutableStateOf(false) }

    val cards = remember(version) { engine.getCards() }
    val awaitingHide = remember(version) { engine.isAwaitingHide }
    val complete = remember(version) { engine.isComplete }
    val currentPlayer = remember(version) { engine.currentPlayer }
    val isBotTurn = vsBot && !complete && currentPlayer == MemoryEngine.PLAYER_2

    LaunchedEffect(awaitingHide, version) {
        if (awaitingHide) {
            delay(750L)
            engine.hideMismatchedPair()
            version++
        }
    }

    LaunchedEffect(isBotTurn, awaitingHide, complete, version) {
        if (isBotTurn && !awaitingHide && !complete) {
            delay(480L)
            val pick = engine.chooseBotMove()
            if (pick != null) {
                val outcome = engine.flipCard(pick)
                if (outcome == FlipOutcome.MATCH) haptics.winComplete() else haptics.moveSnap()
                version++
            }
        }
    }

    LaunchedEffect(complete) {
        if (complete && !resultRecorded) {
            resultRecorded = true
            if (engine.winner == MemoryEngine.PLAYER_1) haptics.winComplete()
            onScoreRecorded(
                engine.calculateScore(vsBot),
                engine.winner == MemoryEngine.PLAYER_1
            )
        }
    }

    fun restart() {
        engine.reset()
        resultRecorded = false
        version++
    }

    val statusText = when {
        complete -> when (engine.winner) {
            MemoryEngine.PLAYER_1 -> if (vsBot) "You Win!" else "Player 1 Wins!"
            MemoryEngine.PLAYER_2 -> if (vsBot) "Bot Wins" else "Player 2 Wins!"
            else -> "It's a Draw!"
        }
        isBotTurn -> "Bot's turn…"
        currentPlayer == MemoryEngine.PLAYER_1 -> if (vsBot) "Your Turn" else "Player 1's Turn"
        else -> "Player 2's Turn"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = MemoryGame.title,
            difficulty = difficulty,
            subtitle = "${engine.rows}×${engine.cols} • ${if (vsBot) "Vs. Bot" else "Pass & Play"}",
            onExit = onExit,
            rulesSummary = MemoryGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = if (vsBot) "You" else "P1", value = engine.player1Pairs.toString())
            HudStatPill(label = if (vsBot) "Bot" else "P2", value = engine.player2Pairs.toString())
            HudStatPill(label = "Turns", value = engine.turnsTaken.toString())
        }

        Text(
            text = statusText,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (currentPlayer == MemoryEngine.PLAYER_1) palette.accentBlue else palette.accentCoral,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 4.dp)
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val spacing = 8.dp
            val maxW = (maxWidth - spacing * (engine.cols - 1)) / engine.cols
            val maxH = (maxHeight - spacing * (engine.rows - 1)) / engine.rows
            val cardSize = minOf(maxW, maxH).coerceAtLeast(36.dp)

            Column(
                verticalArrangement = Arrangement.spacedBy(spacing),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                for (r in 0 until engine.rows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        for (c in 0 until engine.cols) {
                            val idx = r * engine.cols + c
                            val card = cards[idx]
                            val revealed = card.isFaceUp || card.isMatched
                            val accent = memoryColor(card.symbolId, palette)

                            Box(
                                modifier = Modifier
                                    .size(cardSize)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            card.isMatched -> accent.copy(alpha = 0.22f)
                                            card.isFaceUp -> MaterialTheme.colorScheme.surfaceContainerHigh
                                            else -> MaterialTheme.colorScheme.primaryContainer
                                        }
                                    )
                                    .border(
                                        width = if (revealed) 1.5.dp else 1.dp,
                                        color = if (revealed) accent else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable(enabled = !isBotTurn && !awaitingHide && !revealed && !complete) {
                                        val outcome = engine.flipCard(idx)
                                        if (outcome != FlipOutcome.IGNORED) {
                                            if (outcome == FlipOutcome.MATCH) haptics.winComplete() else haptics.moveSnap()
                                            version++
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (revealed) {
                                    Icon(
                                        imageVector = memoryIcon(card.symbolId),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(cardSize * 0.54f)
                                    )
                                } else {
                                    Text(
                                        text = "?",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.55f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (complete) {
        val title = when (engine.winner) {
            MemoryEngine.PLAYER_1 -> if (vsBot) "Victory!" else "Player 1 Wins!"
            MemoryEngine.PLAYER_2 -> if (vsBot) "Bot Wins" else "Player 2 Wins!"
            else -> "It's a Draw!"
        }
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(title) },
            text = {
                Text("${if (vsBot) "You" else "P1"} ${engine.player1Pairs} – ${engine.player2Pairs} ${if (vsBot) "Bot" else "P2"} • Score: ${engine.calculateScore(vsBot)}")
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

private val MEMORY_ICONS: List<ImageVector> = listOf(
    Icons.Rounded.Star,
    Icons.Rounded.Favorite,
    Icons.Rounded.Bolt,
    Icons.Rounded.Eco,
    Icons.Rounded.Diamond,
    Icons.Rounded.MusicNote,
    Icons.Rounded.Pets,
    Icons.Rounded.WbSunny,
    Icons.Rounded.NightsStay,
    Icons.Rounded.Flight,
    Icons.Rounded.Anchor,
    Icons.Rounded.AcUnit,
    Icons.Rounded.LocalFireDepartment,
    Icons.Rounded.Cake,
    Icons.Rounded.Key,
    Icons.Rounded.RocketLaunch,
    Icons.Rounded.AutoAwesome,
    Icons.Rounded.BugReport
)

private fun memoryIcon(symbolId: Int): ImageVector =
    MEMORY_ICONS[symbolId % MEMORY_ICONS.size]

private fun memoryColor(symbolId: Int, palette: GamePalette): Color = when (symbolId % 6) {
    0 -> palette.accentBlue
    1 -> palette.accentCoral
    2 -> palette.accentAmber
    3 -> palette.accentTeal
    4 -> palette.accentPurple
    else -> palette.accentSage
}
