package com.gamey.offline.games.falling.numberslide

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object NumberSlideGame : MiniGame {
    override val id: String = "number_slide"
    override val title: String = "Number Slide"
    override val subtitle: String = "Slide and double matching tiles"
    override val category: GameCategory = GameCategory.MERGE_FALLING
    override val supportedDifficulties: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD,
        DifficultyTier.EXTRA_HARD
    )
    override val supportsVsBot: Boolean = false
    override val supportsLocal2P: Boolean = false
    override val supportsMidGameSave: Boolean = false
    override val rulesSummary: String =
        "Swipe or use the arrows to slide every tile across the board. When two tiles with the same number collide, they merge into their sum. Each move spawns a new tile. Reach the target tile or keep merging for your highest score."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        NumberSlideScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
