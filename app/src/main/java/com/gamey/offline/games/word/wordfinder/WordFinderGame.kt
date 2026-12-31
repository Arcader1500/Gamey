package com.gamey.offline.games.word.wordfinder

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object WordFinderGame : MiniGame {
    override val id: String = "word_finder"
    override val title: String = "Word Finder"
    override val subtitle: String = "Find hidden themed words • Solo"
    override val category: GameCategory = GameCategory.WORD_MEMORY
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
        "Drag across letters in a straight horizontal, vertical, or diagonal line to highlight hidden themed words. Harder tiers expand the grid and unlock diagonal and reverse directions. Tap the lightbulb anytime to pulse the first letter of an unfound word."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        WordFinderScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
