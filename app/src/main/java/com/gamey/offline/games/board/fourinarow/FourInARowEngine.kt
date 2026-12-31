package com.gamey.offline.games.board.fourinarow

import com.gamey.offline.core.engine.ai.AlphaBetaEngine
import com.gamey.offline.core.engine.ai.EpsilonGreedyPolicy
import com.gamey.offline.core.engine.ai.TurnGameState
import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.registry.DifficultyTier

data class FourInARowState(
    val cells: List<Int> = List(ROWS * COLS) { EMPTY },
    override val currentPlayer: Int = PLAYER_1
) : TurnGameState<Int> {

    val winningLine: List<CellPos>? = findWinningLine(cells)
    override val winner: Int? = winningLine?.let { cells[index(it.first().row, it.first().col)] }
    val isDraw: Boolean = winner == null && (0 until COLS).all { cells[index(0, it)] != EMPTY }
    override val isTerminal: Boolean = winner != null || isDraw

    fun cellAt(row: Int, col: Int): Int = cells[index(row, col)]

    fun dropRowFor(col: Int): Int? {
        if (col !in 0 until COLS) return null
        for (r in (ROWS - 1) downTo 0) {
            if (cells[index(r, col)] == EMPTY) return r
        }
        return null
    }

    override fun legalMoves(): List<Int> {
        if (isTerminal) return emptyList()
        return (0 until COLS).filter { cells[index(0, it)] == EMPTY }
    }

    override fun applyMove(move: Int): FourInARowState {
        val row = dropRowFor(move) ?: throw IllegalArgumentException("Column $move is full")
        val next = cells.toMutableList()
        next[index(row, move)] = currentPlayer
        val nextPlayer = if (currentPlayer == PLAYER_1) PLAYER_2 else PLAYER_1
        return FourInARowState(cells = next, currentPlayer = nextPlayer)
    }

    override fun evaluateFor(player: Int): Double {
        val opponent = if (player == PLAYER_1) PLAYER_2 else PLAYER_1
        if (winner == player) return WIN_SCORE
        if (winner == opponent) return -WIN_SCORE
        if (isDraw) return 0.0

        var score = 0.0

        // Center column control heuristic
        val centerCol = COLS / 2
        for (r in 0 until ROWS) {
            when (cells[index(r, centerCol)]) {
                player -> score += 3.0
                opponent -> score -= 3.0
            }
        }

        // Evaluate every 4-cell window horizontally, vertically, and diagonally
        for (r in 0 until ROWS) {
            for (c in 0 until COLS) {
                for ((dr, dc) in DIRECTIONS) {
                    val endR = r + dr * 3
                    val endC = c + dc * 3
                    if (endR !in 0 until ROWS || endC !in 0 until COLS) continue
                    score += scoreWindow(r, c, dr, dc, player, opponent)
                }
            }
        }
        return score
    }

    override fun stateKey(): Any = cells.hashCode() * 31 + currentPlayer

    private fun scoreWindow(
        startR: Int,
        startC: Int,
        dr: Int,
        dc: Int,
        player: Int,
        opponent: Int
    ): Double {
        var playerCount = 0
        var oppCount = 0
        var emptyCount = 0
        for (k in 0 until 4) {
            when (cells[index(startR + dr * k, startC + dc * k)]) {
                player -> playerCount++
                opponent -> oppCount++
                else -> emptyCount++
            }
        }
        return when {
            playerCount == 4 -> WIN_SCORE
            playerCount == 3 && emptyCount == 1 -> 5.0
            playerCount == 2 && emptyCount == 2 -> 2.0
            oppCount == 3 && emptyCount == 1 -> -6.0
            oppCount == 2 && emptyCount == 2 -> -2.0
            else -> 0.0
        }
    }

    companion object {
        const val ROWS = 6
        const val COLS = 7
        const val EMPTY = 0
        const val PLAYER_1 = 1
        const val PLAYER_2 = 2
        private const val WIN_SCORE = 100_000.0

        private val DIRECTIONS = listOf(
            0 to 1,
            1 to 0,
            1 to 1,
            1 to -1
        )

        private val CENTER_ORDER = listOf(3, 2, 4, 1, 5, 0, 6)

        fun index(row: Int, col: Int): Int = row * COLS + col

        fun centerFirstOrder(moves: List<Int>): List<Int> =
            CENTER_ORDER.filter { it in moves }

        private fun findWinningLine(cells: List<Int>): List<CellPos>? {
            for (r in 0 until ROWS) {
                for (c in 0 until COLS) {
                    val v = cells[index(r, c)]
                    if (v == EMPTY) continue
                    for ((dr, dc) in DIRECTIONS) {
                        val endR = r + dr * 3
                        val endC = c + dc * 3
                        if (endR !in 0 until ROWS || endC !in 0 until COLS) continue
                        if (cells[index(r + dr, c + dc)] == v &&
                            cells[index(r + dr * 2, c + dc * 2)] == v &&
                            cells[index(r + dr * 3, c + dc * 3)] == v
                        ) {
                            return List(4) { k -> CellPos(r + dr * k, c + dc * k) }
                        }
                    }
                }
            }
            return null
        }
    }
}

object FourInARowBot {
    val SUPPORTED_DIFFICULTIES: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD,
        DifficultyTier.EXTRA_HARD
    )

    fun chooseMove(
        state: FourInARowState,
        difficulty: DifficultyTier,
        seed: Long? = null
    ): Int? {
        if (state.isTerminal) return null
        val (depth, epsilon) = when (difficulty) {
            DifficultyTier.EASY -> 2 to 0.55
            DifficultyTier.MEDIUM -> 3 to 0.25
            DifficultyTier.HARD -> 5 to 0.05
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> 6 to 0.0
        }

        val engine = AlphaBetaEngine(maxDepth = depth, useTranspositionTable = true)
        val policy = seed?.let { EpsilonGreedyPolicy(epsilon, it) } ?: EpsilonGreedyPolicy(epsilon)
        return policy.selectMove(state) {
            engine.findBestMove(state, state.currentPlayer) { _, moves ->
                FourInARowState.centerFirstOrder(moves)
            }
        }
    }

    fun matchScore(state: FourInARowState, difficulty: DifficultyTier, vsBot: Boolean): Long {
        val multiplier = difficulty.level.toLong()
        return when {
            state.winner == FourInARowState.PLAYER_1 -> if (vsBot) 200L * multiplier else 150L
            state.isDraw -> 75L
            else -> 25L
        }
    }
}
