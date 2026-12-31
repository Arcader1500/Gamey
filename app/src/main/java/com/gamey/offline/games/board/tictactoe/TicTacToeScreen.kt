package com.gamey.offline.games.board.tictactoe

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamey.offline.core.ui.GameHud
import com.gamey.offline.core.ui.HudStatPill
import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.delay

@Composable
fun TicTacToeScreen(
    difficulty: DifficultyTier,
    vsBot: Boolean,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    var gameState by remember { mutableStateOf(TicTacToeState()) }
    var xWins by remember { mutableIntStateOf(0) }
    var oWins by remember { mutableIntStateOf(0) }
    var draws by remember { mutableIntStateOf(0) }
    var matchRecorded by remember { mutableStateOf(false) }

    val botPlayer = TicTacToeState.PLAYER_O
    val isBotTurn = vsBot && !gameState.isTerminal && gameState.currentPlayer == botPlayer

    fun resetBoard() {
        gameState = TicTacToeState()
        matchRecorded = false
    }

    // Trigger bot move after a brief pause so gameplay feels crisp and responsive.
    LaunchedEffect(gameState, isBotTurn, difficulty) {
        if (!isBotTurn) return@LaunchedEffect
        delay(280L)
        val move = TicTacToeBot.chooseMove(gameState, difficulty) ?: return@LaunchedEffect
        gameState = gameState.applyMove(move)
    }

    // Update session tally and persist score when a match ends.
    LaunchedEffect(gameState.isTerminal) {
        if (gameState.isTerminal && !matchRecorded) {
            matchRecorded = true
            when (gameState.winner) {
                TicTacToeState.PLAYER_X -> xWins++
                TicTacToeState.PLAYER_O -> oWins++
                else -> draws++
            }
            val score = TicTacToeBot.matchScore(gameState.winner, difficulty, vsBot)
            val won = if (vsBot) {
                gameState.winner == TicTacToeState.PLAYER_X
            } else {
                gameState.winner != null
            }
            onScoreRecorded(score, won)
        }
    }

    val statusText = when {
        gameState.winner == TicTacToeState.PLAYER_X -> if (vsBot) "You Win! (X)" else "Player X Wins!"
        gameState.winner == TicTacToeState.PLAYER_O -> if (vsBot) "Bot Wins (O)" else "Player O Wins!"
        gameState.isDraw -> "It's a Draw!"
        isBotTurn -> "Bot thinking… (O)"
        gameState.currentPlayer == TicTacToeState.PLAYER_X -> if (vsBot) "Your Turn (X)" else "Player X's Turn"
        else -> "Player O's Turn"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = "Tic Tac Toe",
            difficulty = difficulty,
            onExit = onExit,
            subtitle = if (vsBot) "Vs. Bot" else "Local 2P",
            actions = {
                IconButton(onClick = ::resetBoard) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Restart match",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Session tally
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HudStatPill(
                    label = if (vsBot) "You (X)" else "X Wins",
                    value = xWins.toString(),
                    modifier = Modifier.weight(1f)
                )
                HudStatPill(
                    label = "Draws",
                    value = draws.toString(),
                    modifier = Modifier.weight(1f)
                )
                HudStatPill(
                    label = if (vsBot) "Bot (O)" else "O Wins",
                    value = oWins.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            // Turn / status banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = when (gameState.winner) {
                    TicTacToeState.PLAYER_X -> MaterialTheme.colorScheme.primaryContainer
                    TicTacToeState.PLAYER_O -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = when (gameState.winner) {
                        TicTacToeState.PLAYER_X -> MaterialTheme.colorScheme.onPrimaryContainer
                        TicTacToeState.PLAYER_O -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                )
            }

            // Crisp animated 3x3 board
            TicTacToeBoard(
                state = gameState,
                enabled = !gameState.isTerminal && !isBotTurn,
                onCellClick = { index ->
                    if (!gameState.isTerminal && !isBotTurn && gameState.board[index] == TicTacToeState.EMPTY) {
                        gameState = gameState.applyMove(index)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            )

            // Match actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedVisibility(
                    visible = gameState.isTerminal,
                    enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.92f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExit,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Exit")
                        }
                        Button(
                            onClick = ::resetBoard,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Play Again")
                        }
                    }
                }

                if (!gameState.isTerminal) {
                    OutlinedButton(
                        onClick = ::resetBoard,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Restart Round")
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun TicTacToeBoard(
    state: TicTacToeState,
    enabled: Boolean,
    onCellClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val xColor = MaterialTheme.colorScheme.primary
    val oColor = MaterialTheme.colorScheme.tertiary
    val winLineColor = when (state.winner) {
        TicTacToeState.PLAYER_X -> xColor
        TicTacToeState.PLAYER_O -> oColor
        else -> MaterialTheme.colorScheme.primary
    }
    val winningCells = state.winningLine?.toSet() ?: emptySet()
    val winProgress by animateFloatAsState(
        targetValue = if (state.winningLine != null) 1f else 0f,
        animationSpec = tween(durationMillis = 360),
        label = "winLineProgress"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp,
        modifier = modifier.aspectRatio(1f)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (r in 0 until 3) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (c in 0 until 3) {
                            val idx = r * 3 + c
                            val owner = state.board[idx]
                            val isWinningCell = idx in winningCells

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        when {
                                            isWinningCell && owner == TicTacToeState.PLAYER_X ->
                                                xColor.copy(alpha = 0.18f)
                                            isWinningCell && owner == TicTacToeState.PLAYER_O ->
                                                oColor.copy(alpha = 0.18f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        }
                                    )
                                    .clickable(
                                        enabled = enabled && owner == TicTacToeState.EMPTY,
                                        onClick = { onCellClick(idx) }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                TicTacToeMark(
                                    owner = owner,
                                    xColor = xColor,
                                    oColor = oColor
                                )
                            }
                        }
                    }
                }
            }

            // Winning strike-through line overlay
            val winLine = state.winningLine
            if (winLine != null && winProgress > 0f) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                ) {
                    val cellW = size.width / 3f
                    val cellH = size.height / 3f
                    val startIdx = winLine.first()
                    val endIdx = winLine.last()
                    val start = Offset(
                        x = (startIdx % 3 + 0.5f) * cellW,
                        y = (startIdx / 3 + 0.5f) * cellH
                    )
                    val end = Offset(
                        x = (endIdx % 3 + 0.5f) * cellW,
                        y = (endIdx / 3 + 0.5f) * cellH
                    )
                    val currentEnd = Offset(
                        x = start.x + (end.x - start.x) * winProgress,
                        y = start.y + (end.y - start.y) * winProgress
                    )
                    drawLine(
                        color = winLineColor.copy(alpha = 0.9f),
                        start = start,
                        end = currentEnd,
                        strokeWidth = 14f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun TicTacToeMark(
    owner: Int,
    xColor: Color,
    oColor: Color
) {
    val scale by animateFloatAsState(
        targetValue = if (owner != TicTacToeState.EMPTY) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "markScale"
    )
    if (owner == TicTacToeState.EMPTY || scale <= 0.01f) return

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp)
    ) {
        val stroke = 14f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val half = (minOf(size.width, size.height) / 2f) * scale

        if (owner == TicTacToeState.PLAYER_X) {
            drawLine(
                color = xColor,
                start = Offset(cx - half, cy - half),
                end = Offset(cx + half, cy + half),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = xColor,
                start = Offset(cx + half, cy - half),
                end = Offset(cx - half, cy + half),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        } else {
            drawCircle(
                color = oColor,
                radius = half,
                center = Offset(cx, cy),
                style = Stroke(width = stroke)
            )
        }
    }
}
