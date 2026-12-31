package com.gamey.offline.games.arcade.pool

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object PoolGame : MiniGame {
    override val id: String = "pool"
    override val title: String = "Pool"
    override val subtitle: String = "Pocket every ball with crisp shots"
    override val category: GameCategory = GameCategory.ARCADE_PHYSICS
    override val supportedDifficulties: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD
    )
    override val supportsVsBot: Boolean = false
    override val supportsLocal2P: Boolean = false
    override val supportsMidGameSave: Boolean = false
    override val rulesSummary: String =
        "Pull back anywhere on the table to aim the cue stick and charge your shot, then release to strike. Pocket every colored ball to clear the rack. Sinking the cue ball is a scratch that resets it with a +1 shot penalty."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        PoolScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
