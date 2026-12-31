package com.gamey.offline.games.board.fourinarow

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import com.gamey.offline.core.engine.grid.CellPos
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class DroppingDisc(
    val col: Int,
    val targetRow: Int,
    val player: Int,
    val moveId: Int
)

@Composable
fun FourInARowScreen(
    difficulty: DifficultyTier,
    vsBot: Boolean,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current

    var state by remember(difficulty, vsBot) { mutableStateOf(FourInARowState()) }
    var p1Wins by remember(difficulty, vsBot) { mutableIntStateOf(0) }
    var p2Wins by remember(difficulty, vsBot) { mutableIntStateOf(0) }
    var draws by remember(difficulty, vsBot) { mutableIntStateOf(0) }
    var resultRecorded by remember { mutableStateOf(false) }
    var showResultDialog by remember { mutableStateOf(false) }

    var droppingDisc by remember { mutableStateOf<DroppingDisc?>(null) }
    var moveCounter by remember { mutableIntStateOf(0) }
    var lastSelectedCol by remember { mutableStateOf<Int?>(null) }
    var burstParticles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var boardContainerSize by remember { mutableStateOf(IntSize.Zero) }

    val dropProgress = remember { Animatable(0f) }
    val bounceOffset = remember { Animatable(0f) }

    val isDropping = droppingDisc != null
    val isBotTurn = vsBot && !state.isTerminal && state.currentPlayer == FourInARowState.PLAYER_2

    fun startDrop(col: Int) {
        if (droppingDisc != null || state.isTerminal) return
        val targetRow = state.dropRowFor(col) ?: return
        lastSelectedCol = col
        moveCounter++
        droppingDisc = DroppingDisc(
            col = col,
            targetRow = targetRow,
            player = state.currentPlayer,
            moveId = moveCounter
        )
    }

    LaunchedEffect(droppingDisc?.moveId) {
        val activeDrop = droppingDisc ?: return@LaunchedEffect
        if (reducedMotion) {
            state = state.applyMove(activeDrop.col)
            haptics.moveSnap()
            droppingDisc = null
            return@LaunchedEffect
        }

        val dropDurationMs = (220 + activeDrop.targetRow * 16).coerceIn(220, 320)
        dropProgress.snapTo(0f)
        bounceOffset.snapTo(0f)
        dropProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = dropDurationMs,
                easing = GameMotion.DropGravityEasing
            )
        )
        haptics.moveSnap()
        // Subtle tactile bounce/settle on landing.
        bounceOffset.snapTo(-0.16f)
        bounceOffset.animateTo(
            targetValue = 0f,
            animationSpec = GameMotion.BounceSpring
        )
        state = state.applyMove(activeDrop.col)
        droppingDisc = null
    }

    LaunchedEffect(state, isBotTurn, isDropping) {
        if (isBotTurn && !isDropping) {
            delay(220L)
            val botCol = withContext(Dispatchers.Default) {
                FourInARowBot.chooseMove(state, difficulty)
            }
            if (botCol != null && state.dropRowFor(botCol) != null && droppingDisc == null) {
                startDrop(botCol)
            }
        }
    }

    LaunchedEffect(state.isTerminal) {
        if (state.isTerminal && !resultRecorded) {
            resultRecorded = true
            when (state.winner) {
                FourInARowState.PLAYER_1 -> {
                    p1Wins++
                    haptics.winComplete()
                }
                FourInARowState.PLAYER_2 -> {
                    p2Wins++
                    if (vsBot) haptics.invalidAction() else haptics.winComplete()
                }
                else -> draws++
            }
            if (state.winner != null && !reducedMotion && boardContainerSize.width > 0) {
                val winnerColor = if (state.winner == FourInARowState.PLAYER_1) {
                    palette.accentBlue
                } else {
                    palette.accentCoral
                }
                burstParticles = createParticleBurst(
                    originX = boardContainerSize.width / 2f,
                    originY = boardContainerSize.height / 2f,
                    colors = listOf(winnerColor, palette.accentAmber, palette.neutralPieceLight),
                    count = 20,
                    speedMin = 110f,
                    speedMax = 300f
                )
            }
            onScoreRecorded(
                FourInARowBot.matchScore(state, difficulty, vsBot),
                state.winner == FourInARowState.PLAYER_1
            )
            if (!reducedMotion && state.winner != null) {
                delay(380L)
            }
            showResultDialog = true
        }
    }

    fun restart() {
        state = FourInARowState()
        resultRecorded = false
        showResultDialog = false
        droppingDisc = null
        lastSelectedCol = null
        burstParticles = emptyList()
    }

    val statusText = when {
        state.winner == FourInARowState.PLAYER_1 -> if (vsBot) "You Win!" else "Player 1 Wins!"
        state.winner == FourInARowState.PLAYER_2 -> if (vsBot) "Bot Wins" else "Player 2 Wins!"
        state.isDraw -> "Draw"
        isBotTurn -> "Bot thinking…"
        state.currentPlayer == FourInARowState.PLAYER_1 -> if (vsBot) "Your Turn (Blue)" else "Player 1 (Blue)"
        else -> "Player 2 (Coral)"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = FourInARowGame.title,
            difficulty = difficulty,
            subtitle = if (vsBot) "Vs. Bot • ${difficulty.displayName}" else "Pass & Play",
            onExit = onExit,
            rulesSummary = FourInARowGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = if (vsBot) "You" else "P1", value = p1Wins.toString())
            HudStatPill(label = "Draws", value = draws.toString())
            HudStatPill(label = if (vsBot) "Bot" else "P2", value = p2Wins.toString())
        }

        Text(
            text = statusText,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = when (state.currentPlayer) {
                FourInARowState.PLAYER_1 -> palette.accentBlue
                else -> palette.accentCoral
            },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 4.dp)
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp)
                .onSizeChanged { boardContainerSize = it },
            contentAlignment = Alignment.Center
        ) {
            val spacing = 6.dp
            val boardPadding = 12.dp
            val maxW = (maxWidth - boardPadding * 2 - spacing * (FourInARowState.COLS - 1)) / FourInARowState.COLS
            val maxH = (maxHeight - boardPadding * 2 - spacing * (FourInARowState.ROWS - 1)) / FourInARowState.ROWS
            val cellSize = minOf(maxW, maxH).coerceAtLeast(24.dp)
            val winSet = remember(state) { state.winningLine?.toSet().orEmpty() }
            val cellStepPx = with(density) { (cellSize + spacing).toPx() }
            val cellSizePx = with(density) { cellSize.toPx() }

            val activePlayerColor = if (state.currentPlayer == FourInARowState.PLAYER_1) {
                palette.accentBlue
            } else {
                palette.accentCoral
            }

            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                        .padding(boardPadding)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing)
                    ) {
                        for (c in 0 until FourInARowState.COLS) {
                            val targetRow = state.dropRowFor(c)
                            val colPlayable = !state.isTerminal && !isBotTurn && !isDropping && targetRow != null
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = colPlayable) {
                                        if (state.dropRowFor(c) != null) {
                                            startDrop(c)
                                        } else {
                                            haptics.invalidAction()
                                        }
                                    },
                                verticalArrangement = Arrangement.spacedBy(spacing)
                            ) {
                                for (r in 0 until FourInARowState.ROWS) {
                                    val cell = state.cellAt(r, c)
                                    val isWinCell = CellPos(r, c) in winSet
                                    val isPreviewCell = colPlayable && r == targetRow
                                    val discColor = when (cell) {
                                        FourInARowState.PLAYER_1 -> palette.accentBlue
                                        FourInARowState.PLAYER_2 -> palette.accentCoral
                                        else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(cellSize)
                                            .winPulse(active = isWinCell)
                                            .clip(CircleShape)
                                            .background(discColor)
                                            .border(
                                                width = if (isWinCell) 3.dp else 1.dp,
                                                color = if (isWinCell) palette.accentAmber
                                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isPreviewCell) {
                                            Box(
                                                modifier = Modifier
                                                    .size(cellSize * if (lastSelectedCol == c) 0.34f else 0.20f)
                                                    .clip(CircleShape)
                                                    .background(
                                                        activePlayerColor.copy(
                                                            alpha = if (lastSelectedCol == c) 0.38f else 0.16f
                                                        )
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Gravity-accelerated falling disc overlay.
                    val activeDrop = droppingDisc
                    if (activeDrop != null) {
                        val startY = -cellStepPx
                        val endY = activeDrop.targetRow * cellStepPx
                        val currentY = startY + (endY - startY) * dropProgress.value + (bounceOffset.value * cellSizePx)
                        val currentX = activeDrop.col * cellStepPx
                        val dropColor = if (activeDrop.player == FourInARowState.PLAYER_1) {
                            palette.accentBlue
                        } else {
                            palette.accentCoral
                        }
                        Box(
                            modifier = Modifier
                                .size(cellSize)
                                .graphicsLayer {
                                    translationX = currentX
                                    translationY = currentY
                                }
                                .clip(CircleShape)
                                .background(dropColor)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }

            if (burstParticles.isNotEmpty()) {
                ParticleBurstOverlay(
                    particles = burstParticles,
                    modifier = Modifier.fillMaxSize(),
                    onAllExpired = { burstParticles = emptyList() }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showResultDialog && state.isTerminal) {
        val title = when (state.winner) {
            FourInARowState.PLAYER_1 -> if (vsBot) "Victory!" else "Player 1 Wins!"
            FourInARowState.PLAYER_2 -> if (vsBot) "Bot Wins" else "Player 2 Wins!"
            else -> "It's a Draw!"
        }
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(title) },
            text = { Text("Score: ${FourInARowBot.matchScore(state, difficulty, vsBot)}") },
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
