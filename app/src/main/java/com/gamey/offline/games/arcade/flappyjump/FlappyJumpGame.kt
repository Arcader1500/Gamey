package com.gamey.offline.games.arcade.flappyjump

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object FlappyJumpGame : MiniGame {
    override val id: String = "flappy_jump"
    override val title: String = "Flappy Jump"
    override val subtitle: String = "Tap to fly through moving gaps"
    override val category: GameCategory = GameCategory.ARCADE_PHYSICS
    override val supportedDifficulties: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD
    )
    override val supportsVsBot: Boolean = false
    override val supportsLocal2P: Boolean = false
    override val supportsMidGameSave: Boolean = false
    override val rulesSummary: String =
        "Tap anywhere on the screen to flap upward and stay airborne. Thread through the gaps between incoming barriers without hitting them, the ceiling, or the floor. Each barrier cleared scores one point."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        FlappyJumpScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
