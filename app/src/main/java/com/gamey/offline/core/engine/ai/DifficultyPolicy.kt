package com.gamey.offline.core.engine.ai

import kotlin.random.Random

/**
 * Reusable configuration for scaling AI bot strength across difficulty tiers.
 */
data class AiSearchConfig(
    val maxDepth: Int = 6,
    val epsilon: Double = 0.0,
    val seed: Long? = null,
    val useAlphaBeta: Boolean = true
) {
    init {
        require(maxDepth >= 0) { "maxDepth must be >= 0, got $maxDepth" }
        require(epsilon in 0.0..1.0) { "epsilon must be in [0.0, 1.0], got $epsilon" }
    }
}

/**
 * Epsilon-greedy move selector for injecting controlled blunders into optimal AI play.
 *
 * With probability [epsilon], picks a uniformly random legal move; otherwise picks the optimal move.
 */
class EpsilonGreedyPolicy(
    val epsilon: Double,
    private val random: Random = Random.Default
) {
    init {
        require(epsilon in 0.0..1.0) { "epsilon must be in [0.0, 1.0], got $epsilon" }
    }

    constructor(epsilon: Double, seed: Long) : this(epsilon, Random(seed))

    fun <Move> selectMove(
        state: TurnGameState<Move>,
        optimalMove: () -> Move?
    ): Move? {
        val legal = state.legalMoves()
        if (legal.isEmpty()) return null
        return if (epsilon > 0.0 && random.nextDouble() < epsilon) {
            legal[random.nextInt(legal.size)]
        } else {
            optimalMove() ?: legal.first()
        }
    }

    fun <Move> selectMove(scoredMoves: List<ScoredMove<Move>>): Move? {
        if (scoredMoves.isEmpty()) return null
        return if (epsilon > 0.0 && random.nextDouble() < epsilon) {
            scoredMoves[random.nextInt(scoredMoves.size)].move
        } else {
            scoredMoves.maxByOrNull { it.score }?.move
        }
    }

    fun <Move> choose(
        bestMove: Move,
        legalMoves: List<Move>
    ): Move {
        if (legalMoves.isEmpty()) return bestMove
        return if (epsilon > 0.0 && random.nextDouble() < epsilon) {
            legalMoves[random.nextInt(legalMoves.size)]
        } else {
            bestMove
        }
    }
}

/**
 * Outcome of a stochastic chance node (e.g., dice roll in Backgammon or Ludo).
 */
data class ChanceOutcome<Move>(
    val state: StochasticGameState<Move>,
    val probability: Double
) {
    init {
        require(probability in 0.0..1.0) { "probability must be in [0.0, 1.0], got $probability" }
    }
}

/**
 * Turn-based game state that may also include stochastic chance nodes.
 */
interface StochasticGameState<Move> : TurnGameState<Move> {
    val isChanceNode: Boolean
    fun chanceOutcomes(): List<ChanceOutcome<Move>>
}

/**
 * Depth-limited Expectiminimax search engine handling maximizing, minimizing, and chance nodes.
 */
class ExpectiminimaxEngine(val maxDepth: Int = 4) {
    init {
        require(maxDepth >= 0) { "maxDepth must be >= 0, got $maxDepth" }
    }

    var lastNodesEvaluated: Int = 0
        private set

    fun <Move> findBestMove(
        state: StochasticGameState<Move>,
        player: Int = state.currentPlayer
    ): Move? = scoreMoves(state, player).maxByOrNull { it.score }?.move

    fun <Move> scoreMoves(
        state: StochasticGameState<Move>,
        player: Int = state.currentPlayer
    ): List<ScoredMove<Move>> {
        lastNodesEvaluated = 0
        if (state.isTerminal || state.isChanceNode) return emptyList()
        val moves = state.legalMoves()
        if (moves.isEmpty()) return emptyList()

        return moves.map { move ->
            val next = state.applyMove(move)
            val score = if (next is StochasticGameState<Move>) {
                expectiminimax(next, maxDepth - 1, player)
            } else {
                next.evaluateFor(player)
            }
            ScoredMove(move, score)
        }
    }

    private fun <Move> expectiminimax(
        state: StochasticGameState<Move>,
        depthRemaining: Int,
        maximizingPlayer: Int
    ): Double {
        lastNodesEvaluated++
        if (state.isTerminal || depthRemaining <= 0) {
            return state.evaluateFor(maximizingPlayer)
        }

        if (state.isChanceNode) {
            val outcomes = state.chanceOutcomes()
            if (outcomes.isEmpty()) return state.evaluateFor(maximizingPlayer)
            var expected = 0.0
            for (outcome in outcomes) {
                expected += outcome.probability * expectiminimax(outcome.state, depthRemaining - 1, maximizingPlayer)
            }
            return expected
        }

        val moves = state.legalMoves()
        if (moves.isEmpty()) return state.evaluateFor(maximizingPlayer)

        val isMaximizing = state.currentPlayer == maximizingPlayer
        var best = if (isMaximizing) Double.NEGATIVE_INFINITY else Double.POSITIVE_INFINITY
        for (move in moves) {
            val next = state.applyMove(move)
            val score = if (next is StochasticGameState<Move>) {
                expectiminimax(next, depthRemaining - 1, maximizingPlayer)
            } else {
                next.evaluateFor(maximizingPlayer)
            }
            best = if (isMaximizing) maxOf(best, score) else minOf(best, score)
        }
        return best
    }
}
