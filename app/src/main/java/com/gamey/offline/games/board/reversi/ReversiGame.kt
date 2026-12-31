package com.gamey.offline.games.board.reversi

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object ReversiGame : MiniGame {
    override val id: String = "reversi"
    override val title: String = "Reversi"
    override val subtitle: String = "Flip discs to control the board"
    override val category: GameCategory = GameCategory.BOARD_STRATEGY
    override val supportedDifficulties: List<DifficultyTier> = ReversiBot.SUPPORTED_DIFFICULTIES
    override val supportsVsBot: Boolean = true
    override val supportsLocal2P: Boolean = true
    override val supportsMidGameSave: Boolean = false
    override val rulesSummary: String =
        "Place a disc on the 8×8 board so it traps one or more opponent discs between it and another of your discs along any row, column, or diagonal. Trapped discs flip to your color. If a player has no legal move, their turn passes. The player with the most discs wins."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        ReversiScreen(
            difficulty = difficulty,
            vsBot = vsBot,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
