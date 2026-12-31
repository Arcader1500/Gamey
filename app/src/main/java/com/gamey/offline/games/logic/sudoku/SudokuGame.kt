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
    override val supportsMidGameSave: Boolean = false
    override val rulesSummary: String =
        "Fill every empty cell so each row, column, and 3×3 box contains the digits 1 through 9 exactly once. Given clues cannot be changed. Use Notes to track candidates, Undo to step back, or Hint to reveal a cell. Solve the full grid with the fewest mistakes."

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
