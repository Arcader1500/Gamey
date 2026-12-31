package com.gamey.offline.core.ui

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

/**
 * Discrete, lightweight system haptic cues for in-game interactions.
 * Controlled globally by the user's Haptic Feedback preference.
 */
class GameHaptics(
    private val hapticFeedback: HapticFeedback?,
    private val view: View?,
    val enabled: Boolean
) {
    /** Soft click for valid moves, tile placements, and snaps. */
    fun moveSnap() {
        if (!enabled) return
        hapticFeedback?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    /** Dull reject pulse for invalid moves or blocked actions. */
    fun invalidAction() {
        if (!enabled) return
        hapticFeedback?.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    /** Two light pulses separated by 80ms for win or puzzle completion. */
    fun winComplete() {
        if (!enabled) return
        val hostView = view
        if (hostView != null) {
            hostView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            hostView.postDelayed({
                hostView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }, WIN_PULSE_DELAY_MS)
        } else {
            hapticFeedback?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    private companion object {
        const val WIN_PULSE_DELAY_MS = 80L
    }
}

val LocalGameHaptics = staticCompositionLocalOf {
    GameHaptics(hapticFeedback = null, view = null, enabled = false)
}

@Composable
fun rememberGameHaptics(enabled: Boolean): GameHaptics {
    val hapticFeedback = LocalHapticFeedback.current
    val view = LocalView.current
    return remember(hapticFeedback, view, enabled) {
        GameHaptics(
            hapticFeedback = hapticFeedback,
            view = view,
            enabled = enabled
        )
    }
}
