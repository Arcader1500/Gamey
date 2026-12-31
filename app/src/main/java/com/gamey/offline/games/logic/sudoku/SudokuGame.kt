package com.gamey.offline.games.logic.sudoku

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

/**
 * Registry entry for the Sudoku mini-game.
 */
object SudokuGame : MiniGame {
    override val id: String = "sudoku"
    override val title: String = "Sudoku"
    override val subtitle: String = "9×9 logic puzzle • 5 tiers"
    override val category: GameCategory = GameCategory.LOGIC_GRID
    override val supportedDifficulties: List<DifficultyTier> = SudokuEngine.SUPPORTED_DIFFICULTIES
    override val supportsVsBot: Boolean = false
    override val supportsLocal2P: Boolean = false

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        SudokuScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
