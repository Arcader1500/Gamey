package com.gamey.offline.games.board.reversi

import com.gamey.offline.core.engine.ai.AlphaBetaEngine
import com.gamey.offline.core.engine.ai.EpsilonGreedyPolicy
import com.gamey.offline.core.engine.ai.TurnGameState
import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.registry.DifficultyTier

data class ReversiState(
    val cells: List<Int> = initialBoard(),
    override val currentPlayer: Int = BLACK,
    val lastMovePassed: Boolean = false
) : TurnGameState<CellPos> {

    val blackCount: Int = cells.count { it == BLACK }
    val whiteCount: Int = cells.count { it == WHITE }

    private val currentMoves: List<CellPos> by lazy { computeValidMoves(cells, currentPlayer) }
    private val opponentMoves: List<CellPos> by lazy { computeValidMoves(cells, opponentOf(currentPlayer)) }

    override val isTerminal: Boolean
        get() = currentMoves.isEmpty() && opponentMoves.isEmpty()

    override val winner: Int?
        get() = when {
            !isTerminal -> null
            blackCount > whiteCount -> BLACK
            whiteCount > blackCount -> WHITE
            else -> null
        }

    fun cellAt(row: Int, col: Int): Int = cells[index(row, col)]

    fun validMovesSet(): Set<CellPos> = currentMoves.toSet()

    override fun legalMoves(): List<CellPos> = currentMoves

    override fun applyMove(move: CellPos): ReversiState {
        val flips = flipsForMove(cells, move, currentPlayer)
        if (flips.isEmpty()) throw IllegalArgumentException("Invalid Reversi move: $move")
        val next = cells.toMutableList()
        next[index(move.row, move.col)] = currentPlayer
        for (pos in flips) {
            next[index(pos.row, pos.col)] = currentPlayer
        }

        val nextPlayer = opponentOf(currentPlayer)
        return if (computeValidMoves(next, nextPlayer).isNotEmpty()) {
            ReversiState(cells = next, currentPlayer = nextPlayer, lastMovePassed = false)
        } else if (computeValidMoves(next, currentPlayer).isNotEmpty()) {
            // Opponent must pass automatically
            ReversiState(cells = next, currentPlayer = currentPlayer, lastMovePassed = true)
        } else {
            ReversiState(cells = next, currentPlayer = nextPlayer, lastMovePassed = false)
        }
    }

    override fun evaluateFor(player: Int): Double {
        val opp = opponentOf(player)
        if (isTerminal) {
            val myDiscs = cells.count { it == player }
            val oppDiscs = cells.count { it == opp }
            return when {
                myDiscs > oppDiscs -> 10_000.0 + (myDiscs - oppDiscs)
                myDiscs < oppDiscs -> -10_000.0 + (myDiscs - oppDiscs)
                else -> 0.0
            }
        }

        var score = 0.0
        for (r in 0 until SIZE) {
            for (c in 0 until SIZE) {
                when (cells[index(r, c)]) {
                    player -> score += WEIGHTS[index(r, c)]
                    opp -> score -= WEIGHTS[index(r, c)]
                }
            }
        }
        val myMob = computeValidMoves(cells, player).size
        val oppMob = computeValidMoves(cells, opp).size
        score += (myMob - oppMob) * 4.0
        return score
    }

    override fun stateKey(): Any = cells.hashCode() * 31 + currentPlayer

    companion object {
        const val SIZE = 8
        const val EMPTY = 0
        const val BLACK = 1
        const val WHITE = 2

        private val WEIGHTS = intArrayOf(
            120, -20, 20,  5,  5, 20, -20, 120,
            -20, -40, -5, -5, -5, -5, -40, -20,
             20,  -5, 15,  3,  3, 15,  -5,  20,
              5,  -5,  3,  3,  3,  3,  -5,   5,
              5,  -5,  3,  3,  3,  3,  -5,   5,
             20,  -5, 15,  3,  3, 15,  -5,  20,
            -20, -40, -5, -5, -5, -5, -40, -20,
            120, -20, 20,  5,  5, 20, -20, 120
        )

        fun index(row: Int, col: Int): Int = row * SIZE + col

        fun opponentOf(player: Int): Int = if (player == BLACK) WHITE else BLACK

        fun initialBoard(): List<Int> {
            val board = MutableList(SIZE * SIZE) { EMPTY }
            board[index(3, 3)] = WHITE
            board[index(3, 4)] = BLACK
            board[index(4, 3)] = BLACK
            board[index(4, 4)] = WHITE
            return board
        }

        fun flipsForMove(cells: List<Int>, pos: CellPos, player: Int): List<CellPos> {
            if (pos.row !in 0 until SIZE || pos.col !in 0 until SIZE) return emptyList()
            if (cells[index(pos.row, pos.col)] != EMPTY) return emptyList()
            val opp = opponentOf(player)
            val allFlips = mutableListOf<CellPos>()

            for (dir in GridDirection.ALL) {
                val line = mutableListOf<CellPos>()
                var r = pos.row + dir.dRow
                var c = pos.col + dir.dCol
                while (r in 0 until SIZE && c in 0 until SIZE && cells[index(r, c)] == opp) {
                    line.add(CellPos(r, c))
                    r += dir.dRow
                    c += dir.dCol
                }
                if (line.isNotEmpty() && r in 0 until SIZE && c in 0 until SIZE && cells[index(r, c)] == player) {
                    allFlips.addAll(line)
                }
            }
            return allFlips
        }

        fun computeValidMoves(cells: List<Int>, player: Int): List<CellPos> {
            val moves = mutableListOf<CellPos>()
            for (r in 0 until SIZE) {
                for (c in 0 until SIZE) {
                    val pos = CellPos(r, c)
                    if (flipsForMove(cells, pos, player).isNotEmpty()) {
                        moves.add(pos)
                    }
                }
            }
            return moves
        }
    }
}

object ReversiBot {
    val SUPPORTED_DIFFICULTIES: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD,
        DifficultyTier.EXTRA_HARD
    )

    fun chooseMove(
        state: ReversiState,
        difficulty: DifficultyTier,
        seed: Long? = null
    ): CellPos? {
        if (state.isTerminal) return null
        val (depth, epsilon) = when (difficulty) {
            DifficultyTier.EASY -> 1 to 0.60
            DifficultyTier.MEDIUM -> 2 to 0.25
            DifficultyTier.HARD -> 4 to 0.05
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> 5 to 0.0
        }

        val engine = AlphaBetaEngine(maxDepth = depth, useTranspositionTable = true)
        val policy = seed?.let { EpsilonGreedyPolicy(epsilon, it) } ?: EpsilonGreedyPolicy(epsilon)
        return policy.selectMove(state) {
            engine.findBestMove(state, state.currentPlayer)
        }
    }

    fun matchScore(state: ReversiState, difficulty: DifficultyTier, vsBot: Boolean): Long {
        val discBonus = state.blackCount * 10L
        return when (state.winner) {
            ReversiState.BLACK -> discBonus + if (vsBot) difficulty.level * 100L else 100L
            null -> discBonus + 50L
            else -> discBonus
        }
    }
}
