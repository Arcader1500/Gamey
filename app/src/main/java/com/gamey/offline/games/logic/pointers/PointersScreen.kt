package com.gamey.offline.games.logic.pointers

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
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
import com.gamey.offline.core.ui.winPulse
import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private data class FlyingArrow(
    val id: Long,
    val row: Int,
    val col: Int,
    val direction: Direction
)

@Composable
fun PointersScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()

    val engine = remember(difficulty) { PointersEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var resultRecorded by remember { mutableStateOf(false) }
    var boardSizePx by remember { mutableStateOf(IntSize.Zero) }
    var burstParticles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }

    var hintCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var blockedCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var blockedTrigger by remember { mutableIntStateOf(0) }
    var nextFlyId by remember { mutableStateOf(1L) }
    val flyingArrows = remember { mutableStateListOf<FlyingArrow>() }

    val grid = remember(version) { engine.snapshot() }
    val solved = remember(version) { engine.isSolved }

    LaunchedEffect(solved, version) {
        if (!solved && engine.moves > 0) {
            while (!engine.isSolved) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    LaunchedEffect(blockedTrigger) {
        if (blockedTrigger > 0) {
            delay(320L)
            blockedCell = null
        }
    }

    LaunchedEffect(solved) {
        if (solved && !resultRecorded) {
            resultRecorded = true
            haptics.winComplete()
            if (!reducedMotion && boardSizePx.width > 0 && boardSizePx.height > 0) {
                burstParticles = createParticleBurst(
                    originX = boardSizePx.width / 2f,
                    originY = boardSizePx.height / 2f,
                    colors = listOf(
                        palette.accentBlue,
                        palette.accentTeal,
                        palette.accentAmber,
                        palette.accentPurple
                    ),
                    count = 24
                )
            }
            onScoreRecorded(engine.calculateScore(elapsedSeconds), true)
        }
    }

    fun directionColor(dir: Direction): Color = when (dir) {
        Direction.UP -> palette.accentBlue
        Direction.RIGHT -> palette.accentTeal
        Direction.DOWN -> palette.accentPurple
        Direction.LEFT -> palette.accentAmber
    }

    fun restart() {
        engine.reset()
        elapsedSeconds = 0
        resultRecorded = false
        burstParticles = emptyList()
        hintCell = null
        blockedCell = null
        flyingArrows.clear()
        version++
    }

    fun undo() {
        if (engine.undo()) {
            haptics.moveSnap()
            hintCell = null
            blockedCell = null
            version++
        }
    }

    fun showHint() {
        val hint = engine.findHint()
        if (hint != null) {
            hintCell = hint
            haptics.moveSnap()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = PointersGame.title,
            difficulty = difficulty,
            subtitle = "${engine.size}×${engine.size} grid",
            onExit = onExit,
            onUndo = ::undo,
            undoEnabled = engine.canUndo,
            rulesSummary = PointersGame.rulesSummary,
            onRestart = ::restart,
            actions = {
                IconButton(
                    onClick = ::showHint,
                    enabled = !solved,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = "Hint",
                        modifier = Modifier.size(24.dp),
                        tint = if (!solved) palette.accentAmber else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = "Left", value = "${engine.remainingCount}/${engine.totalTiles}")
            HudStatPill(label = "Moves", value = engine.moves.toString())
            if (engine.mistakes > 0) {
                HudStatPill(label = "Blocked", value = engine.mistakes.toString())
            }
            HudStatPill(label = "Time", value = "%d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60))
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(20.dp)
                .onSizeChanged { boardSizePx = it },
            contentAlignment = Alignment.Center
        ) {
            val spacing = 6.dp
            val boardDp = minOf(maxWidth, maxHeight)
            val innerDp = boardDp - 20.dp
            val tileSize = (innerDp - spacing * (engine.size - 1)) / engine.size
            val density = LocalDensity.current
            val stepPx = with(density) { (tileSize + spacing).toPx() }
            val flyDistancePx = with(density) { boardDp.toPx() } + stepPx

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(10.dp)
            ) {
                Box(modifier = Modifier.size(innerDp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                        for (r in 0 until engine.size) {
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                                for (c in 0 until engine.size) {
                                    val dir = grid[r][c]
                                    val isHint = hintCell == (r to c)
                                    val isBlocked = blockedCell == (r to c)

                                    Box(
                                        modifier = Modifier
                                            .size(tileSize)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.35f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (dir != null) {
                                            val accent = directionColor(dir)
                                            val tileBorderColor = when {
                                                isBlocked -> palette.accentCoral
                                                isHint -> palette.accentAmber
                                                else -> accent.copy(alpha = 0.55f)
                                            }
                                            val tileBgColor = when {
                                                isBlocked -> palette.accentCoral.copy(alpha = 0.24f)
                                                isHint -> palette.accentAmber.copy(alpha = 0.22f)
                                                else -> accent.copy(alpha = 0.14f)
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .shakeOffset(
                                                        trigger = if (isBlocked) blockedTrigger else 0,
                                                        amplitudeDp = 6f,
                                                        durationMs = 240
                                                    )
                                                    .winPulse(
                                                        active = isHint,
                                                        minScale = 0.94f,
                                                        maxScale = 1.07f
                                                    )
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(tileBgColor)
                                                    .border(
                                                        width = if (isHint || isBlocked) 2.dp else 1.2.dp,
                                                        color = tileBorderColor,
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .clickable(
                                                        enabled = !solved,
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        when (val res = engine.tap(r, c)) {
                                                            is MoveResult.Cleared -> {
                                                                haptics.moveSnap()
                                                                if (hintCell == (r to c)) hintCell = null
                                                                blockedCell = null
                                                                if (!reducedMotion) {
                                                                    flyingArrows.add(
                                                                        FlyingArrow(
                                                                            id = nextFlyId++,
                                                                            row = res.row,
                                                                            col = res.col,
                                                                            direction = res.direction
                                                                        )
                                                                    )
                                                                }
                                                                version++
                                                            }
                                                            is MoveResult.Blocked -> {
                                                                haptics.invalidAction()
                                                                blockedCell = r to c
                                                                blockedTrigger++
                                                                version++
                                                            }
                                                            MoveResult.Empty,
                                                            MoveResult.AlreadySolved -> Unit
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ArrowUpward,
                                                    contentDescription = dir.name,
                                                    tint = if (isBlocked) palette.accentCoral else accent,
                                                    modifier = Modifier
                                                        .size(tileSize * 0.56f)
                                                        .graphicsLayer {
                                                            rotationZ = dir.rotationDegrees
                                                        }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Smooth fly-out overlay for cleared arrows
                    for (arrow in flyingArrows) {
                        key(arrow.id) {
                            val progress = remember(arrow.id) { Animatable(0f) }
                            val accent = directionColor(arrow.direction)

                            LaunchedEffect(arrow.id) {
                                progress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = 320,
                                        easing = GameMotion.DropGravityEasing
                                    )
                                )
                                flyingArrows.remove(arrow)
                            }

                            val baseX = arrow.col * stepPx
                            val baseY = arrow.row * stepPx
                            val dx = arrow.direction.dCol * flyDistancePx * progress.value
                            val dy = arrow.direction.dRow * flyDistancePx * progress.value
                            val alpha = (1f - progress.value * 0.85f).coerceIn(0f, 1f)

                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            x = (baseX + dx).roundToInt(),
                                            y = (baseY + dy).roundToInt()
                                        )
                                    }
                                    .size(tileSize)
                                    .graphicsLayer {
                                        this.alpha = alpha
                                        val s = 1f + progress.value * 0.08f
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.25f))
                                    .border(1.5.dp, accent, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier
                                        .size(tileSize * 0.56f)
                                        .graphicsLayer { rotationZ = arrow.direction.rotationDegrees }
                                )
                            }
                        }
                    }
                }
            }

            ParticleBurstOverlay(
                particles = burstParticles,
                modifier = Modifier.matchParentSize(),
                onAllExpired = { burstParticles = emptyList() }
            )
        }
    }

    if (solved) {
        val score = engine.calculateScore(elapsedSeconds)
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Board Cleared!") },
            text = {
                Text(
                    "Cleared in ${engine.moves} moves • ${engine.mistakes} blocked • Time %d:%02d • Score: $score"
                        .format(elapsedSeconds / 60, elapsedSeconds % 60)
                )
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
