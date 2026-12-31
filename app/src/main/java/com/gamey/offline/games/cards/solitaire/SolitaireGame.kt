package com.gamey.offline.games.cards.solitaire

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object SolitaireGame : MiniGame {
    override val id: String = "solitaire"
    override val title: String = "Solitaire"
    override val subtitle: String = "Classic Klondike patience card game"
    override val rulesSummary: String =
        "Build four foundation piles by suit from Ace to King. On the tableau, stack cards in descending rank and alternating colors; empty columns accept only Kings. Draw from the stock pile when stuck, and double-tap a card to send it home automatically. Complete all four foundations to win."
    override val category: GameCategory = GameCategory.CARD_DICE
    override val supportedDifficulties: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD,
        DifficultyTier.EXTRA_HARD
    )
    override val supportsVsBot: Boolean = false
    override val supportsLocal2P: Boolean = false
    override val supportsMidGameSave: Boolean = false

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        SolitaireScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
