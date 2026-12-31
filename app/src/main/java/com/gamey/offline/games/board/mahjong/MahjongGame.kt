package com.gamey.offline.games.board.mahjong

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object MahjongGame : MiniGame {
    override val id: String = "mahjong"
    override val title: String = "Mahjong"
    override val subtitle: String = "Match free layered tiles to clear the board"
    override val category: GameCategory = GameCategory.BOARD_STRATEGY
    override val supportedDifficulties: List<DifficultyTier> = MahjongLayouts.SUPPORTED_DIFFICULTIES
    override val supportsVsBot: Boolean = false
    override val supportsLocal2P: Boolean = false
    override val supportsMidGameSave: Boolean = false
    override val rulesSummary: String =
        "Clear the board by matching pairs of identical free tiles. A tile is free when nothing covers it from above and either its left or right side is open. Locked tiles appear dimmed. Use Hint to spotlight a match, Undo to step back, or Shuffle to re-deal remaining tiles into a solvable layout."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        MahjongScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
