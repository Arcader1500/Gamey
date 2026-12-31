package com.gamey.offline.games.board.tictactoe

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

/**
 * Registry entry for the Tic Tac Toe mini-game.
 */
object TicTacToeGame : MiniGame {
    override val id: String = "tic_tac_toe"
    override val title: String = "Tic Tac Toe"
    override val subtitle: String = "Classic 3×3 • Vs. Bot & 2P"
    override val category: GameCategory = GameCategory.BOARD_STRATEGY
    override val supportedDifficulties: List<DifficultyTier> = TicTacToeBot.SUPPORTED_DIFFICULTIES
    override val supportsVsBot: Boolean = true
    override val supportsLocal2P: Boolean = true

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        TicTacToeScreen(
            difficulty = difficulty,
            vsBot = vsBot,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
