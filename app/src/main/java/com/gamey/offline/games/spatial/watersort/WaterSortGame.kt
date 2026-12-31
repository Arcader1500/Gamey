package com.gamey.offline.games.spatial.watersort

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object WaterSortGame : MiniGame {
    override val id: String = "water_sort"
    override val title: String = "Water Sort"
    override val subtitle: String = "Sort matching colors into tubes"
    override val category: GameCategory = GameCategory.SORTING_SPATIAL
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
        "Tap a tube to pick it up, then tap another tube to pour the top color layer. You can only pour onto a matching color or into an empty tube with available space. Group every color into its own full tube to solve the puzzle."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        WaterSortScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
