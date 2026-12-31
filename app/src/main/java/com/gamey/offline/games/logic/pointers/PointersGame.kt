package com.gamey.offline.games.logic.pointers

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object PointersGame : MiniGame {
    override val id: String = "pointers"
    override val title: String = "Pointers"
    override val subtitle: String = "Clear arrows with an open path"
    override val category: GameCategory = GameCategory.LOGIC_GRID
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
        "Tap any arrow tile whose straight path to the board edge is completely empty to launch it off the grid. Blocked arrows bounce back. Clear every tile to solve the puzzle."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        PointersScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
