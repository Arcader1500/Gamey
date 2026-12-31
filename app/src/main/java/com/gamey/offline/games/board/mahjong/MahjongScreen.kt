package com.gamey.offline.games.board.mahjong

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
import com.gamey.offline.core.ui.shakeOffset
import com.gamey.offline.core.ui.winPulse
import com.gamey.offline.registry.DifficultyTier
import kotlin.math.roundToInt

private const val TILE_ASPECT = 1.24f // height / width for classic mahjong tile silhouette

@Composable
fun MahjongScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val palette = LocalGamePalette.current
    val haptics = LocalGameHaptics.current
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current

    var state by remember(difficulty) { mutableStateOf(MahjongRules.generate(difficulty)) }
    var resultRecorded by remember(difficulty) { mutableStateOf(false) }
    var blockedTileId by remember { mutableStateOf<Int?>(null) }
    var blockedSeq by remember { mutableIntStateOf(0) }
    var burstParticles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var boardContainerSize by remember { mutableStateOf(IntSize.Zero) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val freeIds = remember(state) { state.freeTileIds() }
    val availablePairs = remember(state) { state.availablePairsCount }
    val hintSet = remember(state.hintPair) {
        state.hintPair?.let { setOf(it.first, it.second) } ?: emptySet()
    }

    val boardBounds = remember(state.tiles) {
        val maxX = state.tiles.maxOf { it.pos.x + 2 }
        val maxY = state.tiles.maxOf { it.pos.y + 2 }
        val maxZ = state.tiles.maxOf { it.pos.z }
        Triple(maxX, maxY, maxZ)
    }

    LaunchedEffect(state.isWon) {
        if (state.isWon && !resultRecorded) {
            resultRecorded = true
            haptics.winComplete()
            if (!reducedMotion && boardContainerSize.width > 0) {
                burstParticles = createParticleBurst(
                    originX = boardContainerSize.width / 2f,
                    originY = boardContainerSize.height / 2f,
                    colors = listOf(
                        palette.accentAmber,
                        palette.accentTeal,
                        palette.accentCoral,
                        palette.accentSage
                    ),
                    count = 26,
                    speedMin = 120f,
                    speedMax = 340f
                )
            }
            onScoreRecorded(state.finalScore(), true)
        }
    }

    fun restart() {
        state = MahjongRules.generate(difficulty)
        resultRecorded = false
        blockedTileId = null
        blockedSeq = 0
        burstParticles = emptyList()
        statusMessage = null
    }

    fun emitTileBurst(originX: Float, originY: Float, color: Color) {
        if (reducedMotion) return
        val newParticles = createParticleBurst(
            originX = originX,
            originY = originY,
            colors = listOf(color, palette.accentAmber, palette.neutralPieceLight),
            count = 12,
            speedMin = 70f,
            speedMax = 210f,
            lifetimeMs = 440L
        )
        burstParticles = burstParticles + newParticles
    }

    fun handleTileTap(
        tile: MahjongTile,
        centerX: Float,
        centerY: Float
    ) {
        val result = state.tapTile(tile.id)
        state = result.state
        when (result.outcome) {
            TapOutcome.BLOCKED -> {
                blockedTileId = tile.id
                blockedSeq++
                statusMessage = "Tile is locked"
                haptics.invalidAction()
            }
            TapOutcome.SELECTED, TapOutcome.SWITCHED_SELECTION -> {
                statusMessage = null
                haptics.moveSnap()
            }
            TapOutcome.DESELECTED -> {
                statusMessage = null
            }
            TapOutcome.MATCHED -> {
                haptics.moveSnap()
                val pairColor = suitColor(tile.face.suit, palette)
                emitTileBurst(centerX, centerY, pairColor)
                statusMessage = when {
                    result.state.isWon -> "Board cleared!"
                    result.state.isStuck -> "No pairs left — tap Shuffle!"
                    result.state.streak >= 3 -> "${result.state.streak}× Combo!"
                    else -> null
                }
            }
            TapOutcome.IGNORED -> {}
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = MahjongGame.title,
            difficulty = difficulty,
            subtitle = "${difficulty.displayName} • ${state.tiles.size} tiles",
            onExit = onExit,
            onUndo = {
                state = state.undo()
                statusMessage = null
                haptics.moveSnap()
            },
            undoEnabled = state.canUndo && !state.isWon,
            rulesSummary = MahjongGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = "Tiles", value = state.remainingCount.toString())
            HudStatPill(label = "Pairs", value = availablePairs.toString())
            HudStatPill(label = "Moves", value = state.moves.toString())
            HudStatPill(label = "Score", value = state.score.toString())
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
            contentAlignment = Alignment.Center
        ) {
            val message = statusMessage ?: if (state.isStuck) "No pairs left — tap Shuffle!" else ""
            if (message.isNotEmpty()) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (state.isStuck || blockedTileId != null && message == "Tile is locked") {
                        palette.accentCoral
                    } else {
                        palette.accentAmber
                    }
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .onSizeChanged { boardContainerSize = it },
            contentAlignment = Alignment.Center
        ) {
            val (boardUnitsX, boardUnitsY, maxZ) = boardBounds
            val halfCols = boardUnitsX.toFloat() / 2f
            val halfRows = boardUnitsY.toFloat() / 2f

            // Reserve slight breathing room for 3D layer offset & bottom bevel thickness
            val bevelReserveDp = 6.dp
            val layerOffsetFactor = 0.085f
            val effectiveWidth = (maxWidth - bevelReserveDp * 2).coerceAtLeast(120.dp)
            val effectiveHeight = (maxHeight - bevelReserveDp * 2).coerceAtLeast(120.dp)

            val maxTileWidthByW = effectiveWidth / (halfCols + maxZ * layerOffsetFactor + 0.15f)
            val maxTileWidthByH =
                effectiveHeight / ((halfRows + maxZ * layerOffsetFactor + 0.15f) * TILE_ASPECT)
            val tileWidth: Dp = minOf(maxTileWidthByW, maxTileWidthByH).coerceAtMost(58.dp)
            val tileHeight: Dp = tileWidth * TILE_ASPECT
            val tileThickness: Dp = (tileWidth * 0.11f).coerceIn(3.dp, 6.dp)
            val layerStepX: Dp = tileWidth * layerOffsetFactor
            val layerStepY: Dp = tileHeight * layerOffsetFactor

            val totalBoardWidth = tileWidth * halfCols + layerStepX * maxZ + tileThickness
            val totalBoardHeight = tileHeight * halfRows + layerStepY * maxZ + tileThickness

            val tileWidthPx = with(density) { tileWidth.toPx() }
            val tileHeightPx = with(density) { tileHeight.toPx() }
            val stepXPx = with(density) { layerStepX.toPx() }
            val stepYPx = with(density) { layerStepY.toPx() }
            val originOffsetX = (boardContainerSize.width - with(density) { totalBoardWidth.toPx() }) / 2f
            val originOffsetY = (boardContainerSize.height - with(density) { totalBoardHeight.toPx() }) / 2f

            // Felt-inspired subtle table surface behind the tile stack
            Box(
                modifier = Modifier
                    .width(totalBoardWidth + 16.dp)
                    .height(totalBoardHeight + 16.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.accentSage.copy(alpha = 0.14f),
                                palette.accentTeal.copy(alpha = 0.10f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = palette.accentSage.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(18.dp)
                    )
            )

            Box(
                modifier = Modifier.size(totalBoardWidth, totalBoardHeight)
            ) {
                val sortedTiles = remember(state.tiles) {
                    state.tiles.sortedWith(compareBy({ it.pos.z }, { it.pos.y }, { it.pos.x }))
                }
                for (tile in sortedTiles) {
                    if (tile.removed) continue
                    val isFree = tile.id in freeIds
                    val isSelected = state.selectedTileId == tile.id
                    val isHinted = tile.id in hintSet
                    val shakeTrigger = if (blockedTileId == tile.id) blockedSeq else 0

                    val posX = tileWidth * (tile.pos.x / 2f) + layerStepX * (maxZ - tile.pos.z)
                    val posY = tileHeight * (tile.pos.y / 2f) + layerStepY * (maxZ - tile.pos.z)
                    val zOrder = tile.pos.z * 100f + tile.pos.y * 2f + tile.pos.x * 0.5f +
                        if (isSelected) 50f else 0f

                    val centerXPx = originOffsetX +
                        (tile.pos.x / 2f + 0.5f) * tileWidthPx +
                        (maxZ - tile.pos.z) * stepXPx
                    val centerYPx = originOffsetY +
                        (tile.pos.y / 2f + 0.5f) * tileHeightPx +
                        (maxZ - tile.pos.z) * stepYPx

                    MahjongTileView(
                        tile = tile,
                        tileWidth = tileWidth,
                        tileHeight = tileHeight,
                        thickness = tileThickness,
                        palette = palette,
                        isFree = isFree,
                        isSelected = isSelected,
                        isHinted = isHinted,
                        shakeTrigger = shakeTrigger,
                        reducedMotion = reducedMotion,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = with(density) { posX.toPx() }.roundToInt(),
                                    y = with(density) { posY.toPx() }.roundToInt()
                                )
                            }
                            .zIndex(zOrder),
                        onClick = { handleTileTap(tile, centerXPx, centerYPx) }
                    )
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

        // Bottom controls: Hint & Shuffle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            OutlinedButton(
                onClick = {
                    state = state.withHint()
                    statusMessage = if (state.hintPair != null) "Matching pair highlighted" else "No pairs left"
                    haptics.moveSnap()
                },
                enabled = !state.isWon && availablePairs > 0,
                shape = PillShape,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Hint")
            }

            OutlinedButton(
                onClick = {
                    state = state.shuffleRemaining()
                    statusMessage = "Remaining tiles shuffled"
                    haptics.moveSnap()
                },
                enabled = !state.isWon && state.remainingCount >= 2,
                shape = PillShape,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Shuffle")
            }
        }
    }

    if (state.isWon) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Board Cleared!") },
            text = {
                Text(
                    "Cleared ${state.tiles.size} tiles in ${state.moves} moves • Score: ${state.finalScore()}"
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

@Composable
private fun MahjongTileView(
    tile: MahjongTile,
    tileWidth: Dp,
    tileHeight: Dp,
    thickness: Dp,
    palette: GamePalette,
    isFree: Boolean,
    isSelected: Boolean,
    isHinted: Boolean,
    shakeTrigger: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val corner = (tileWidth * 0.14f).coerceIn(4.dp, 8.dp)
    val shape = RoundedCornerShape(corner)
    val accentColor = suitColor(tile.face.suit, palette)

    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected && !reducedMotion) 1.07f else 1f,
        animationSpec = GameMotion.PopSpring,
        label = "mahjongSelectScale"
    )
    val lockedDimAlpha by animateFloatAsState(
        targetValue = if (isFree) 0f else 0.34f,
        animationSpec = tween(durationMillis = GameMotion.QuickMs),
        label = "mahjongLockedDim"
    )

    val faceBackground = when {
        isSelected -> Color(0xFFFFF8DC)
        isHinted -> Color(0xFFEAF7F5)
        else -> Color(0xFFFDFBF4)
    }
    val sideColor = when {
        isSelected -> palette.accentAmber.copy(alpha = 0.85f)
        isHinted -> palette.accentTeal.copy(alpha = 0.85f)
        isFree -> Color(0xFF2B6E5C)
        else -> Color(0xFF1F3C35)
    }
    val borderColor = when {
        isSelected -> palette.accentAmber
        isHinted -> palette.accentTeal
        isFree -> Color(0xFFD5CCB5)
        else -> Color(0xFF9EA5A0)
    }
    val borderWidth = if (isSelected || isHinted) 2.2.dp else 1.dp

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(width = tileWidth + thickness, height = tileHeight + thickness)
            .shakeOffset(trigger = shakeTrigger, amplitudeDp = 4.5f, durationMs = 220)
            .winPulse(active = isHinted, minScale = 0.96f, maxScale = 1.06f)
            .graphicsLayer {
                scaleX = selectionScale
                scaleY = selectionScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        // 3D stacked base / bevel shadow on bottom-right edge
        Box(
            modifier = Modifier
                .offset(x = thickness, y = thickness)
                .size(width = tileWidth, height = tileHeight)
                .clip(shape)
                .background(sideColor)
        )

        // Ivory tile face
        Box(
            modifier = Modifier
                .size(width = tileWidth, height = tileHeight)
                .clip(shape)
                .background(faceBackground)
                .border(width = borderWidth, color = borderColor, shape = shape),
            contentAlignment = Alignment.Center
        ) {
            TileFaceContent(
                face = tile.face,
                accentColor = accentColor,
                tileWidth = tileWidth,
                tileHeight = tileHeight
            )

            // Dimmed overlay on locked tiles so free tiles pop clearly
            if (lockedDimAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0F172A).copy(alpha = lockedDimAlpha))
                )
            }
        }
    }
}

@Composable
private fun TileFaceContent(
    face: TileFace,
    accentColor: Color,
    tileWidth: Dp,
    tileHeight: Dp
) {
    val mainFontSize = (tileWidth.value * 0.44f).coerceIn(11f, 24f).sp
    val badgeFontSize = (tileWidth.value * 0.19f).coerceIn(6.5f, 10.5f).sp
    val iconCorner = (tileWidth * 0.08f).coerceIn(2.dp, 4.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Small top color/category bar for instant colorblind-safe scanning
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .height((tileHeight * 0.07f).coerceIn(2.dp, 4.dp))
                .clip(RoundedCornerShape(iconCorner))
                .background(accentColor.copy(alpha = 0.85f))
        )

        // Center crisp symbol
        Text(
            text = when (face.suit) {
                TileSuit.BAMBOO -> "竹"
                TileSuit.CIRCLE -> "●"
                else -> face.symbol
            },
            color = accentColor,
            fontSize = if (face.suit == TileSuit.BAMBOO || face.suit == TileSuit.CIRCLE) {
                (mainFontSize.value * 0.72f).sp
            } else {
                mainFontSize
            },
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            lineHeight = mainFontSize,
            maxLines = 1
        )

        // Crisp rank/label badge at bottom
        val bottomLabel = when (face.suit) {
            TileSuit.BAMBOO -> "${face.rank}B"
            TileSuit.CIRCLE -> "${face.rank}●"
            TileSuit.CHARACTER -> "${face.rank}W"
            else -> face.subLabel
        }
        Text(
            text = bottomLabel,
            color = accentColor.copy(alpha = 0.92f),
            fontSize = badgeFontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

private fun suitColor(suit: TileSuit, palette: GamePalette): Color = when (suit) {
    TileSuit.BAMBOO -> Color(0xFF1F7A4D)    // Deep emerald green
    TileSuit.CIRCLE -> Color(0xFF1D63B8)    // Strong royal blue
    TileSuit.CHARACTER -> Color(0xFFB83227) // Crimson red
    TileSuit.WIND -> Color(0xFF334155)      // Slate charcoal
    TileSuit.DRAGON -> Color(0xFF6E49A6)    // Rich violet
    TileSuit.FLOWER -> Color(0xFFC25E00)    // Warm amber/orange
    TileSuit.SEASON -> Color(0xFF007B72)    // Deep teal
}
