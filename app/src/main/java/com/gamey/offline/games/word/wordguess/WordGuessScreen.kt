package com.gamey.offline.games.word.wordguess

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.gamey.offline.core.ui.shakeOffset
import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.delay

private val KEYBOARD_ROW_1 = listOf('Q', 'W', 'E', 'R', 'T', 'Y', 'U', 'I', 'O', 'P')
private val KEYBOARD_ROW_2 = listOf('A', 'S', 'D', 'F', 'G', 'H', 'J', 'K', 'L')
private val KEYBOARD_ROW_3 = listOf('Z', 'X', 'C', 'V', 'B', 'N', 'M')

@Composable
fun WordGuessScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()

    val engine = remember(difficulty) { WordGuessEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var messageVersion by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var lastRevealedRow by remember { mutableIntStateOf(-1) }
    var showEndDialog by remember { mutableStateOf(false) }
    var resultRecorded by remember { mutableStateOf(false) }
    var boardSize by remember { mutableStateOf(IntSize.Zero) }
    var burstParticles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }

    val guesses = remember(version) { engine.guesses.toList() }
    val currentInput = remember(version) { engine.currentInput }
    val keyboardStatuses = remember(version) { engine.keyboardStatuses.toMap() }
    val isWon = remember(version) { engine.isWon }
    val isLost = remember(version) { engine.isLost }
    val isGameOver = isWon || isLost
    val maxAttempts = engine.config.maxAttempts
    val wordLength = engine.config.wordLength

    LaunchedEffect(messageVersion) {
        if (statusMessage != null) {
            delay(1600L)
            statusMessage = null
        }
    }

    LaunchedEffect(isGameOver, isWon) {
        if (isGameOver && !resultRecorded) {
            resultRecorded = true
            if (isWon) {
                streak++
            } else {
                streak = 0
            }
            // Wait for the staggered flip reveal to finish before dialog & burst.
            delay(if (reducedMotion) 120L else wordLength * 110L + GameMotion.FlipDurationMs.toLong())
            onScoreRecorded(engine.score, isWon)
            if (isWon) {
                haptics.winComplete()
                if (!reducedMotion && boardSize.width > 0) {
                    burstParticles = createParticleBurst(
                        originX = boardSize.width / 2f,
                        originY = boardSize.height * 0.42f,
                        colors = listOf(palette.accentSage, palette.accentAmber, palette.accentBlue, Color.White),
                        count = 28,
                        speedMin = 110f,
                        speedMax = 340f,
                        radiusMin = 4f,
                        radiusMax = 8.5f,
                        lifetimeMs = 820L
                    )
                }
            }
            showEndDialog = true
        }
    }

    fun showTransientMessage(msg: String) {
        statusMessage = msg
        messageVersion++
    }

    fun handleKey(ch: Char) {
        if (isGameOver) return
        if (engine.addLetter(ch)) {
            haptics.moveSnap()
            version++
        }
    }

    fun handleBackspace() {
        if (isGameOver) return
        if (engine.deleteLetter()) {
            haptics.moveSnap()
            version++
        }
    }

    fun handleSubmit() {
        if (isGameOver) return
        val rowBeforeSubmit = engine.guesses.size
        when (engine.submitGuess()) {
            SubmitResult.TOO_SHORT -> {
                haptics.invalidAction()
                shakeTrigger++
                showTransientMessage("Need $wordLength letters")
            }
            SubmitResult.INVALID_WORD -> {
                haptics.invalidAction()
                shakeTrigger++
                showTransientMessage("Not in word list")
            }
            SubmitResult.ACCEPTED,
            SubmitResult.WON,
            SubmitResult.LOST -> {
                haptics.moveSnap()
                lastRevealedRow = rowBeforeSubmit
                statusMessage = null
                version++
            }
            SubmitResult.GAME_OVER -> Unit
        }
    }

    fun restartGame() {
        engine.restart()
        lastRevealedRow = -1
        statusMessage = null
        showEndDialog = false
        resultRecorded = false
        burstParticles = emptyList()
        version++
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = WordGuessGame.title,
            difficulty = difficulty,
            subtitle = "${difficulty.displayName} • $maxAttempts tries",
            onExit = onExit,
            rulesSummary = WordGuessGame.rulesSummary,
            onRestart = { restartGame() }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact stats row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HudStatPill(
                    label = "Attempt",
                    value = "${guesses.size.coerceAtMost(maxAttempts)} / $maxAttempts",
                    modifier = Modifier.weight(1f)
                )
                HudStatPill(
                    label = "Tries Left",
                    value = engine.attemptsRemaining.toString(),
                    modifier = Modifier.weight(1f)
                )
                HudStatPill(
                    label = "Streak",
                    value = streak.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            // Transient toast / error banner
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                statusMessage?.let { msg ->
                    Surface(
                        color = MaterialTheme.colorScheme.inverseSurface,
                        shape = PillShape
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // 5 x maxAttempts Tile Grid + Particle Burst
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { boardSize = it },
                contentAlignment = Alignment.Center
            ) {
                val gap = 6.dp
                val tileByWidth = (maxWidth - 24.dp - gap * (wordLength - 1)) / wordLength
                val tileByHeight = (maxHeight - 8.dp - gap * (maxAttempts - 1)) / maxAttempts
                val tileSize = minOf(tileByWidth, tileByHeight, 62.dp).coerceAtLeast(36.dp)

                Column(
                    verticalArrangement = Arrangement.spacedBy(gap),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    for (row in 0 until maxAttempts) {
                        val isCurrentRow = row == guesses.size && !isGameOver
                        val submittedRow = guesses.getOrNull(row)
                        val shouldFlipRow = submittedRow != null && row == lastRevealedRow

                        Row(
                            modifier = if (isCurrentRow) {
                                Modifier.shakeOffset(trigger = shakeTrigger)
                            } else {
                                Modifier
                            },
                            horizontalArrangement = Arrangement.spacedBy(gap)
                        ) {
                            for (col in 0 until wordLength) {
                                val evaluated = submittedRow?.results?.getOrNull(col)
                                val ch = when {
                                    evaluated != null -> evaluated.char
                                    isCurrentRow -> currentInput.getOrNull(col)
                                    else -> null
                                }
                                WordGuessTile(
                                    letter = ch,
                                    status = evaluated?.status ?: LetterStatus.UNKNOWN,
                                    tileSize = tileSize,
                                    flipDelayMs = if (shouldFlipRow) col * 110 else 0,
                                    animateFlip = shouldFlipRow,
                                    reducedMotion = reducedMotion
                                )
                            }
                        }
                    }
                }

                ParticleBurstOverlay(
                    particles = burstParticles,
                    modifier = Modifier.fillMaxSize(),
                    onAllExpired = { burstParticles = emptyList() }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // On-screen QWERTY Keyboard
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (key in KEYBOARD_ROW_1) {
                        KeyboardKey(
                            label = key.toString(),
                            status = keyboardStatuses[key] ?: LetterStatus.UNKNOWN,
                            onClick = { handleKey(key) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (key in KEYBOARD_ROW_2) {
                        KeyboardKey(
                            label = key.toString(),
                            status = keyboardStatuses[key] ?: LetterStatus.UNKNOWN,
                            onClick = { handleKey(key) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ActionKey(
                        label = "ENTER",
                        onClick = { handleSubmit() },
                        modifier = Modifier.weight(1.55f)
                    )
                    for (key in KEYBOARD_ROW_3) {
                        KeyboardKey(
                            label = key.toString(),
                            status = keyboardStatuses[key] ?: LetterStatus.UNKNOWN,
                            onClick = { handleKey(key) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    BackspaceKey(
                        onClick = { handleBackspace() },
                        modifier = Modifier.weight(1.45f)
                    )
                }
            }
        }
    }

    if (showEndDialog) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = if (isWon) "You Got It!" else "Out of Tries",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isWon) {
                            "Solved in ${guesses.size} / $maxAttempts ${if (guesses.size == 1) "try" else "tries"}."
                        } else {
                            "Better luck next round!"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = if (isWon) {
                            palette.accentSage.copy(alpha = 0.16f)
                        } else {
                            palette.accentCoral.copy(alpha = 0.16f)
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Word: ${engine.targetWord}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp
                            ),
                            color = if (isWon) palette.accentSage else palette.accentCoral,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                    if (isWon) {
                        Text(
                            text = "Score: ${engine.score}  •  Streak: $streak",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { restartGame() },
                    shape = PillShape
                ) {
                    Text("Play Again")
                }
            },
            dismissButton = {
                TextButton(onClick = onExit) {
                    Text("Exit")
                }
            }
        )
    }
}

@Composable
private fun WordGuessTile(
    letter: Char?,
    status: LetterStatus,
    tileSize: Dp,
    flipDelayMs: Int,
    animateFlip: Boolean,
    reducedMotion: Boolean
) {
    val palette = LocalGamePalette.current
    val density = LocalDensity.current.density

    val popScale = remember { Animatable(1f) }
    val flipAngle = remember { Animatable(if (status != LetterStatus.UNKNOWN) 180f else 0f) }

    LaunchedEffect(letter, status, reducedMotion) {
        if (letter != null && status == LetterStatus.UNKNOWN && !reducedMotion) {
            popScale.snapTo(1.14f)
            popScale.animateTo(1f, GameMotion.PopSpring)
        } else {
            popScale.snapTo(1f)
        }
    }

    LaunchedEffect(status, animateFlip, flipDelayMs, reducedMotion) {
        if (status == LetterStatus.UNKNOWN) {
            flipAngle.snapTo(0f)
        } else if (animateFlip && !reducedMotion) {
            flipAngle.snapTo(0f)
            if (flipDelayMs > 0) delay(flipDelayMs.toLong())
            flipAngle.animateTo(
                targetValue = 180f,
                animationSpec = tween(durationMillis = GameMotion.FlipDurationMs)
            )
        } else {
            flipAngle.snapTo(180f)
        }
    }

    val angle = flipAngle.value
    val showRevealed = status != LetterStatus.UNKNOWN && angle >= 90f

    val bgColor = when {
        !showRevealed -> MaterialTheme.colorScheme.surfaceContainerLow
        status == LetterStatus.CORRECT -> palette.accentSage
        status == LetterStatus.PRESENT -> palette.accentAmber
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }

    val borderColor = when {
        showRevealed && status == LetterStatus.CORRECT -> palette.accentSage
        showRevealed && status == LetterStatus.PRESENT -> palette.accentAmber
        showRevealed -> MaterialTheme.colorScheme.outlineVariant
        letter != null -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }

    val textColor = when {
        !showRevealed -> MaterialTheme.colorScheme.onSurface
        status == LetterStatus.CORRECT || status == LetterStatus.PRESENT -> Color.White
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
    }

    Box(
        modifier = Modifier
            .size(tileSize)
            .graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
                rotationX = angle
                cameraDistance = 12f * density
            }
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(
                width = if (letter != null && !showRevealed) 2.dp else 1.5.dp,
                color = borderColor,
                shape = RoundedCornerShape(10.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (letter != null) {
            Text(
                text = letter.toString(),
                modifier = Modifier.graphicsLayer {
                    // Keep glyphs upright after crossing 90 degrees of rotationX.
                    if (angle >= 90f) {
                        rotationX = 180f
                    }
                },
                fontSize = (tileSize.value * 0.48f).sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun KeyboardKey(
    label: String,
    status: LetterStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGamePalette.current
    val targetBg = when (status) {
        LetterStatus.CORRECT -> palette.accentSage
        LetterStatus.PRESENT -> palette.accentAmber
        LetterStatus.ABSENT -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
        LetterStatus.UNKNOWN -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val targetFg = when (status) {
        LetterStatus.CORRECT, LetterStatus.PRESENT -> Color.White
        LetterStatus.ABSENT -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
        LetterStatus.UNKNOWN -> MaterialTheme.colorScheme.onSurface
    }

    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(GameMotion.StandardMs),
        label = "keyBg"
    )
    val fgColor by animateColorAsState(
        targetValue = targetFg,
        animationSpec = tween(GameMotion.StandardMs),
        label = "keyFg"
    )

    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = fgColor,
            maxLines = 1
        )
    }
}

@Composable
private fun ActionKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1
        )
    }
}

@Composable
private fun BackspaceKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.Backspace,
            contentDescription = "Backspace",
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
    }
}
