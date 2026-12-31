package com.gamey.offline.games.board.reversi

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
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
import com.gamey.offline.registry.DifficultyTier
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class FlipInfo(
    val fromColor: Int,
    val toColor: Int,
    val delayMs: Int
)

@Composable
fun ReversiScreen(
    difficulty: DifficultyTier,
    vsBot: Boolean,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()

    var state by remember(difficulty, vsBot) { mutableStateOf(ReversiState()) }
    var resultRecorded by remember { mutableStateOf(false) }

    var moveAnimSeq by remember { mutableIntStateOf(0) }
    var lastPlacedPos by remember { mutableStateOf<CellPos?>(null) }
    var lastFlippedCells by remember { mutableStateOf<Map<CellPos, FlipInfo>>(emptyMap()) }
    var burstParticles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var boardContainerSize by remember { mutableStateOf(IntSize.Zero) }

    val isBotTurn = vsBot && !state.isTerminal && state.currentPlayer == ReversiState.WHITE
    val validMoves = remember(state) { state.validMovesSet() }

    val hintPulseScale: Float
    val hintPulseAlpha: Float
    if (reducedMotion) {
        hintPulseScale = 1f
        hintPulseAlpha = 0.85f
    } else {
        val hintTransition = rememberInfiniteTransition(label = "reversiHintPulse")
        val s by hintTransition.animateFloat(
            initialValue = 0.86f,
            targetValue = 1.16f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "reversiHintScale"
        )
        val a by hintTransition.animateFloat(
            initialValue = 0.48f,
            targetValue = 0.92f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "reversiHintAlpha"
        )
        hintPulseScale = s
        hintPulseAlpha = a
    }

    fun commitMove(pos: CellPos) {
        val oldState = state
        val newState = oldState.applyMove(pos)
        val flips = buildMap<CellPos, FlipInfo> {
            for (r in 0 until ReversiState.SIZE) {
                for (c in 0 until ReversiState.SIZE) {
                    val cellPos = CellPos(r, c)
                    if (cellPos == pos) continue
                    val before = oldState.cellAt(r, c)
                    val after = newState.cellAt(r, c)
                    if (before != ReversiState.EMPTY && before != after) {
                        val chebyshevDist = maxOf(abs(r - pos.row), abs(c - pos.col))
                        val delayMs = (chebyshevDist - 1).coerceAtLeast(0) * 55
                        put(cellPos, FlipInfo(fromColor = before, toColor = after, delayMs = delayMs))
                    }
                }
            }
        }
        lastPlacedPos = pos
        lastFlippedCells = flips
        moveAnimSeq++
        state = newState
        haptics.moveSnap()
    }

    LaunchedEffect(state, isBotTurn) {
        if (isBotTurn) {
            delay(260L)
            val botMove = withContext(Dispatchers.Default) {
                ReversiBot.chooseMove(state, difficulty)
            }
            if (botMove != null) {
                commitMove(botMove)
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
            if (state.winner != null && !reducedMotion && boardContainerSize.width > 0) {
                burstParticles = createParticleBurst(
                    originX = boardContainerSize.width / 2f,
                    originY = boardContainerSize.height / 2f,
                    colors = listOf(palette.accentAmber, palette.accentSage, palette.neutralPieceLight),
                    count = 18,
                    speedMin = 100f,
                    speedMax = 280f
                )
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
        lastPlacedPos = null
        lastFlippedCells = emptyMap()
        burstParticles = emptyList()
        moveAnimSeq++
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
                .padding(14.dp)
                .onSizeChanged { boardContainerSize = it },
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
                            val flipInfo = lastFlippedCells[pos]
                            val isJustPlaced = pos == lastPlacedPos

                            Box(
                                modifier = Modifier
                                    .size(cellSize)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.accentSage.copy(alpha = 0.42f))
                                    .border(0.5.dp, palette.neutralPieceDark.copy(alpha = 0.22f), RoundedCornerShape(4.dp))
                                    .clickable(enabled = isValid && !state.isTerminal) {
                                        commitMove(pos)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    cell == ReversiState.BLACK || cell == ReversiState.WHITE -> {
                                        ReversiDisc(
                                            cell = cell,
                                            cellSize = cellSize,
                                            palette = palette,
                                            flipInfo = flipInfo,
                                            isJustPlaced = isJustPlaced,
                                            moveAnimSeq = moveAnimSeq,
                                            reducedMotion = reducedMotion
                                        )
                                    }
                                    isValid -> {
                                        Box(
                                            modifier = Modifier
                                                .size(cellSize * 0.24f)
                                                .graphicsLayer {
                                                    scaleX = hintPulseScale
                                                    scaleY = hintPulseScale
                                                    alpha = hintPulseAlpha
                                                }
                                                .clip(CircleShape)
                                                .background(palette.accentAmber)
                                        )
                                    }
                                }
                            }
                        }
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

@Composable
private fun ReversiDisc(
    cell: Int,
    cellSize: Dp,
    palette: GamePalette,
    flipInfo: FlipInfo?,
    isJustPlaced: Boolean,
    moveAnimSeq: Int,
    reducedMotion: Boolean
) {
    val flipRotation = remember { Animatable(0f) }
    val popScale = remember { Animatable(1f) }
    var activeFlip by remember { mutableStateOf<FlipInfo?>(null) }

    LaunchedEffect(moveAnimSeq, flipInfo, isJustPlaced, reducedMotion) {
        if (reducedMotion) {
            activeFlip = null
            flipRotation.snapTo(0f)
            popScale.snapTo(1f)
            return@LaunchedEffect
        }
        if (flipInfo != null && flipInfo.toColor == cell) {
            activeFlip = flipInfo
            flipRotation.snapTo(0f)
            if (flipInfo.delayMs > 0) {
                delay(flipInfo.delayMs.toLong())
            }
            flipRotation.animateTo(
                targetValue = 180f,
                animationSpec = tween(
                    durationMillis = GameMotion.FlipDurationMs,
                    easing = GameMotion.SettleEasing
                )
            )
            activeFlip = null
            flipRotation.snapTo(0f)
        } else if (isJustPlaced) {
            activeFlip = null
            flipRotation.snapTo(0f)
            popScale.snapTo(0.28f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = GameMotion.PopSpring
            )
        } else {
            activeFlip = null
            flipRotation.snapTo(0f)
            popScale.snapTo(1f)
        }
    }

    val rot = flipRotation.value
    val displayedOwner = when {
        activeFlip != null && rot < 90f -> activeFlip!!.fromColor
        else -> cell
    }
    val lift = if (activeFlip != null) {
        1f + 0.14f * sin(rot * PI / 180.0).toFloat()
    } else {
        1f
    }
    val isDark = displayedOwner == ReversiState.BLACK

    Box(
        modifier = Modifier
            .size(cellSize * 0.78f)
            .graphicsLayer {
                rotationY = rot
                cameraDistance = 12f * density
                scaleX = popScale.value * lift
                scaleY = popScale.value * lift
            }
            .clip(CircleShape)
            .background(if (isDark) palette.neutralPieceDark else palette.neutralPieceLight)
            .border(
                width = 1.dp,
                color = if (isDark) palette.neutralPieceLight.copy(alpha = 0.3f)
                else palette.neutralPieceDark.copy(alpha = 0.4f),
                shape = CircleShape
            )
    )
}
