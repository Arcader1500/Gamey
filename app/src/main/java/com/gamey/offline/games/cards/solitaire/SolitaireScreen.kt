package com.gamey.offline.games.cards.solitaire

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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamey.offline.core.engine.cards.Card
import com.gamey.offline.core.engine.cards.Suit
import com.gamey.offline.core.ui.GameHud
import com.gamey.offline.core.ui.HudStatPill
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

    val feltBg = Color(0xFF0E4A36)
    val slotBg = Color(0xFF093627)
    val slotBorder = Color(0xFF287559)
    val highlightGold = Color(0xFFFFD166)
    val hintCyan = Color(0xFF4AE3B5)

    fun syncState() {
        val next = engine.state()
        state = next
        if (next.isWon && !recordedWin) {
            recordedWin = true
            autoCompleting = false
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
                selected = null
                syncState()
            } else {
                selected = null
            }
            return
        }
        if (engine.move(currentSelection, location)) {
            selected = null
            syncState()
        } else {
            selected = when (location) {
                is CardLocation.Foundation -> if (state.foundations[location.index].isNotEmpty()) location else null
                CardLocation.Waste -> if (state.waste.isNotEmpty()) location else null
                is CardLocation.Tableau -> {
                    val col = state.tableau[location.column]
                    if (location.cardIndex in col.indices && col[location.cardIndex].faceUp) location else null
                }
                CardLocation.Stock -> null
            }
        }
    }

    fun handleDoubleTap(location: CardLocation) {
        hintMove = null
        selected = null
        if (engine.autoMoveFrom(location)) {
            syncState()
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
                actions = {
                    IconButton(onClick = { newDeal() }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "New Deal"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(feltBg)
                .padding(horizontal = 8.dp, vertical = 10.dp),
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
            ) {
                val gap = 5.dp
                val cardWidth = ((maxWidth - gap * 6) / 7).coerceAtMost(72.dp)
                val cardHeight = cardWidth * 1.42f
                val faceDownStep = (cardHeight * 0.16f).coerceIn(8.dp, 14.dp)
                val faceUpStep = (cardHeight * 0.28f).coerceIn(18.dp, 28.dp)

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
                            hintColor = hintCyan,
                            onClick = {
                                selected = null
                                hintMove = null
                                if (engine.drawFromStock()) {
                                    syncState()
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
                            selectedColor = highlightGold,
                            hintColor = hintCyan,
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

                        Spacer(modifier = Modifier.width(cardWidth))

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
                                selectedColor = highlightGold,
                                hintColor = hintCyan,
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
                                selectedColor = highlightGold,
                                hintColor = hintCyan,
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
                        selected = null
                        hintMove = null
                        if (engine.undo()) syncState()
                    },
                    enabled = state.canUndo && !autoCompleting,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Undo", maxLines = 1)
                }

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
            title = { Text("You Won!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Score: ${state.score}", style = MaterialTheme.typography.titleMedium)
                    Text("Moves: ${state.moves}")
                }
            },
            confirmButton = {
                Button(onClick = { newDeal() }) {
                    Text("New Deal")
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
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = Modifier
            .size(width, height)
            .clip(shape)
            .background(if (count > 0) Color(0xFF1D4E89) else slotBg)
            .border(
                width = if (highlighted) 2.5.dp else 1.5.dp,
                color = if (highlighted) hintColor else slotBorder,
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
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 9.sp
                    )
                }
            }
        } else {
            Text(
                text = if (exhausted) "✕" else "↻",
                color = if (exhausted) Color(0xFFFF6B81) else Color(0xFFB5E4D2),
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
    selectedColor: Color,
    hintColor: Color,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit
) {
    val topCard = waste.lastOrNull()
    Box(modifier = Modifier.size(width, height)) {
        if (topCard == null) {
            EmptySlotBox(width, height, slotBg, slotBorder, "")
        } else {
            if (drawMode == DrawMode.DRAW_3 && waste.size >= 2) {
                CardFaceView(
                    card = waste[waste.size - 2],
                    width = width,
                    height = height,
                    selected = false,
                    highlighted = false,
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
        var yOffset = 0.dp
        column.forEachIndexed { idx, entry ->
            val currentOffset = yOffset
            val loc = CardLocation.Tableau(columnIndex, idx)
            val isSelected = selected is CardLocation.Tableau &&
                selected.column == columnIndex &&
                idx >= selected.cardIndex
            val isHinted = (hintFrom == loc) || (isTargetHint && idx == column.lastIndex)

            if (!entry.faceUp) {
                CardBackView(
                    width = width,
                    height = height,
                    modifier = Modifier.offset(y = currentOffset)
                )
            } else {
                CardFaceView(
                    card = entry.card,
                    width = width,
                    height = height,
                    selected = isSelected,
                    highlighted = isHinted,
                    selectedColor = selectedColor,
                    hintColor = hintColor,
                    modifier = Modifier.offset(y = currentOffset),
                    onTap = { onCardTap(idx) },
                    onDoubleTap = { onCardDoubleTap(idx) }
                )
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
                color = Color.White.copy(alpha = 0.35f),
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
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .size(width, height)
            .clip(shape)
            .background(Color(0xFF1D4E89))
            .border(1.dp, Color.White.copy(alpha = 0.7f), shape)
            .padding(3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF153A67))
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
    selectedColor: Color,
    hintColor: Color,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)?,
    onDoubleTap: (() -> Unit)?
) {
    val shape = RoundedCornerShape(7.dp)
    val inkColor = if (card.isRed) Color(0xFFD32F2F) else Color(0xFF141B2D)
    val borderColor = when {
        selected -> selectedColor
        highlighted -> hintColor
        else -> Color(0xFFCBD5E1)
    }
    val borderWidth = if (selected || highlighted) 2.5.dp else 1.dp

    val clickModifier = if (onTap != null) {
        Modifier.combinedClickable(
            onClick = onTap,
            onDoubleClick = onDoubleTap
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(width, height)
            .clip(shape)
            .background(Color(0xFFFDFDFD))
            .border(borderWidth, borderColor, shape)
            .then(clickModifier)
            .padding(horizontal = 3.dp, vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = card.rank.label,
                color = inkColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = card.suit.symbol,
                color = inkColor,
                fontSize = 10.sp
            )
        }
        Text(
            text = card.suit.symbol,
            color = inkColor,
            fontSize = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}
