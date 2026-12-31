package com.gamey.offline.games.logic.minesweeper

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object MinesweeperGame : MiniGame {
    override val id: String = "minesweeper"
    override val title: String = "Minesweeper"
    override val subtitle: String = "Clear the field using numbered clues"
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
        "Uncover every safe tile without hitting a mine. Each revealed number shows how many mines touch that tile across all eight neighbors. Toggle flag mode or long-press to mark suspected mines, tap a satisfied number to chord-reveal neighbors, and clear the entire grid to win."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        MinesweeperScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
