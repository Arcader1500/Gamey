package com.gamey.offline.games.word.wordguess

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object WordGuessGame : MiniGame {
    override val id: String = "word_guess"
    override val title: String = "Word Guess"
    override val subtitle: String = "Guess the 5-letter word • Solo"
    override val category: GameCategory = GameCategory.WORD_MEMORY
    override val supportedDifficulties: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD
    )
    override val supportsVsBot: Boolean = false
    override val supportsLocal2P: Boolean = false
    override val supportsMidGameSave: Boolean = false
    override val rulesSummary: String =
        "Guess the hidden 5-letter word before you run out of attempts. After each guess, tiles flip to reveal clues: green means right letter in the right spot, amber means the letter is in the word elsewhere, and muted gray means it is not in the word. Hard mode gives you 5 tries and trickier vocabulary."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        WordGuessScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
