package com.gamey.offline.games.falling.numbermerge

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object NumberMergeGame : MiniGame {
    override val id: String = "number_merge"
    override val title: String = "Number Merge"
    override val subtitle: String = "Tap matching groups to level up"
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
        "Tap any group of two or more touching tiles with the same number to combine them into the next higher number at the tapped spot. Remaining tiles drop down and new tiles refill from the top. Reach the target tile or keep merging for a high score."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        NumberMergeScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
