package com.gamey.offline.games.cards.solitaire

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamey.offline.core.engine.cards.Card
import com.gamey.offline.core.engine.cards.Suit
import com.gamey.offline.core.ui.BurstParticle
import com.gamey.offline.core.ui.GameDialogShape
import com.gamey.offline.core.ui.GameHud
import com.gamey.offline.core.ui.GameMotion
import com.gamey.offline.core.ui.HudStatPill
import com.gamey.offline.core.ui.LocalGameHaptics
import com.gamey.offline.core.ui.LocalGamePalette
import com.gamey.offline.core.ui.ParticleBurstOverlay
import com.gamey.offline.core.ui.createParticleBurst
import com.gamey.offline.core.ui.rememberReducedMotion
import com.gamey.offline.core.ui.winPulse
import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.delay

@Composable
fun SolitaireScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val engine = remember(difficulty) { SolitaireEngine(difficulty) }
    var state by remember(engine) { mutableStateOf(engine.state()) }
    var selected by remember(engine) { mutableStateOf<CardLocation?>(null) }
    var hintMove by remember(engine) { mutableStateOf<SolitaireMove?>(null) }
    var autoCompleting by remember(engine) { mutableStateOf(false) }
    var recordedWin by remember(engine) { mutableStateOf(false) }

    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalGamePalette.current
    val haptics = LocalGameHaptics.current
    val reducedMotion = rememberReducedMotion()
    val isDark = colorScheme.surface.luminance() < 0.5f

    var playAreaSize by remember { mutableStateOf(IntSize.Zero) }
    var burstParticles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }

    val feltBg = if (isDark) {
        lerp(colorScheme.surfaceContainerLowest, palette.accentSage, 0.22f)
    } else {
        lerp(colorScheme.surfaceContainerLow, palette.accentSage, 0.24f)
    }
    val slotBg = if (isDark) {
        lerp(feltBg, Color.Black, 0.24f)
    } else {
        lerp(feltBg, palette.accentSage, 0.14f)
    }
    val slotBorder = palette.accentSage.copy(alpha = if (isDark) 0.45f else 0.55f)
    val slotLabelColor = colorScheme.onSurface.copy(alpha = 0.45f)
    val cardBackOuter = lerp(palette.accentBlue, Color(0xFF0F2647), 0.35f)
    val cardBackInner = lerp(cardBackOuter, Color.Black, 0.22f)
    val cardFaceBg = palette.neutralPieceLight
    val cardBorderDefault = palette.neutralPieceDark.copy(alpha = 0.22f)
    val redSuitColor = if (isDark) {
        lerp(palette.accentCoral, Color(0xFF7A1C12), 0.32f)
    } else {
        palette.accentCoral
    }
    val blackSuitColor = palette.neutralPieceDark
    val selectedColor = palette.accentAmber
    val hintColor = palette.accentTeal
    val exhaustedColor = palette.accentCoral

    fun syncState() {
        val next = engine.state()
        state = next
        if (next.isWon && !recordedWin) {
            recordedWin = true
            autoCompleting = false
            haptics.winComplete()
            if (!reducedMotion && playAreaSize.width > 0 && playAreaSize.height > 0) {
                burstParticles = createParticleBurst(
                    originX = playAreaSize.width / 2f,
                    originY = playAreaSize.height / 3f,
                    colors = listOf(
                        palette.accentAmber,
                        palette.accentTeal,
                        palette.accentCoral,
                        palette.accentBlue,
                        palette.accentSage
                    ),
                    count = 24
                )
            }
            onScoreRecorded(next.score, true)
        }
    }

    LaunchedEffect(autoCompleting, state.isWon) {
        if (autoCompleting && !state.isWon) {
            delay(85L)
            val moved = engine.autoCompleteStep()
            syncState()
            if (!moved) {
                autoCompleting = false
            }
        }
    }

    fun newDeal() {
        selected = null
        hintMove = null
        autoCompleting = false
        recordedWin = false
        burstParticles = emptyList()
        state = engine.newDeal()
    }

    fun handleTapLocation(location: CardLocation) {
        hintMove = null
        val currentSelection = selected
        if (currentSelection == null) {
            selected = location
            return
        }
        if (currentSelection == location) {
            // Tapping the same card twice attempts an auto-move
            if (engine.autoMoveFrom(location)) {
                haptics.moveSnap()
                selected = null
                syncState()
            } else {
                haptics.invalidAction()
                selected = null
            }
            return
        }
        if (engine.move(currentSelection, location)) {
            haptics.moveSnap()
            selected = null
            syncState()
        } else {
            val nextSelection = when (location) {
                is CardLocation.Foundation -> if (state.foundations[location.index].isNotEmpty()) location else null
                CardLocation.Waste -> if (state.waste.isNotEmpty()) location else null
                is CardLocation.Tableau -> {
                    val col = state.tableau[location.column]
                    if (location.cardIndex in col.indices && col[location.cardIndex].faceUp) location else null
                }
                CardLocation.Stock -> null
            }
            if (nextSelection == null) {
                haptics.invalidAction()
            }
            selected = nextSelection
        }
    }

    fun handleDoubleTap(location: CardLocation) {
        hintMove = null
        selected = null
        if (engine.autoMoveFrom(location)) {
            haptics.moveSnap()
            syncState()
        } else {
            haptics.invalidAction()
        }
    }

    val subtitle = buildString {
        append(if (state.drawMode == DrawMode.DRAW_1) "Draw 1" else "Draw 3")
        val remaining = state.passesRemaining
        if (remaining != null) {
            append(" • $remaining pass${if (remaining == 1) "" else "es"} left")
        } else {
            append(" • Unlimited")
        }
    }

    Scaffold(
        topBar = {
            GameHud(
                title = "Solitaire",
                difficulty = difficulty,
                subtitle = subtitle,
                onExit = onExit,
                onUndo = {
                    selected = null
                    hintMove = null
                    if (engine.undo()) {
                        haptics.moveSnap()
                        syncState()
                    }
                },
                undoEnabled = state.canUndo && !autoCompleting,
                rulesSummary = SolitaireGame.rulesSummary,
                onRestart = { newDeal() }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(feltBg)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HudStatPill(label = "Score", value = state.score.toString(), modifier = Modifier.weight(1f))
                HudStatPill(label = "Moves", value = state.moves.toString(), modifier = Modifier.weight(1f))
                HudStatPill(
                    label = "Found.",
                    value = "${state.foundations.sumOf { it.size }}/52",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onSizeChanged { playAreaSize = it }
            ) {
                val gap = 3.dp
                val cardWidth = ((maxWidth - gap * 6) / 7).coerceAtMost(112.dp)
                val cardHeight = cardWidth * 1.48f
                val faceDownStep = (cardHeight * 0.16f).coerceIn(10.dp, 18.dp)
                val faceUpStep = (cardHeight * 0.29f).coerceIn(22.dp, 36.dp)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Top Row: Stock, Waste, spacer, 4 Foundations
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Stock
                        StockPileView(
                            count = state.stock.size,
                            exhausted = state.stockExhausted,
                            passesRemaining = state.passesRemaining,
                            highlighted = hintMove?.from == CardLocation.Stock,
                            width = cardWidth,
                            height = cardHeight,
                            slotBg = slotBg,
                            slotBorder = slotBorder,
                            hintColor = hintColor,
                            exhaustedColor = exhaustedColor,
                            cardBackOuter = cardBackOuter,
                            resetIconColor = colorScheme.onSurface.copy(alpha = 0.72f),
                            onClick = {
                                selected = null
                                hintMove = null
                                if (engine.drawFromStock()) {
                                    haptics.moveSnap()
                                    syncState()
                                } else {
                                    haptics.invalidAction()
                                }
                            }
                        )

                        // Waste
                        WastePileView(
                            waste = state.waste,
                            drawMode = state.drawMode,
                            selected = selected == CardLocation.Waste,
                            highlighted = hintMove?.from == CardLocation.Waste,
                            width = cardWidth,
                            height = cardHeight,
                            slotBg = slotBg,
                            slotBorder = slotBorder,
                            slotLabelColor = slotLabelColor,
                            cardFaceBg = cardFaceBg,
                            cardBorderDefault = cardBorderDefault,
                            redSuitColor = redSuitColor,
                            blackSuitColor = blackSuitColor,
                            selectedColor = selectedColor,
                            hintColor = hintColor,
                            onTap = {
                                if (state.waste.isNotEmpty()) {
                                    handleTapLocation(CardLocation.Waste)
                                }
                            },
                            onDoubleTap = {
                                if (state.waste.isNotEmpty()) {
                                    handleDoubleTap(CardLocation.Waste)
                                }
                            }
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        // 4 Foundations
                        for (fIndex in 0 until 4) {
                            val pile = state.foundations[fIndex]
                            val loc = CardLocation.Foundation(fIndex)
                            FoundationSlotView(
                                topCard = pile.lastOrNull(),
                                suitHint = SolitaireEngine.FOUNDATION_HINTS[fIndex],
                                selected = selected == loc,
                                highlighted = hintMove?.to == loc,
                                width = cardWidth,
                                height = cardHeight,
                                slotBg = slotBg,
                                slotBorder = slotBorder,
                                slotLabelColor = slotLabelColor,
                                cardFaceBg = cardFaceBg,
                                cardBorderDefault = cardBorderDefault,
                                redSuitColor = redSuitColor,
                                blackSuitColor = blackSuitColor,
                                selectedColor = selectedColor,
                                hintColor = hintColor,
                                onClick = { handleTapLocation(loc) }
                            )
                        }
                    }

                    // 7 Cascading Tableau Columns
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.Top
                    ) {
                        for (colIndex in 0 until 7) {
                            val column = state.tableau[colIndex]
                            val isTargetHint = hintMove?.to is CardLocation.Tableau &&
                                (hintMove?.to as CardLocation.Tableau).column == colIndex
                            TableauColumnView(
                                column = column,
                                columnIndex = colIndex,
                                selected = selected,
                                hintFrom = hintMove?.from,
                                isTargetHint = isTargetHint,
                                width = cardWidth,
                                height = cardHeight,
                                faceDownStep = faceDownStep,
                                faceUpStep = faceUpStep,
                                slotBg = slotBg,
                                slotBorder = slotBorder,
                                slotLabelColor = slotLabelColor,
                                cardBackOuter = cardBackOuter,
                                cardBackInner = cardBackInner,
                                cardFaceBg = cardFaceBg,
                                cardBorderDefault = cardBorderDefault,
                                redSuitColor = redSuitColor,
                                blackSuitColor = blackSuitColor,
                                selectedColor = selectedColor,
                                hintColor = hintColor,
                                onEmptyTap = {
                                    handleTapLocation(CardLocation.Tableau(colIndex, 0))
                                },
                                onCardTap = { cardIndex ->
                                    handleTapLocation(CardLocation.Tableau(colIndex, cardIndex))
                                },
                                onCardDoubleTap = { cardIndex ->
                                    handleDoubleTap(CardLocation.Tableau(colIndex, cardIndex))
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                ParticleBurstOverlay(
                    particles = burstParticles,
                    modifier = Modifier.matchParentSize(),
                    onAllExpired = { burstParticles = emptyList() }
                )
            }

            // Bottom Action Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        val hint = engine.findHint()
                        hintMove = hint
                        if (hint?.from != null && hint.from != CardLocation.Stock) {
                            selected = hint.from
                        }
                    },
                    enabled = !state.isWon && !autoCompleting,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Hint", maxLines = 1)
                }

                Button(
                    onClick = { autoCompleting = true },
                    enabled = (state.canAutoComplete || engine.findSafeAutoHomeMove() != null) && !autoCompleting,
                    modifier = Modifier.weight(1.25f)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (state.canAutoComplete) "Auto-Finish" else "Auto-Home", maxLines = 1, fontSize = 12.sp)
                }
            }
        }
    }

    if (state.isWon) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            title = { Text("You Won!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Score: ${state.score}", style = MaterialTheme.typography.titleMedium)
                    Text("Moves: ${state.moves}")
                }
            },
            confirmButton = {
                Button(onClick = { newDeal() }) {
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
private fun StockPileView(
    count: Int,
    exhausted: Boolean,
    passesRemaining: Int?,
    highlighted: Boolean,
    width: Dp,
    height: Dp,
    slotBg: Color,
    slotBorder: Color,
    hintColor: Color,
    exhaustedColor: Color,
    cardBackOuter: Color,
    resetIconColor: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(7.dp)
    val reducedMotion = rememberReducedMotion()
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) hintColor else slotBorder,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = GameMotion.QuickMs),
        label = "stockBorder"
    )
    Box(
        modifier = Modifier
            .size(width, height)
            .winPulse(active = highlighted, minScale = 0.97f, maxScale = 1.04f)
            .clip(shape)
            .background(if (count > 0) cardBackOuter else slotBg)
            .border(
                width = if (highlighted) 2.5.dp else 1.5.dp,
                color = borderColor,
                shape = shape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (count > 0) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$count",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                if (passesRemaining != null) {
                    Text(
                        text = "${passesRemaining}p",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 9.sp
                    )
                }
            }
        } else {
            Text(
                text = if (exhausted) "✕" else "↻",
                color = if (exhausted) exhaustedColor else resetIconColor,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun WastePileView(
    waste: List<Card>,
    drawMode: DrawMode,
    selected: Boolean,
    highlighted: Boolean,
    width: Dp,
    height: Dp,
    slotBg: Color,
    slotBorder: Color,
    slotLabelColor: Color,
    cardFaceBg: Color,
    cardBorderDefault: Color,
    redSuitColor: Color,
    blackSuitColor: Color,
    selectedColor: Color,
    hintColor: Color,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit
) {
    val topCard = waste.lastOrNull()
    Box(modifier = Modifier.size(width, height)) {
        if (topCard == null) {
            EmptySlotBox(width, height, slotBg, slotBorder, slotLabelColor, "")
        } else {
            if (drawMode == DrawMode.DRAW_3 && waste.size >= 2) {
                CardFaceView(
                    card = waste[waste.size - 2],
                    width = width,
                    height = height,
                    selected = false,
                    highlighted = false,
                    cardFaceBg = cardFaceBg,
                    cardBorderDefault = cardBorderDefault,
                    redSuitColor = redSuitColor,
                    blackSuitColor = blackSuitColor,
                    selectedColor = selectedColor,
                    hintColor = hintColor,
                    modifier = Modifier.offset(x = (-4).dp),
                    onTap = null,
                    onDoubleTap = null
                )
            }
            CardFaceView(
                card = topCard,
                width = width,
                height = height,
                selected = selected,
                highlighted = highlighted,
                cardFaceBg = cardFaceBg,
                cardBorderDefault = cardBorderDefault,
                redSuitColor = redSuitColor,
                blackSuitColor = blackSuitColor,
                selectedColor = selectedColor,
                hintColor = hintColor,
                onTap = onTap,
                onDoubleTap = onDoubleTap
            )
        }
    }
}

@Composable
private fun FoundationSlotView(
    topCard: Card?,
    suitHint: Suit,
    selected: Boolean,
    highlighted: Boolean,
    width: Dp,
    height: Dp,
    slotBg: Color,
    slotBorder: Color,
    slotLabelColor: Color,
    cardFaceBg: Color,
    cardBorderDefault: Color,
    redSuitColor: Color,
    blackSuitColor: Color,
    selectedColor: Color,
    hintColor: Color,
    onClick: () -> Unit
) {
    if (topCard == null) {
        EmptySlotBox(
            width = width,
            height = height,
            slotBg = slotBg,
            slotBorder = if (highlighted) hintColor else slotBorder,
            labelColor = slotLabelColor,
            label = suitHint.symbol,
            modifier = Modifier.clickable(onClick = onClick)
        )
    } else {
        CardFaceView(
            card = topCard,
            width = width,
            height = height,
            selected = selected,
            highlighted = highlighted,
            cardFaceBg = cardFaceBg,
            cardBorderDefault = cardBorderDefault,
            redSuitColor = redSuitColor,
            blackSuitColor = blackSuitColor,
            selectedColor = selectedColor,
            hintColor = hintColor,
            onTap = onClick,
            onDoubleTap = null
        )
    }
}

@Composable
private fun TableauColumnView(
    column: List<TableauCard>,
    columnIndex: Int,
    selected: CardLocation?,
    hintFrom: CardLocation?,
    isTargetHint: Boolean,
    width: Dp,
    height: Dp,
    faceDownStep: Dp,
    faceUpStep: Dp,
    slotBg: Color,
    slotBorder: Color,
    slotLabelColor: Color,
    cardBackOuter: Color,
    cardBackInner: Color,
    cardFaceBg: Color,
    cardBorderDefault: Color,
    redSuitColor: Color,
    blackSuitColor: Color,
    selectedColor: Color,
    hintColor: Color,
    onEmptyTap: () -> Unit,
    onCardTap: (Int) -> Unit,
    onCardDoubleTap: (Int) -> Unit
) {
    if (column.isEmpty()) {
        EmptySlotBox(
            width = width,
            height = height,
            slotBg = slotBg,
            slotBorder = if (isTargetHint) hintColor else slotBorder,
            labelColor = slotLabelColor,
            label = "K",
            modifier = Modifier.clickable(onClick = onEmptyTap)
        )
        return
    }

    var totalHeight = height
    for (i in 0 until column.lastIndex) {
        totalHeight += if (column[i].faceUp) faceUpStep else faceDownStep
    }

    Box(modifier = Modifier.width(width).height(totalHeight)) {
        val density = LocalDensity.current.density
        val reducedMotion = rememberReducedMotion()
        var yOffset = 0.dp
        column.forEachIndexed { idx, entry ->
            val currentOffset = yOffset
            val loc = CardLocation.Tableau(columnIndex, idx)
            val isSelected = selected is CardLocation.Tableau &&
                selected.column == columnIndex &&
                idx >= selected.cardIndex
            val isHinted = (hintFrom == loc) || (isTargetHint && idx == column.lastIndex)

            key(entry.card) {
                val flipRotation by animateFloatAsState(
                    targetValue = if (entry.faceUp) 180f else 0f,
                    animationSpec = if (reducedMotion) {
                        snap()
                    } else {
                        tween(durationMillis = GameMotion.FlipDurationMs, easing = GameMotion.SettleEasing)
                    },
                    label = "tableauFlip"
                )
                val showFace = flipRotation > 90f

                Box(
                    modifier = Modifier
                        .offset(y = currentOffset)
                        .graphicsLayer {
                            rotationY = flipRotation
                            cameraDistance = 12f * density
                        }
                ) {
                    if (!showFace) {
                        CardBackView(
                            width = width,
                            height = height,
                            outerColor = cardBackOuter,
                            innerColor = cardBackInner
                        )
                    } else {
                        CardFaceView(
                            card = entry.card,
                            width = width,
                            height = height,
                            selected = isSelected,
                            highlighted = isHinted,
                            cardFaceBg = cardFaceBg,
                            cardBorderDefault = cardBorderDefault,
                            redSuitColor = redSuitColor,
                            blackSuitColor = blackSuitColor,
                            selectedColor = selectedColor,
                            hintColor = hintColor,
                            modifier = Modifier.graphicsLayer { rotationY = 180f },
                            onTap = { onCardTap(idx) },
                            onDoubleTap = { onCardDoubleTap(idx) }
                        )
                    }
                }
            }
            yOffset += if (entry.faceUp) faceUpStep else faceDownStep
        }
    }
}

@Composable
private fun EmptySlotBox(
    width: Dp,
    height: Dp,
    slotBg: Color,
    slotBorder: Color,
    labelColor: Color,
    label: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .size(width, height)
            .clip(shape)
            .background(slotBg)
            .border(1.5.dp, slotBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                color = labelColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun CardBackView(
    width: Dp,
    height: Dp,
    outerColor: Color,
    innerColor: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .size(width, height)
            .clip(shape)
            .background(outerColor)
            .border(1.dp, Color.White.copy(alpha = 0.7f), shape)
            .padding(3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(4.dp))
                .background(innerColor)
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CardFaceView(
    card: Card,
    width: Dp,
    height: Dp,
    selected: Boolean,
    highlighted: Boolean,
    cardFaceBg: Color,
    cardBorderDefault: Color,
    redSuitColor: Color,
    blackSuitColor: Color,
    selectedColor: Color,
    hintColor: Color,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)?,
    onDoubleTap: (() -> Unit)?
) {
    val shape = RoundedCornerShape(7.dp)
    val inkColor = if (card.isRed) redSuitColor else blackSuitColor
    val reducedMotion = rememberReducedMotion()
    val targetBorderColor = when {
        selected -> selectedColor
        highlighted -> hintColor
        else -> cardBorderDefault
    }
    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = GameMotion.QuickMs),
        label = "cardBorder"
    )
    val borderWidth = if (selected || highlighted) 2.5.dp else 1.dp
    val liftY by animateDpAsState(
        targetValue = if (selected) (-6).dp else 0.dp,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            spring(dampingRatio = 0.72f, stiffness = 460f)
        },
        label = "cardLift"
    )
    val cardScale by animateFloatAsState(
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = if (reducedMotion) snap() else GameMotion.PopSpring,
        label = "cardScale"
    )

    val clickModifier = if (onTap != null) {
        Modifier.combinedClickable(
            onClick = onTap,
            onDoubleClick = onDoubleTap
        )
    } else {
        Modifier
    }

    val rankFontSp = (width.value * 0.24f).coerceIn(11f, 20f).sp
    val cornerSuitSp = (width.value * 0.21f).coerceIn(10f, 18f).sp
    val centerSuitSp = (width.value * 0.44f).coerceIn(20f, 40f).sp
    Box(
        modifier = modifier
            .size(width, height)
            .graphicsLayer {
                translationY = liftY.toPx()
                scaleX = cardScale
                scaleY = cardScale
            }
            .winPulse(active = highlighted && !selected, minScale = 0.98f, maxScale = 1.04f)
            .clip(shape)
            .background(cardFaceBg)
            .border(borderWidth, borderColor, shape)
            .then(clickModifier)
            .padding(horizontal = 4.dp, vertical = 3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = card.rank.label,
                color = inkColor,
                fontSize = rankFontSp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = card.suit.symbol,
                color = inkColor,
                fontSize = cornerSuitSp
            )
        }
        Text(
            text = card.suit.symbol,
            color = inkColor,
            fontSize = centerSuitSp,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}
