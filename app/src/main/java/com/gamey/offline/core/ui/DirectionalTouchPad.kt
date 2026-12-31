package com.gamey.offline.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gamey.offline.core.engine.grid.GridDirection
import kotlin.math.abs

/**
 * Clean lower-area directional touch zone replacing virtual D-pad buttons.
 * Supports both continuous swipes and quadrant taps relative to the pad center.
 */
@Composable
fun DirectionalTouchPad(
    onDirection: (GridDirection) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 132.dp,
    hintText: String = "Swipe or tap to steer"
) {
    val containerShape = RoundedCornerShape(24.dp)
    val bgColor = MaterialTheme.colorScheme.surfaceContainerLow
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (enabled) 0.5f else 0.25f)
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.65f else 0.3f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .height(height)
            .clip(containerShape)
            .background(bgColor)
            .border(1.dp, borderColor, containerShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val dx = offset.x - size.width / 2f
                    val dy = offset.y - size.height / 2f
                    val minDist = 12f
                    if (abs(dx) < minDist && abs(dy) < minDist) return@detectTapGestures
                    val dir = if (abs(dx) > abs(dy)) {
                        if (dx > 0f) GridDirection.RIGHT else GridDirection.LEFT
                    } else {
                        if (dy > 0f) GridDirection.DOWN else GridDirection.UP
                    }
                    onDirection(dir)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                var dragX = 0f
                var dragY = 0f
                val threshold = 24f
                detectDragGestures(
                    onDragStart = {
                        dragX = 0f
                        dragY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragX += dragAmount.x
                        dragY += dragAmount.y
                        if (abs(dragX) > threshold || abs(dragY) > threshold) {
                            val dir = if (abs(dragX) > abs(dragY)) {
                                if (dragX > 0f) GridDirection.RIGHT else GridDirection.LEFT
                            } else {
                                if (dragY > 0f) GridDirection.DOWN else GridDirection.UP
                            }
                            onDirection(dir)
                            dragX = 0f
                            dragY = 0f
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = hintText,
            style = MaterialTheme.typography.labelMedium,
            color = textColor
        )
    }
}
