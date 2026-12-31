package com.gamey.offline.games.falling.tetris

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object TetrisGame : MiniGame {
    override val id: String = "tetris"
    override val title: String = "Tetris"
    override val subtitle: String = "Stack blocks and clear full lines"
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
        "Swipe left or right to slide the falling block, tap to rotate, swipe down to soft-drop, and swipe up or tap Drop to slam it into place. Use Hold to save a piece for later. Complete horizontal lines to clear them and level up!"

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        TetrisScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
