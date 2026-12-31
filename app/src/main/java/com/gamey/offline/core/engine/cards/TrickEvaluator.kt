package com.gamey.offline.core.engine.cards

/**
 * Single card played into a trick by [playerId].
 */
data class PlayedCard(
    val playerId: Int,
    val card: Card
)

/**
 * Evaluates trick winners for trick-taking games (e.g., Hearts, Spades, Call Break).
 */
object TrickEvaluator {
    fun rankValue(rank: Rank, aceHigh: Boolean = true): Int =
        if (aceHigh && rank == Rank.ACE) 14 else rank.value

    fun winningPlay(
        plays: List<PlayedCard>,
        trumpSuit: Suit? = null,
        aceHigh: Boolean = true
    ): PlayedCard? {
        if (plays.isEmpty()) return null
        val leadSuit = plays.first().card.suit
        var best = plays.first()

        for (i in 1 until plays.size) {
            val candidate = plays[i]
            val bestIsTrump = trumpSuit != null && best.card.suit == trumpSuit
            val candidateIsTrump = trumpSuit != null && candidate.card.suit == trumpSuit

            val wins = when {
                candidateIsTrump && !bestIsTrump -> true
                !candidateIsTrump && bestIsTrump -> false
                candidate.card.suit == best.card.suit ->
                    rankValue(candidate.card.rank, aceHigh) > rankValue(best.card.rank, aceHigh)
                candidate.card.suit == leadSuit && best.card.suit != leadSuit -> true
                else -> false
            }
            if (wins) best = candidate
        }
        return best
    }

    fun winningPlayer(
        plays: List<PlayedCard>,
        trumpSuit: Suit? = null,
        aceHigh: Boolean = true
    ): Int? = winningPlay(plays, trumpSuit, aceHigh)?.playerId
}
