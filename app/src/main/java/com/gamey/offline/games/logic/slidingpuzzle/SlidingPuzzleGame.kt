package com.gamey.offline.games.logic.slidingpuzzle

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object SlidingPuzzleGame : MiniGame {
    override val id: String = "sliding_puzzle"
    override val title: String = "Sliding Puzzle"
    override val subtitle: String = "Arrange numbered tiles in order"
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
        "Slide numbered tiles into the empty space to arrange them in ascending order from left to right, top to bottom, with the blank space in the bottom-right corner. Tap any tile in the same row or column as the blank to shift it in one move."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        SlidingPuzzleScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
