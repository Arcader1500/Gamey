package com.gamey.offline.games.board.tictactoe

import com.gamey.offline.core.engine.ai.EpsilonGreedyPolicy
import com.gamey.offline.core.engine.ai.MinimaxEngine
import com.gamey.offline.core.engine.ai.TurnGameState
import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

/**
 * Immutable 3x3 Tic Tac Toe state implementing [TurnGameState] for full Minimax search.
 * Cells are indexed 0..8 in row-major order.
 */
data class TicTacToeState(
    val board: List<Int> = List(9) { EMPTY },
    override val currentPlayer: Int = PLAYER_X
) : TurnGameState<Int> {

    init {
        require(board.size == 9) { "Tic Tac Toe board must have 9 cells, got ${board.size}" }
        require(currentPlayer == PLAYER_X || currentPlayer == PLAYER_O) {
            "currentPlayer must be PLAYER_X (1) or PLAYER_O (2), got $currentPlayer"
        }
    }

    val winningLine: List<Int>? by lazy {
        WIN_LINES.firstOrNull { (a, b, c) ->
            board[a] != EMPTY && board[a] == board[b] && board[b] == board[c]
        }
    }

    override val winner: Int?
        get() = winningLine?.let { board[it[0]] }

    val isDraw: Boolean
        get() = winner == null && board.none { it == EMPTY }

    override val isTerminal: Boolean
        get() = winner != null || board.none { it == EMPTY }

    override fun legalMoves(): List<Int> {
        if (isTerminal) return emptyList()
        return buildList(9) {
            for (i in 0 until 9) {
                if (board[i] == EMPTY) add(i)
            }
        }
    }

    override fun applyMove(move: Int): TicTacToeState {
        require(move in 0 until 9) { "Move $move out of bounds (0..8)" }
        require(board[move] == EMPTY) { "Cell $move is already occupied" }
        require(!isTerminal) { "Cannot apply move to terminal state" }
        val nextBoard = board.toMutableList().apply { this[move] = currentPlayer }
        val nextPlayer = opponentOf(currentPlayer)
        return TicTacToeState(nextBoard, nextPlayer)
    }

    override fun evaluateFor(player: Int): Double {
        val w = winner ?: return 0.0
        val emptyCount = board.count { it == EMPTY }
        // Prefer faster wins and slower losses.
        return if (w == player) 10.0 + emptyCount else -10.0 - emptyCount
    }

    override fun stateKey(): Any =
        board.joinToString(separator = "") + ":" + currentPlayer

    companion object {
        const val EMPTY = 0
        const val PLAYER_X = 1
        const val PLAYER_O = 2

        val WIN_LINES: List<List<Int>> = listOf(
            listOf(0, 1, 2),
            listOf(3, 4, 5),
            listOf(6, 7, 8),
            listOf(0, 3, 6),
            listOf(1, 4, 7),
            listOf(2, 5, 8),
            listOf(0, 4, 8),
            listOf(2, 4, 6)
        )

        fun opponentOf(player: Int): Int =
            if (player == PLAYER_X) PLAYER_O else PLAYER_X

        fun symbolFor(player: Int): String = when (player) {
            PLAYER_X -> "X"
            PLAYER_O -> "O"
            else -> ""
        }
    }
}

/**
 * Pure-Kotlin Tic Tac Toe bot AI powered by [MinimaxEngine] and [EpsilonGreedyPolicy].
 *
 * Difficulty scaling matches the blueprint:
 * - EASY: 70% random moves, 30% optimal Minimax moves
 * - MEDIUM: Always takes immediate win / blocks immediate opponent win; else 40% suboptimal
 * - HARD: 90% optimal Minimax moves, 10% random moves
 * - EXTRA_HARD: Unbeatable full Minimax search to terminal leaves
 */
object TicTacToeBot {

    val SUPPORTED_DIFFICULTIES: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD,
        DifficultyTier.EXTRA_HARD
    )

    private val minimax = MinimaxEngine(maxDepth = Int.MAX_VALUE)

    fun chooseMove(
        state: TicTacToeState,
        difficulty: DifficultyTier,
        random: Random = Random.Default
    ): Int? {
        if (state.isTerminal) return null
        val legal = state.legalMoves()
        if (legal.isEmpty()) return null
        if (legal.size == 1) return legal.first()

        val player = state.currentPlayer
        return when (difficulty) {
            DifficultyTier.EASY -> {
                EpsilonGreedyPolicy(epsilon = 0.70, random = random).selectMove(state) {
                    minimax.findBestMove(state, player)
                }
            }

            DifficultyTier.MEDIUM -> {
                // Take immediate winning move if available.
                findImmediateWinMove(state, player)?.let { return it }
                // Always block immediate opponent 2-in-a-row win.
                val opponent = TicTacToeState.opponentOf(player)
                findImmediateWinMove(state, opponent)?.let { return it }
                // Otherwise execute suboptimal (random) move 40% of the time.
                EpsilonGreedyPolicy(epsilon = 0.40, random = random).selectMove(state) {
                    minimax.findBestMove(state, player)
                }
            }

            DifficultyTier.HARD -> {
                EpsilonGreedyPolicy(epsilon = 0.10, random = random).selectMove(state) {
                    minimax.findBestMove(state, player)
                }
            }

            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> {
                minimax.findBestMove(state, player)
            }
        }
    }

    /**
     * Returns a legal move that immediately wins for [targetPlayer], or null if none exists.
     */
    fun findImmediateWinMove(state: TicTacToeState, targetPlayer: Int): Int? {
        val board = state.board
        for (line in TicTacToeState.WIN_LINES) {
            val a = line[0]
            val b = line[1]
            val c = line[2]
            val values = listOf(board[a], board[b], board[c])
            val playerCount = values.count { it == targetPlayer }
            val emptyCount = values.count { it == TicTacToeState.EMPTY }
            if (playerCount == 2 && emptyCount == 1) {
                return line.first { board[it] == TicTacToeState.EMPTY }
            }
        }
        return null
    }

    /**
     * Computes session match score recorded when a game completes.
     */
    fun matchScore(winner: Int?, difficulty: DifficultyTier, vsBot: Boolean): Long {
        if (!vsBot) {
            return if (winner != null) 100L else 50L
        }
        val winBase = when (difficulty) {
            DifficultyTier.EASY -> 100L
            DifficultyTier.MEDIUM -> 200L
            DifficultyTier.HARD -> 350L
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> 600L
        }
        return when (winner) {
            TicTacToeState.PLAYER_X -> winBase
            null -> (winBase / 4L).coerceAtLeast(25L) // Draw bonus
            else -> 0L
        }
    }
}
