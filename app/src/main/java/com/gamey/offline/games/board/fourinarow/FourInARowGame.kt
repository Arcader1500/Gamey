package com.gamey.offline.games.board.fourinarow

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object FourInARowGame : MiniGame {
    override val id: String = "four_in_a_row"
    override val title: String = "4 in a Row"
    override val subtitle: String = "Connect four discs • Vs. Bot & 2P"
    override val category: GameCategory = GameCategory.BOARD_STRATEGY
    override val supportedDifficulties: List<DifficultyTier> = FourInARowBot.SUPPORTED_DIFFICULTIES
    override val supportsVsBot: Boolean = true
    override val supportsLocal2P: Boolean = true
    override val supportsMidGameSave: Boolean = false
    override val rulesSummary: String =
        "Take turns dropping colored discs into a seven-column vertical grid. Each disc falls to the lowest open slot in that column. Be the first player to connect four matching discs horizontally, vertically, or diagonally to win the match."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        FourInARowScreen(
            difficulty = difficulty,
            vsBot = vsBot,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
