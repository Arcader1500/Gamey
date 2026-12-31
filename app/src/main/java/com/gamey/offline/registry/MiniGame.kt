package com.gamey.offline.registry

import androidx.compose.runtime.Composable

/**
 * Self-contained plugin contract for every mini-game in the catalog.
 *
 * Elapsed session duration is tracked automatically by the host (`MainActivity`)
 * when a game session starts and when [GameScreen]'s `onScoreRecorded` fires,
 * so individual games do not need to duplicate timer plumbing.
 */
interface MiniGame {
    val id: String
    val title: String
    val subtitle: String
    val category: GameCategory
    val supportedDifficulties: List<DifficultyTier>
    val supportsVsBot: Boolean
    val supportsLocal2P: Boolean
    val rulesSummary: String
    val supportsMidGameSave: Boolean get() = false

    @Composable
    fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    )
}
