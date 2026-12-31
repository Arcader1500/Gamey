package com.gamey.offline.games.falling.fruitmerge

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object FruitMergeGame : MiniGame {
    override val id: String = "fruit_merge"
    override val title: String = "Fruit Merge"
    override val subtitle: String = "Drop and merge matching fruits"
    override val category: GameCategory = GameCategory.MERGE_FALLING
    override val supportedDifficulties: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD
    )
    override val supportsVsBot: Boolean = false
    override val supportsLocal2P: Boolean = false
    override val supportsMidGameSave: Boolean = false
    override val rulesSummary: String =
        "Drag across the top to aim and release to drop a fruit. When two identical fruits touch, they merge into a bigger fruit and score points. Keep fruits below the dashed danger line — if one stays above it too long, the jar overflows!"

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        FruitMergeScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
