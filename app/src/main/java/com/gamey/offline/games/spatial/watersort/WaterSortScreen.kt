package com.gamey.offline.games.spatial.watersort

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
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
import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val TubeWidth = 52.dp
private val TubeHeight = 140.dp
private val TubeTopCorner = 8.dp
private val TubeBottomCorner = 24.dp
private val TubeInnerInset = 3.dp
private val CheckIconAreaHeight = 20.dp

private data class PourAnimation(
    val id: Long,
    val from: Int,
    val to: Int,
    val colorId: Int,
    val count: Int,
    val preTubes: List<List<Int>>,
    val startRect: Rect,
    val endRect: Rect,
    val pourRight: Boolean
)

@Composable
fun WaterSortScreen(
    difficulty: DifficultyTier,
    onExit: () -> Unit,
    onScoreRecorded: (score: Long, won: Boolean) -> Unit
) {
    val haptics = LocalGameHaptics.current
    val palette = LocalGamePalette.current
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current

    val engine = remember(difficulty) { WaterSortEngine(difficulty) }
    var version by remember { mutableIntStateOf(0) }
    var selectedTube by remember { mutableStateOf<Int?>(null) }
    var resultRecorded by remember { mutableStateOf(false) }
    var showWinDialog by remember { mutableStateOf(false) }

    var containerOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val tubeRects = remember { mutableStateMapOf<Int, Rect>() }

    var activePour by remember { mutableStateOf<PourAnimation?>(null) }
    val pourProgress = remember { Animatable(0f) }
    var pourIdCounter by remember { mutableIntStateOf(0) }

    var shakeTubeIndex by remember { mutableStateOf<Int?>(null) }
    var shakeTrigger by remember { mutableIntStateOf(0) }

    var settlingTubeIndex by remember { mutableStateOf<Int?>(null) }
    var settlingToken by remember { mutableIntStateOf(0) }

    var particles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var completeBurstTube by remember { mutableStateOf<Int?>(null) }
    var completeBurstToken by remember { mutableIntStateOf(0) }

    val tubes = remember(version) { engine.getTubes() }
    val solved = remember(version) { engine.isSolved }

    LaunchedEffect(solved, activePour) {
        if (solved && activePour == null && !resultRecorded) {
            if (!reducedMotion) {
                delay(240L)
            }
            if (engine.isSolved && !resultRecorded) {
                resultRecorded = true
                haptics.winComplete()
                onScoreRecorded(engine.calculateScore(), true)
                showWinDialog = true
            }
        }
    }

    LaunchedEffect(settlingToken) {
        if (settlingToken == 0) return@LaunchedEffect
        delay(520L)
        settlingTubeIndex = null
    }

    fun emitSplash(origin: Offset, color: Color) {
        if (reducedMotion) return
        val burst = createParticleBurst(
            originX = origin.x,
            originY = origin.y,
            colors = listOf(color, color.copy(alpha = 0.78f), Color.White.copy(alpha = 0.85f)),
            count = 10,
            speedMin = 55f,
            speedMax = 165f,
            radiusMin = 2.5f,
            radiusMax = 5f,
            gravity = 460f,
            lifetimeMs = 360L
        )
        particles = particles + burst
    }

    fun emitCompletionPuff(tubeIndex: Int, colorId: Int) {
        completeBurstTube = tubeIndex
        completeBurstToken++
        if (reducedMotion) return
        val rect = tubeRects[tubeIndex] ?: return
        val baseColor = waterSortColor(colorId, palette)
        val burst = createParticleBurst(
            originX = rect.center.x,
            originY = rect.top + 8f,
            colors = listOf(palette.accentSage, baseColor, Color.White.copy(alpha = 0.9f)),
            count = 16,
            speedMin = 70f,
            speedMax = 210f,
            radiusMin = 3f,
            radiusMax = 6.5f,
            gravity = 320f,
            lifetimeMs = 540L
        )
        particles = particles + burst
    }

    LaunchedEffect(activePour?.id) {
        val pour = activePour ?: return@LaunchedEffect
        pourProgress.snapTo(0f)
        var splashFired = false

        val jobDuration = GameMotion.PourDurationMs
        val targetColor = waterSortColor(pour.colorId, palette)
        val tubeInnerTopPx = with(density) { TubeInnerInset.toPx() }
        val usableHeightPx = pour.endRect.height - tubeInnerTopPx * 2f
        val dstBeforeCount = pour.preTubes[pour.to].size
        val surfaceY = pour.endRect.bottom - tubeInnerTopPx -
            usableHeightPx * (dstBeforeCount.toFloat() / engine.capacity.coerceAtLeast(1))
        val splashOrigin = Offset(pour.endRect.center.x, surfaceY.coerceIn(pour.endRect.top, pour.endRect.bottom))

        val startTimeNanos = withFrameNanos { it }
        val totalNanos = jobDuration * 1_000_000L

        while (true) {
            val now = withFrameNanos { it }
            val t = ((now - startTimeNanos).toFloat() / totalNanos.toFloat()).coerceIn(0f, 1f)
            pourProgress.snapTo(t)
            if (!splashFired && t >= 0.27f) {
                splashFired = true
                emitSplash(splashOrigin, targetColor)
            }
            if (t >= 1f) break
        }

        val poured = engine.pour(pour.from, pour.to)
        activePour = null
        if (poured > 0) {
            haptics.moveSnap()
            version++
            settlingTubeIndex = pour.to
            settlingToken++
            if (engine.isTubeComplete(pour.to)) {
                emitCompletionPuff(pour.to, pour.colorId)
            }
        }
    }

    fun triggerInvalidShake(index: Int) {
        shakeTubeIndex = index
        shakeTrigger++
        haptics.invalidAction()
    }

    fun restart() {
        engine.reset()
        selectedTube = null
        activePour = null
        resultRecorded = false
        showWinDialog = false
        particles = emptyList()
        settlingTubeIndex = null
        completeBurstTube = null
        shakeTubeIndex = null
        version++
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GameHud(
            title = WaterSortGame.title,
            difficulty = difficulty,
            subtitle = "${engine.config.colorCount} colors",
            onExit = onExit,
            onUndo = {
                if (activePour != null) {
                    activePour = null
                }
                if (engine.undo()) {
                    selectedTube = null
                    showWinDialog = false
                    resultRecorded = false
                    particles = emptyList()
                    haptics.moveSnap()
                    version++
                }
            },
            undoEnabled = engine.canUndo && !solved && activePour == null,
            rulesSummary = WaterSortGame.rulesSummary,
            onRestart = ::restart
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            HudStatPill(label = "Moves", value = engine.moves.toString())
            val doneCount = tubes.indices.count { engine.isTubeComplete(it) }
            HudStatPill(label = "Sorted", value = "$doneCount/${engine.config.colorCount}")
        }

        val rows = remember(tubes.size) {
            val perRow = if (tubes.size <= 6) 3 else if (tubes.size <= 8) 4 else 5
            tubes.indices.toList().chunked(perRow)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    containerOriginInRoot = coords.positionInRoot()
                }
        ) {
            CompositionLocalProvider(LocalTubeContainerOrigin provides containerOriginInRoot) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                for (rowIndices in rows) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        for (idx in rowIndices) {
                            val currentPour = activePour
                            val isPourSource = currentPour?.from == idx
                            val isPourTarget = currentPour?.to == idx
                            val p = pourProgress.value
                            val drainFraction = if (isPourSource) {
                                computePourFlowProgress(p)
                            } else {
                                0f
                            }
                            val fillFraction = if (isPourTarget) {
                                computePourFlowProgress(p)
                            } else {
                                0f
                            }
                            val displayLayers = if (currentPour != null && (isPourSource || isPourTarget)) {
                                currentPour.preTubes[idx]
                            } else {
                                tubes[idx]
                            }

                            val isSelected = selectedTube == idx && currentPour == null
                            val isComplete = engine.isTubeComplete(idx) && !(currentPour != null && isPourTarget)
                            val waveIntensity = when {
                                isPourTarget && p in 0.20f..0.95f -> {
                                    val decay = ((1f - p) / 0.75f).coerceIn(0.25f, 1f)
                                    1.0f * decay
                                }
                                settlingTubeIndex == idx -> 0.55f
                                isSelected -> 0.35f
                                else -> 0f
                            }

                            TubeView(
                                layers = displayLayers,
                                capacity = engine.capacity,
                                selected = isSelected,
                                complete = isComplete,
                                completeBounceToken = if (completeBurstTube == idx) completeBurstToken else 0,
                                palette = palette,
                                hidden = isPourSource,
                                shakeTrigger = if (shakeTubeIndex == idx) shakeTrigger else 0,
                                waveIntensity = waveIntensity,
                                fillColorId = if (isPourTarget) currentPour?.colorId else null,
                                fillCount = if (isPourTarget) currentPour?.count ?: 0 else 0,
                                fillFraction = fillFraction,
                                drainCount = if (isPourSource) currentPour?.count ?: 0 else 0,
                                drainFraction = drainFraction,
                                onBodyBoundsChanged = { rect ->
                                    tubeRects[idx] = rect
                                },
                                onClick = {
                                    if (solved) return@TubeView
                                    if (activePour != null) {
                                        return@TubeView
                                    }
                                    val current = selectedTube
                                    when {
                                        current == null -> {
                                            if (tubes[idx].isNotEmpty()) {
                                                selectedTube = idx
                                                haptics.moveSnap()
                                            } else {
                                                triggerInvalidShake(idx)
                                            }
                                        }
                                        current == idx -> {
                                            selectedTube = null
                                            haptics.moveSnap()
                                        }
                                        engine.canPour(current, idx) -> {
                                            val preTubes = tubes.map { it.toList() }
                                            val src = preTubes[current]
                                            val dst = preTubes[idx]
                                            val colorId = src.last()
                                            var count = 0
                                            var k = src.lastIndex
                                            while (k >= 0 && src[k] == colorId && dst.size + count < engine.capacity) {
                                                count++
                                                k--
                                            }
                                            val fromRect = tubeRects[current]
                                            val toRect = tubeRects[idx]
                                            selectedTube = null
                                            if (reducedMotion || fromRect == null || toRect == null) {
                                                val poured = engine.pour(current, idx)
                                                if (poured > 0) {
                                                    haptics.moveSnap()
                                                    version++
                                                    if (engine.isTubeComplete(idx)) {
                                                        emitCompletionPuff(idx, colorId)
                                                    }
                                                }
                                            } else {
                                                pourIdCounter++
                                                activePour = PourAnimation(
                                                    id = pourIdCounter.toLong(),
                                                    from = current,
                                                    to = idx,
                                                    colorId = colorId,
                                                    count = count,
                                                    preTubes = preTubes,
                                                    startRect = fromRect,
                                                    endRect = toRect,
                                                    pourRight = toRect.center.x >= fromRect.center.x
                                                )
                                            }
                                        }
                                        else -> {
                                            triggerInvalidShake(idx)
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
            }

            // Pouring liquid stream & flying tilted source tube overlay
            val pour = activePour
            if (pour != null) {
                val p = pourProgress.value
                val moveFactor = computeTubeMoveFactor(p)
                val maxAngle = if (pour.pourRight) 64f else -64f
                val angleDeg = maxAngle * moveFactor
                val angleRad = Math.toRadians(angleDeg.toDouble())

                val w = pour.startRect.width
                val h = pour.startRect.height
                val pivotLocal = Offset(w * 0.5f, h * 0.1f)
                val mouthLocal = if (pour.pourRight) {
                    Offset(w * 0.88f, h * 0.04f)
                } else {
                    Offset(w * 0.12f, h * 0.04f)
                }
                val relMouth = mouthLocal - pivotLocal
                val maxRad = Math.toRadians(maxAngle.toDouble())
                val rotMaxMouth = Offset(
                    (relMouth.x * cos(maxRad) - relMouth.y * sin(maxRad)).toFloat(),
                    (relMouth.x * sin(maxRad) + relMouth.y * cos(maxRad)).toFloat()
                )
                val desiredMouth = Offset(
                    pour.endRect.center.x + if (pour.pourRight) -w * 0.20f else w * 0.20f,
                    pour.endRect.top - h * 0.14f
                )
                val targetTranslation = desiredMouth - (pour.startRect.topLeft + pivotLocal + rotMaxMouth)

                val arcLift = with(density) { 26.dp.toPx() } * sin(moveFactor * PI).toFloat()
                val tx = targetTranslation.x * moveFactor
                val ty = targetTranslation.y * moveFactor - arcLift

                val rotLiveMouth = Offset(
                    (relMouth.x * cos(angleRad) - relMouth.y * sin(angleRad)).toFloat(),
                    (relMouth.x * sin(angleRad) + relMouth.y * cos(angleRad)).toFloat()
                )
                val liveMouth = pour.startRect.topLeft + Offset(tx, ty) + pivotLocal + rotLiveMouth

                val flow = computePourFlowProgress(p)
                val streamVisibility = computeStreamVisibility(p)
                val insetPx = with(density) { TubeInnerInset.toPx() }
                val usableH = pour.endRect.height - insetPx * 2f
                val targetFillUnits = pour.preTubes[pour.to].size + pour.count * flow
                val targetSurfaceY = pour.endRect.bottom - insetPx -
                    usableH * (targetFillUnits / engine.capacity.coerceAtLeast(1))
                val targetSurfaceX = pour.endRect.center.x

                val streamColor = waterSortColor(pour.colorId, palette)
                if (streamVisibility > 0.01f) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(5f)
                    ) {
                        val ctrlX = liveMouth.x + (targetSurfaceX - liveMouth.x) * 0.15f
                        val ctrlY = liveMouth.y + (targetSurfaceY - liveMouth.y) * 0.35f
                        val streamPath = Path().apply {
                            moveTo(liveMouth.x, liveMouth.y)
                            quadraticTo(ctrlX, ctrlY, targetSurfaceX, targetSurfaceY)
                        }
                        val strokeWidth = with(density) { 8.dp.toPx() } * streamVisibility
                        drawPath(
                            path = streamPath,
                            color = streamColor,
                            style = Stroke(
                                width = strokeWidth,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                        drawPath(
                            path = streamPath,
                            color = Color.White.copy(alpha = 0.28f * streamVisibility),
                            style = Stroke(
                                width = (strokeWidth * 0.30f).coerceAtLeast(1.5f),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (pour.startRect.left + tx).roundToInt(),
                                (pour.startRect.top + ty).roundToInt()
                            )
                        }
                        .zIndex(10f)
                        .graphicsLayer {
                            rotationZ = angleDeg
                            transformOrigin = TransformOrigin(0.5f, 0.1f)
                        }
                ) {
                    TubeBody(
                        layers = pour.preTubes[pour.from],
                        capacity = engine.capacity,
                        selected = true,
                        complete = false,
                        palette = palette,
                        waveIntensity = 0.9f,
                        fillColorId = null,
                        fillCount = 0,
                        fillFraction = 0f,
                        drainCount = pour.count,
                        drainFraction = flow
                    )
                }
            }

            ParticleBurstOverlay(
                particles = particles,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(15f),
                onAllExpired = { particles = emptyList() }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            FilledTonalButton(
                onClick = {
                    if (activePour != null) return@FilledTonalButton
                    if (engine.addExtraTube()) {
                        selectedTube = null
                        haptics.moveSnap()
                        version++
                    }
                },
                enabled = !engine.extraTubeAdded && !solved && activePour == null,
                shape = PillShape
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (engine.extraTubeAdded) "Extra Tube Used" else "Add Empty Tube")
            }
        }
    }

    if (showWinDialog && solved) {
        AlertDialog(
            onDismissRequest = {},
            shape = GameDialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("All Tubes Sorted!") },
            text = {
                Text("Solved in ${engine.moves} moves • Score: ${engine.calculateScore()}")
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

private fun computeTubeMoveFactor(p: Float): Float = when {
    p < 0.22f -> FastOutSlowInEasing.transform((p / 0.22f).coerceIn(0f, 1f))
    p <= 0.78f -> 1f
    else -> 1f - FastOutSlowInEasing.transform(((p - 0.78f) / 0.22f).coerceIn(0f, 1f))
}

private fun computePourFlowProgress(p: Float): Float {
    val raw = ((p - 0.22f) / 0.54f).coerceIn(0f, 1f)
    return FastOutSlowInEasing.transform(raw)
}

private fun computeStreamVisibility(p: Float): Float = when {
    p < 0.20f -> 0f
    p < 0.27f -> ((p - 0.20f) / 0.07f).coerceIn(0f, 1f)
    p < 0.71f -> 1f
    p < 0.78f -> 1f - ((p - 0.71f) / 0.07f).coerceIn(0f, 1f)
    else -> 0f
}

@Composable
private fun TubeView(
    layers: List<Int>,
    capacity: Int,
    selected: Boolean,
    complete: Boolean,
    completeBounceToken: Int,
    palette: GamePalette,
    hidden: Boolean,
    shakeTrigger: Int,
    waveIntensity: Float,
    fillColorId: Int?,
    fillCount: Int,
    fillFraction: Float,
    drainCount: Int,
    drainFraction: Float,
    onBodyBoundsChanged: (Rect) -> Unit,
    onClick: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val parentContainerTracker = LocalTubeContainerOrigin.current

    val liftDp by animateDpAsState(
        targetValue = if (selected && !reducedMotion) (-14).dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f),
        label = "tubeLift"
    )
    val selectedScale by animateFloatAsState(
        targetValue = if (selected && !reducedMotion) 1.05f else 1f,
        animationSpec = GameMotion.SlideSpring,
        label = "tubeScale"
    )
    val completeBounce = remember { Animatable(1f) }
    LaunchedEffect(completeBounceToken) {
        if (completeBounceToken == 0 || reducedMotion) return@LaunchedEffect
        completeBounce.snapTo(1f)
        completeBounce.animateTo(1.10f, animationSpec = tween(110, easing = FastOutSlowInEasing))
        completeBounce.animateTo(1f, animationSpec = GameMotion.BounceSpring)
    }

    val checkScale by animateFloatAsState(
        targetValue = if (complete) 1f else 0f,
        animationSpec = GameMotion.PopSpring,
        label = "checkPop"
    )

    val interactionSource = remember { MutableInteractionSource() }

    val density = LocalDensity.current
    val checkHeightPx = with(density) { CheckIconAreaHeight.toPx() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .onGloballyPositioned { coords ->
                // Measure resting slot before graphicsLayer lift/shake transforms
                val topLeft = coords.positionInRoot() - parentContainerTracker
                val bodyTopLeft = Offset(topLeft.x, topLeft.y + checkHeightPx)
                val bodySize = Size(
                    with(density) { TubeWidth.toPx() },
                    with(density) { TubeHeight.toPx() }
                )
                onBodyBoundsChanged(Rect(bodyTopLeft, bodySize))
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .shakeOffset(trigger = shakeTrigger)
            .graphicsLayer {
                translationY = liftDp.toPx()
                val s = selectedScale * completeBounce.value
                scaleX = s
                scaleY = s
                alpha = if (hidden) 0f else 1f
            }
    ) {
        Box(
            modifier = Modifier.height(CheckIconAreaHeight),
            contentAlignment = Alignment.Center
        ) {
            if (complete || checkScale > 0.01f) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Complete",
                    tint = palette.accentSage,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer {
                            scaleX = checkScale
                            scaleY = checkScale
                            alpha = checkScale.coerceIn(0f, 1f)
                        }
                )
            }
        }

        Box(
            modifier = Modifier
                .width(TubeWidth)
                .height(TubeHeight)
        ) {
            TubeBody(
                layers = layers,
                capacity = capacity,
                selected = selected,
                complete = complete,
                palette = palette,
                waveIntensity = waveIntensity,
                fillColorId = fillColorId,
                fillCount = fillCount,
                fillFraction = fillFraction,
                drainCount = drainCount,
                drainFraction = drainFraction
            )
        }
    }
}

private val LocalTubeContainerOrigin = androidx.compose.runtime.compositionLocalOf { Offset.Zero }

@Composable
private fun TubeBody(
    layers: List<Int>,
    capacity: Int,
    selected: Boolean,
    complete: Boolean,
    palette: GamePalette,
    waveIntensity: Float,
    fillColorId: Int?,
    fillCount: Int,
    fillFraction: Float,
    drainCount: Int,
    drainFraction: Float
) {
    val reducedMotion = rememberReducedMotion()
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        complete -> palette.accentSage
        else -> MaterialTheme.colorScheme.outline
    }
    val borderWidth = if (selected || complete) 2.5.dp else 1.5.dp
    val glassBgTop = MaterialTheme.colorScheme.surfaceContainerLow
    val glassBgBottom = MaterialTheme.colorScheme.surfaceContainer

    var wavePhase by remember { mutableFloatStateOf(0f) }
    val animateWave = waveIntensity > 0.01f && !reducedMotion
    LaunchedEffect(animateWave) {
        if (!animateWave) {
            wavePhase = 0f
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - start) / 1_000_000_000f
            wavePhase = seconds * 8.5f
        }
    }

    // Build visual band list: (colorId, heightUnits)
    val visualBands = remember(layers, drainCount, drainFraction, fillColorId, fillCount, fillFraction) {
        val list = mutableListOf<Pair<Int, Float>>()
        val keepFullCount = (layers.size - drainCount).coerceAtLeast(0)
        for (i in 0 until keepFullCount) {
            list.add(layers[i] to 1f)
        }
        if (drainCount > 0 && layers.isNotEmpty()) {
            val remainingUnits = (drainCount * (1f - drainFraction)).coerceAtLeast(0f)
            if (remainingUnits > 0.01f) {
                list.add(layers.last() to remainingUnits)
            }
        }
        if (fillColorId != null && fillCount > 0 && fillFraction > 0.01f) {
            list.add(fillColorId to (fillCount * fillFraction))
        }
        list
    }

    Box(
        modifier = Modifier
            .width(TubeWidth)
            .height(TubeHeight)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val topR = TubeTopCorner.toPx()
            val botR = TubeBottomCorner.toPx().coerceAtMost(w * 0.48f)
            val inset = TubeInnerInset.toPx()

            val outerPath = buildTestTubePath(0f, 0f, w, h, topR, botR)
            val innerPath = buildTestTubePath(
                inset,
                inset,
                w - inset * 2f,
                h - inset * 2f,
                (topR - inset).coerceAtLeast(2f),
                (botR - inset).coerceAtLeast(4f)
            )

            // Glass background
            drawPath(
                path = outerPath,
                brush = Brush.verticalGradient(
                    colors = listOf(glassBgTop, glassBgBottom)
                )
            )

            val usableHeight = h - inset * 2f
            val slotHeight = usableHeight / capacity.coerceAtLeast(1)
            val totalUnits = visualBands.sumOf { it.second.toDouble() }.toFloat()

            // Liquid bands clipped inside the rounded test-tube path
            clipPath(innerPath) {
                var currentBottom = h - inset
                visualBands.forEachIndexed { idx, (colorId, units) ->
                    val bandHeight = units * slotHeight
                    val topY = currentBottom - bandHeight
                    val isTopBand = idx == visualBands.lastIndex
                    val color = waterSortColor(colorId, palette)

                    if (isTopBand && waveIntensity > 0.01f && !reducedMotion) {
                        val amp = (3.4.dp.toPx() * waveIntensity).coerceIn(0f, 4.5.dp.toPx())
                        val liquidPath = Path().apply {
                            moveTo(inset, currentBottom + 2f)
                            lineTo(inset, topY)
                            val steps = 16
                            for (s in 0..steps) {
                                val frac = s / steps.toFloat()
                                val x = inset + (w - inset * 2f) * frac
                                val wave = sin(frac * PI * 2.0 + wavePhase).toFloat() * amp
                                lineTo(x, topY + wave)
                            }
                            lineTo(w - inset, currentBottom + 2f)
                            close()
                        }
                        drawPath(
                            path = liquidPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(color.copy(alpha = 0.96f), color),
                                startY = topY,
                                endY = currentBottom
                            )
                        )
                        // Subtle meniscus highlight crest
                        val crestPath = Path().apply {
                            val steps = 16
                            for (s in 0..steps) {
                                val frac = s / steps.toFloat()
                                val x = inset + (w - inset * 2f) * frac
                                val wave = sin(frac * PI * 2.0 + wavePhase).toFloat() * amp
                                if (s == 0) moveTo(x, topY + wave + 1f)
                                else lineTo(x, topY + wave + 1f)
                            }
                        }
                        drawPath(
                            path = crestPath,
                            color = Color.White.copy(alpha = 0.30f),
                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    } else {
                        drawRect(
                            color = color,
                            topLeft = Offset(inset, topY),
                            size = Size(w - inset * 2f, bandHeight + 1f)
                        )
                        if (isTopBand && totalUnits > 0.05f) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.26f),
                                start = Offset(inset, topY + 1f),
                                end = Offset(w - inset, topY + 1f),
                                strokeWidth = 1.5.dp.toPx()
                            )
                        }
                    }

                    // Soft divider between stacked distinct layers
                    if (idx > 0) {
                        drawLine(
                            color = Color.Black.copy(alpha = 0.08f),
                            start = Offset(inset, currentBottom),
                            end = Offset(w - inset, currentBottom),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    currentBottom = topY
                }

                // Subtle glossy glass reflection strip along the left edge
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.0f),
                            Color.White.copy(alpha = 0.24f),
                            Color.White.copy(alpha = 0.05f),
                            Color.White.copy(alpha = 0.0f)
                        ),
                        startX = inset + 2.dp.toPx(),
                        endX = inset + 13.dp.toPx()
                    ),
                    topLeft = Offset(inset + 2.dp.toPx(), inset + 4.dp.toPx()),
                    size = Size(11.dp.toPx(), usableHeight - 18.dp.toPx())
                )
            }

            // Tube outline
            drawPath(
                path = outerPath,
                color = borderColor,
                style = Stroke(width = borderWidth.toPx())
            )
        }

        // Colorblind-safe number labels overlaid cleanly on each visible liquid band
        val density = LocalDensity.current
        val insetPx = with(density) { TubeInnerInset.toPx() }
        val usableHeightPx = with(density) { TubeHeight.toPx() } - insetPx * 2f
        val slotHeightPx = usableHeightPx / capacity.coerceAtLeast(1)

        var cursorBottomPx = with(density) { TubeHeight.toPx() } - insetPx
        visualBands.forEach { (colorId, units) ->
            val bandHeightPx = units * slotHeightPx
            val centerYPx = cursorBottomPx - bandHeightPx * 0.5f
            if (units >= 0.45f) {
                // Split multi-unit merged bands back into individual readable slot numbers
                val wholeSlots = units.roundToInt().coerceAtLeast(1)
                if (wholeSlots == 1) {
                    val topDp = with(density) { (centerYPx - 8.dp.toPx()).toDp() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = topDp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (colorId + 1).toString(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.neutralPieceDark.copy(alpha = 0.85f)
                        )
                    }
                } else {
                    for (sub in 0 until wholeSlots) {
                        val subCenterY = cursorBottomPx - (sub + 0.5f) * (bandHeightPx / wholeSlots)
                        val topDp = with(density) { (subCenterY - 8.dp.toPx()).toDp() }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = topDp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (colorId + 1).toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.neutralPieceDark.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
            cursorBottomPx -= bandHeightPx
        }
    }
}

private fun buildTestTubePath(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    topRadius: Float,
    bottomRadius: Float
): Path {
    val right = left + width
    val bottom = top + height
    val tr = topRadius.coerceAtMost(width * 0.45f)
    val br = bottomRadius.coerceAtMost(minOf(width * 0.5f, height * 0.5f))
    return Path().apply {
        moveTo(left + tr, top)
        lineTo(right - tr, top)
        quadraticTo(right, top, right, top + tr)
        lineTo(right, bottom - br)
        quadraticTo(right, bottom, right - br, bottom)
        lineTo(left + br, bottom)
        quadraticTo(left, bottom, left, bottom - br)
        lineTo(left, top + tr)
        quadraticTo(left, top, left + tr, top)
        close()
    }
}

private fun waterSortColor(index: Int, palette: GamePalette): Color = when (index % 10) {
    0 -> palette.accentBlue
    1 -> palette.accentCoral
    2 -> palette.accentAmber
    3 -> palette.accentTeal
    4 -> palette.accentPurple
    5 -> palette.accentSage
    6 -> palette.accentBlue.copy(alpha = 0.62f)
    7 -> palette.accentCoral.copy(alpha = 0.62f)
    8 -> palette.accentAmber.copy(alpha = 0.62f)
    else -> palette.accentPurple.copy(alpha = 0.62f)
}
