package com.gamey.offline.games.spatial.escape

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object EscapeGame : MiniGame {
    override val id: String = "escape"
    override val title: String = "Escape"
    override val subtitle: String = "Slide the coral block to the exit"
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
        "Drag blocks along their orientation: horizontal blocks slide left and right, vertical blocks slide up and down. Clear a path and slide the coral block out through the right exit gate."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        EscapeScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
