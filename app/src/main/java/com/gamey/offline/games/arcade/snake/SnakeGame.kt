package com.gamey.offline.games.arcade.snake

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object SnakeGame : MiniGame {
    override val id: String = "snake"
    override val title: String = "Snake"
    override val subtitle: String = "Grid arcade with wrap, walls & speed ramp"
    override val rulesSummary: String =
        "Guide the snake around the grid to eat apples and grow longer. Swipe or use the directional pad to turn, avoiding your own tail and any pillars. Depending on difficulty, edges either wrap around or end the run. Speed rises as you eat apples; clear the board to win."
    override val category: GameCategory = GameCategory.ARCADE_PHYSICS
    override val supportedDifficulties: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD,
        DifficultyTier.EXTRA_HARD
    )
    override val supportsVsBot: Boolean = false
    override val supportsLocal2P: Boolean = false
    override val supportsMidGameSave: Boolean = false

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        SnakeScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
