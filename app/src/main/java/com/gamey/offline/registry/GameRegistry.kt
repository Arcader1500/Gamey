package com.gamey.offline.registry

import com.gamey.offline.games.arcade.snake.SnakeGame
import com.gamey.offline.games.board.tictactoe.TicTacToeGame
import com.gamey.offline.games.cards.solitaire.SolitaireGame
import com.gamey.offline.games.logic.sudoku.SudokuGame

/**
 * Central plugin registry of all offline mini-games bundled in Gamey.
 * Adding a new game only requires implementing [MiniGame] and appending it to [games].
 */
object GameRegistry {
    val games: List<MiniGame> = listOf(
        SudokuGame,
        TicTacToeGame,
        SnakeGame,
        SolitaireGame
    )

    fun findById(id: String): MiniGame? = games.firstOrNull { it.id == id }

    fun filterByCategory(category: GameCategory?): List<MiniGame> {
        return if (category == null) games else games.filter { it.category == category }
    }

    fun availableCategories(): List<GameCategory> {
        return games.map { it.category }.distinct()
    }
}
