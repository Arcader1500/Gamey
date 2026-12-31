package com.gamey.offline.games.word.wordfinder

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.gamey.offline.core.ui.winPulse
import com.gamey.offline.registry.DifficultyTier

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordFinderScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current

    val engine = remember(difficulty) { WordFinderEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var dragStartCell by remember { mutableStateOf<WordCell?>(null) }
    var activePath by remember { mutableStateOf<List<WordCell>>(emptyList()) }
    var lastFoundWord by remember { mutableStateOf<String?>(null) }
    var lastFoundCells by remember { mutableStateOf<Set<WordCell>>(emptySet()) }
    var resultRecorded by remember { mutableStateOf(false) }
    var burstParticles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var boardPx by remember { mutableStateOf(0f) }

    val theme = remember(version) { engine.theme }
    val grid = remember(version) { engine.grid }
    val gridSize = engine.gridSize
    val targetWords = remember(version) { engine.targetWords }
    val foundWords = remember(version) { engine.foundWords.toSet() }
    val foundPaths = remember(version) { engine.foundPaths.values.toList() }
    val placements = remember(version) { engine.placements }
    val hintCell = remember(version) { engine.hintCell }
    val hintsUsed = remember(version) { engine.hintsUsed }
    val score = remember(version) { engine.score }
    val isComplete = remember(version) { engine.isComplete }

    val popScale = remember { Animatable(1f) }
    LaunchedEffect(lastFoundWord, reducedMotion) {
        if (lastFoundWord != null) {
            if (!reducedMotion) {
                popScale.snapTo(1.26f)
                popScale.animateTo(1f, GameMotion.PopSpring)
            }
        }
    }

    LaunchedEffect(isComplete) {
        if (isComplete && !resultRecorded) {
            resultRecorded = true
            haptics.winComplete()
            onScoreRecorded(score, true)
            if (!reducedMotion && boardPx > 0f) {
                val colors = palette.wordColors()
                burstParticles = createParticleBurst(
                    originX = boardPx / 2f,
                    originY = boardPx / 2f,
                    colors = colors,
                    count = 28,
                    speedMin = 120f,
                    speedMax = 380f,
                    radiusMin = 4f,
                    radiusMax = 9f,
                    lifetimeMs = 820L
                )
            }
        }
    }

    val activePreview = remember(activePath, grid) {
        if (activePath.isEmpty() || grid.isEmpty()) ""
        else buildString(activePath.size) {
            activePath.forEach { cell ->
                if (cell.row in grid.indices && cell.col in grid[cell.row].indices) {
                    append(grid[cell.row][cell.col])
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = WordFinderGame.title,
            difficulty = difficulty,
            subtitle = "${difficulty.displayName} • ${theme.displayName}",
            onExit = onExit,
            rulesSummary = WordFinderGame.rulesSummary,
            onRestart = {
                engine.restart()
                dragStartCell = null
                activePath = emptyList()
                lastFoundWord = null
                lastFoundCells = emptySet()
                resultRecorded = false
                burstParticles = emptyList()
                version++
            },
            actions = {
                IconButton(
                    onClick = {
                        if (!isComplete) {
                            val cell = engine.requestHint()
                            if (cell != null) {
                                haptics.moveSnap()
                                version++
                            }
                        }
                    },
                    enabled = !isComplete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = "Hint",
                        tint = if (isComplete) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        } else {
                            palette.accentAmber
                        },
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Stat pills row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                HudStatPill(
                    label = "Found",
                    value = "${foundWords.size} / ${targetWords.size}",
                    modifier = Modifier.weight(1f)
                )
                HudStatPill(
                    label = "Hints",
                    value = hintsUsed.toString(),
                    modifier = Modifier.weight(1f)
                )
                HudStatPill(
                    label = "Score",
                    value = score.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live selection preview pill
            Box(
                modifier = Modifier.height(34.dp),
                contentAlignment = Alignment.Center
            ) {
                if (activePreview.isNotEmpty()) {
                    Surface(
                        color = palette.accentBlue.copy(alpha = 0.16f),
                        shape = PillShape
                    ) {
                        Text(
                            text = activePreview,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp
                            ),
                            color = palette.accentBlue,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                } else if (hintCell != null) {
                    Text(
                        text = "Hint highlighted in amber",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentAmber
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Word Search Grid
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                val maxBoardDp = minOf(maxWidth, 440.dp)
                val boardPaddingDp = 8.dp
                val innerBoardDp = (maxBoardDp - boardPaddingDp * 2).coerceAtLeast(180.dp)
                val cellSizeDp = innerBoardDp / gridSize
                val cellSizePx = with(density) { cellSizeDp.toPx() }
                val innerBoardPx = cellSizePx * gridSize
                val letterFontSize = when {
                    gridSize <= 8 -> 20.sp
                    gridSize <= 10 -> 16.sp
                    gridSize <= 11 -> 15.sp
                    else -> 13.5.sp
                }

                LaunchedEffect(innerBoardPx) {
                    boardPx = innerBoardPx
                }

                val wordColors = remember(palette) { palette.wordColors() }
                val strokeWidthPx = cellSizePx * 0.78f

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .size(maxBoardDp)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(20.dp)
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(boardPaddingDp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(innerBoardDp)
                                .pointerInput(gridSize, innerBoardPx, isComplete, version) {
                                    if (isComplete || innerBoardPx <= 0f) return@pointerInput
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val start = pointToCell(down.position, cellSizePx, gridSize)
                                        if (start != null) {
                                            dragStartCell = start
                                            activePath = listOf(start)
                                            haptics.moveSnap()
                                        }

                                        var dragging = start != null
                                        while (dragging) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull()
                                                ?: break
                                            if (!change.pressed) {
                                                change.consume()
                                                dragging = false
                                                val pathToSubmit = activePath
                                                val matched = engine.submitSelection(pathToSubmit)
                                                if (matched != null) {
                                                    lastFoundWord = matched
                                                    lastFoundCells = pathToSubmit.toSet()
                                                    haptics.moveSnap()
                                                    if (!reducedMotion && !engine.isComplete) {
                                                        val mid = pathToSubmit[pathToSubmit.size / 2]
                                                        val colorIdx = engine.foundPaths[matched]?.colorIndex ?: 0
                                                        val baseColor = wordColors[colorIdx % wordColors.size]
                                                        burstParticles = createParticleBurst(
                                                            originX = (mid.col + 0.5f) * cellSizePx,
                                                            originY = (mid.row + 0.5f) * cellSizePx,
                                                            colors = listOf(baseColor, palette.accentAmber, Color.White),
                                                            count = 16,
                                                            speedMin = 70f,
                                                            speedMax = 220f,
                                                            lifetimeMs = 520L
                                                        )
                                                    }
                                                    version++
                                                }
                                                dragStartCell = null
                                                activePath = emptyList()
                                            } else {
                                                change.consume()
                                                val anchor = dragStartCell
                                                val current = pointToCell(change.position, cellSizePx, gridSize)
                                                if (anchor != null && current != null) {
                                                    val snapped = WordFinderEngine.computeSnappedPath(
                                                        start = anchor,
                                                        end = current,
                                                        gridSize = gridSize
                                                    )
                                                    if (snapped != activePath) {
                                                        activePath = snapped
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                        ) {
                            // Highlight layer behind letters
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                // Found word pills
                                for (placement in foundPaths) {
                                    if (placement.cells.isEmpty()) continue
                                    val first = placement.cells.first()
                                    val last = placement.cells.last()
                                    val color = wordColors[placement.colorIndex % wordColors.size]
                                    drawLine(
                                        color = color.copy(alpha = 0.36f),
                                        start = Offset(
                                            (first.col + 0.5f) * cellSizePx,
                                            (first.row + 0.5f) * cellSizePx
                                        ),
                                        end = Offset(
                                            (last.col + 0.5f) * cellSizePx,
                                            (last.row + 0.5f) * cellSizePx
                                        ),
                                        strokeWidth = strokeWidthPx,
                                        cap = StrokeCap.Round
                                    )
                                }

                                // Live dragged selection pill
                                if (activePath.isNotEmpty()) {
                                    val first = activePath.first()
                                    val last = activePath.last()
                                    drawLine(
                                        color = palette.accentBlue.copy(alpha = 0.42f),
                                        start = Offset(
                                            (first.col + 0.5f) * cellSizePx,
                                            (first.row + 0.5f) * cellSizePx
                                        ),
                                        end = Offset(
                                            (last.col + 0.5f) * cellSizePx,
                                            (last.row + 0.5f) * cellSizePx
                                        ),
                                        strokeWidth = strokeWidthPx,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }

                            // Letter grid
                            Column(modifier = Modifier.fillMaxSize()) {
                                for (r in 0 until gridSize) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(cellSizeDp)
                                    ) {
                                        for (c in 0 until gridSize) {
                                            val cell = WordCell(r, c)
                                            val isSelected = cell in activePath
                                            val isHint = cell == hintCell
                                            val isJustFound = cell in lastFoundCells
                                            val ch = grid.getOrNull(r)?.getOrNull(c) ?: ' '

                                            Box(
                                                modifier = Modifier
                                                    .size(cellSizeDp)
                                                    .then(
                                                        if (isHint) {
                                                            Modifier
                                                                .winPulse(active = true, minScale = 0.92f, maxScale = 1.12f)
                                                                .padding(2.dp)
                                                                .clip(PillShape)
                                                                .background(palette.accentAmber.copy(alpha = 0.34f))
                                                                .border(
                                                                    width = 2.dp,
                                                                    color = palette.accentAmber,
                                                                    shape = PillShape
                                                                )
                                                        } else {
                                                            Modifier
                                                        }
                                                    )
                                                    .graphicsLayer {
                                                        if (isJustFound) {
                                                            scaleX = popScale.value
                                                            scaleY = popScale.value
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = ch.toString(),
                                                    fontSize = letterFontSize,
                                                    fontWeight = if (isSelected || isHint) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = when {
                                                        isSelected -> MaterialTheme.colorScheme.onSurface
                                                        isHint -> MaterialTheme.colorScheme.onSurface
                                                        else -> MaterialTheme.colorScheme.onSurface
                                                    },
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Particle burst overlay
                            ParticleBurstOverlay(
                                particles = burstParticles,
                                modifier = Modifier.fillMaxSize(),
                                onAllExpired = { burstParticles = emptyList() }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Word bank chips
            Text(
                text = "Words to Find",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val wordColorList = remember(palette) { palette.wordColors() }
                for (word in targetWords) {
                    val isFound = word in foundWords
                    val colorIndex = placements[word]?.colorIndex ?: 0
                    val accent = wordColorList[colorIndex % wordColorList.size]
                    val bgColor by animateColorAsState(
                        targetValue = if (isFound) {
                            accent.copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        animationSpec = tween(GameMotion.StandardMs),
                        label = "wordChipBg"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (isFound) {
                            accent.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        },
                        animationSpec = tween(GameMotion.StandardMs),
                        label = "wordChipBorder"
                    )

                    Row(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(bgColor)
                            .border(1.dp, borderColor, PillShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isFound) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = word,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isFound) FontWeight.Medium else FontWeight.SemiBold,
                                textDecoration = if (isFound) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (isFound) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (isComplete) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = "Puzzle Complete!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "You found all ${targetWords.size} ${theme.displayName.lowercase()} words.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Score: $score  •  Hints: $hintsUsed",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accentSage
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        engine.restart()
                        dragStartCell = null
                        activePath = emptyList()
                        lastFoundWord = null
                        lastFoundCells = emptySet()
                        resultRecorded = false
                        burstParticles = emptyList()
                        version++
                    },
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

private fun pointToCell(offset: Offset, cellSizePx: Float, gridSize: Int): WordCell? {
    if (cellSizePx <= 0f) return null
    val col = (offset.x / cellSizePx).toInt().coerceIn(0, gridSize - 1)
    val row = (offset.y / cellSizePx).toInt().coerceIn(0, gridSize - 1)
    return WordCell(row, col)
}

private fun GamePalette.wordColors(): List<Color> = listOf(
    accentBlue,
    accentTeal,
    accentCoral,
    accentPurple,
    accentSage,
    accentAmber
)
