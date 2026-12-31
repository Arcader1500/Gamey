package com.gamey.offline.games.word.memory

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object MemoryGame : MiniGame {
    override val id: String = "memory"
    override val title: String = "Memory"
    override val subtitle: String = "Match hidden symbol pairs • Vs. Bot & 2P"
    override val category: GameCategory = GameCategory.WORD_MEMORY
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
        "Flip two cards on your turn to find matching symbol pairs. Finding a match scores a point and gives you another turn. If the cards do not match, they flip back face-down and the turn passes. Collect the most pairs to win."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        MemoryScreen(
            difficulty = difficulty,
            vsBot = vsBot,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
