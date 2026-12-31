package com.gamey.offline.registry

import androidx.compose.runtime.Composable

interface MiniGame {
    val id: String
    val title: String
    val subtitle: String
    val category: GameCategory
    val supportedDifficulties: List<DifficultyTier>
    val supportsVsBot: Boolean
    val supportsLocal2P: Boolean

    @Composable
    fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    )
}
