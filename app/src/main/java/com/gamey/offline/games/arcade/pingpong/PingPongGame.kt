package com.gamey.offline.games.arcade.pingpong

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object PingPongGame : MiniGame {
    override val id: String = "ping_pong"
    override val title: String = "Ping Pong"
    override val subtitle: String = "Fast vertical rallies vs bot or friend"
    override val category: GameCategory = GameCategory.ARCADE_PHYSICS
    override val supportedDifficulties: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD,
        DifficultyTier.EXTRA_HARD
    )
    override val supportsVsBot: Boolean = true
    override val supportsLocal2P: Boolean = true
    override val supportsMidGameSave: Boolean = false
    override val rulesSummary: String =
        "Slide your paddle left and right to return the ball. Hits near the paddle edges add sharper angles, and every volley speeds up the rally. First to 7 points wins! In Pass & Play, drag your own half simultaneously."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        PingPongScreen(
            difficulty = difficulty,
            twoPlayerMode = !vsBot,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
