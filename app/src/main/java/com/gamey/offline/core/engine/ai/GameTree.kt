package com.gamey.offline.core.engine.ai

/**
 * Abstract immutable state for a deterministic two-player turn-based game.
 */
interface TurnGameState<Move> {
    val currentPlayer: Int
    val isTerminal: Boolean
    val winner: Int?
    fun legalMoves(): List<Move>
    fun applyMove(move: Move): TurnGameState<Move>
    fun evaluateFor(player: Int): Double

    /**
     * Optional hashable key enabling transposition table caching in [AlphaBetaEngine].
     * Return null to disable caching for this state.
     */
    fun stateKey(): Any? = null
}

/**
 * Pair of a candidate move and its evaluated search score.
 */
data class ScoredMove<Move>(val move: Move, val score: Double)

/**
 * Depth-limited Minimax search engine for zero-sum turn-based games.
 */
class MinimaxEngine(val maxDepth: Int = Int.MAX_VALUE) {
    init {
        require(maxDepth >= 0) { "maxDepth must be >= 0, got $maxDepth" }
    }

    var lastNodesEvaluated: Int = 0
        private set

    fun <Move> findBestMove(
        state: TurnGameState<Move>,
        player: Int = state.currentPlayer
    ): Move? = scoreMoves(state, player).maxByOrNull { it.score }?.move

    fun <Move> scoreMoves(
        state: TurnGameState<Move>,
        player: Int = state.currentPlayer
    ): List<ScoredMove<Move>> {
        lastNodesEvaluated = 0
        if (state.isTerminal) return emptyList()
        val moves = state.legalMoves()
        if (moves.isEmpty()) return emptyList()

        return moves.map { move ->
            val next = state.applyMove(move)
            val score = minimax(next, maxDepth - 1, player)
            ScoredMove(move, score)
        }
    }

    private fun <Move> minimax(
        state: TurnGameState<Move>,
        depthRemaining: Int,
        maximizingPlayer: Int
    ): Double {
        lastNodesEvaluated++
        if (state.isTerminal || depthRemaining <= 0) {
            return state.evaluateFor(maximizingPlayer)
        }
        val moves = state.legalMoves()
        if (moves.isEmpty()) return state.evaluateFor(maximizingPlayer)

        val isMaximizing = state.currentPlayer == maximizingPlayer
        var best = if (isMaximizing) Double.NEGATIVE_INFINITY else Double.POSITIVE_INFINITY
        for (move in moves) {
            val childScore = minimax(state.applyMove(move), depthRemaining - 1, maximizingPlayer)
            best = if (isMaximizing) maxOf(best, childScore) else minOf(best, childScore)
        }
        return best
    }
}

/**
 * Depth-limited Alpha-Beta pruning engine with optional transposition table caching
 * and customizable move ordering hook.
 */
class AlphaBetaEngine(
    val maxDepth: Int = 9,
    val useTranspositionTable: Boolean = true
) {
    init {
        require(maxDepth >= 0) { "maxDepth must be >= 0, got $maxDepth" }
    }

    private data class TranspositionKey(val stateKey: Any, val player: Int, val depthRemaining: Int)
    private enum class BoundFlag { EXACT, LOWER, UPPER }
    private data class TranspositionEntry(val score: Double, val flag: BoundFlag)

    private val transpositionTable = HashMap<TranspositionKey, TranspositionEntry>()

    var lastNodesEvaluated: Int = 0
        private set

    fun clearTranspositionTable() {
        transpositionTable.clear()
    }

    fun <Move> findBestMove(
        state: TurnGameState<Move>,
        player: Int = state.currentPlayer,
        moveOrderer: ((TurnGameState<Move>, List<Move>) -> List<Move>)? = null
    ): Move? = scoreMoves(state, player, moveOrderer).maxByOrNull { it.score }?.move

    fun <Move> scoreMoves(
        state: TurnGameState<Move>,
        player: Int = state.currentPlayer,
        moveOrderer: ((TurnGameState<Move>, List<Move>) -> List<Move>)? = null
    ): List<ScoredMove<Move>> {
        lastNodesEvaluated = 0
        if (state.isTerminal) return emptyList()
        val rawMoves = state.legalMoves()
        if (rawMoves.isEmpty()) return emptyList()
        val orderedMoves = moveOrderer?.invoke(state, rawMoves) ?: rawMoves

        val results = ArrayList<ScoredMove<Move>>(orderedMoves.size)
        for (move in orderedMoves) {
            val next = state.applyMove(move)
            val score = alphaBeta(
                state = next,
                depthRemaining = maxDepth - 1,
                alphaInitial = Double.NEGATIVE_INFINITY,
                betaInitial = Double.POSITIVE_INFINITY,
                maximizingPlayer = player,
                moveOrderer = moveOrderer
            )
            results.add(ScoredMove(move, score))
        }
        return results
    }

    private fun <Move> alphaBeta(
        state: TurnGameState<Move>,
        depthRemaining: Int,
        alphaInitial: Double,
        betaInitial: Double,
        maximizingPlayer: Int,
        moveOrderer: ((TurnGameState<Move>, List<Move>) -> List<Move>)?
    ): Double {
        lastNodesEvaluated++
        var alpha = alphaInitial
        var beta = betaInitial

        val key = if (useTranspositionTable) {
            state.stateKey()?.let { TranspositionKey(it, maximizingPlayer, depthRemaining) }
        } else {
            null
        }
        if (key != null) {
            val entry = transpositionTable[key]
            if (entry != null) {
                when (entry.flag) {
                    BoundFlag.EXACT -> return entry.score
                    BoundFlag.LOWER -> if (entry.score > alpha) alpha = entry.score
                    BoundFlag.UPPER -> if (entry.score < beta) beta = entry.score
                }
                if (alpha >= beta) return entry.score
            }
        }

        if (state.isTerminal || depthRemaining <= 0) {
            return state.evaluateFor(maximizingPlayer)
        }
        val rawMoves = state.legalMoves()
        if (rawMoves.isEmpty()) return state.evaluateFor(maximizingPlayer)
        val moves = moveOrderer?.invoke(state, rawMoves) ?: rawMoves

        val isMaximizing = state.currentPlayer == maximizingPlayer
        val originalAlpha = alpha
        var best = if (isMaximizing) Double.NEGATIVE_INFINITY else Double.POSITIVE_INFINITY

        for (move in moves) {
            val childScore = alphaBeta(
                state = state.applyMove(move),
                depthRemaining = depthRemaining - 1,
                alphaInitial = alpha,
                betaInitial = beta,
                maximizingPlayer = maximizingPlayer,
                moveOrderer = moveOrderer
            )
            if (isMaximizing) {
                if (childScore > best) best = childScore
                if (best > alpha) alpha = best
            } else {
                if (childScore < best) best = childScore
                if (best < beta) beta = best
            }
            if (alpha >= beta) break
        }

        if (key != null) {
            val flag = when {
                best <= originalAlpha -> BoundFlag.UPPER
                best >= beta -> BoundFlag.LOWER
                else -> BoundFlag.EXACT
            }
            transpositionTable[key] = TranspositionEntry(best, flag)
        }
        return best
    }
}
