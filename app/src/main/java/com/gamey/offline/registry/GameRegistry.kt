package com.gamey.offline.registry

import com.gamey.offline.games.arcade.flappyjump.FlappyJumpGame
import com.gamey.offline.games.arcade.pingpong.PingPongGame
import com.gamey.offline.games.arcade.pool.PoolGame
import com.gamey.offline.games.arcade.snake.SnakeGame
import com.gamey.offline.games.board.fourinarow.FourInARowGame
import com.gamey.offline.games.board.mahjong.MahjongGame
import com.gamey.offline.games.board.reversi.ReversiGame
import com.gamey.offline.games.board.tictactoe.TicTacToeGame
import com.gamey.offline.games.cards.solitaire.SolitaireGame
import com.gamey.offline.games.falling.fruitmerge.FruitMergeGame
import com.gamey.offline.games.falling.numbermerge.NumberMergeGame
import com.gamey.offline.games.falling.numberslide.NumberSlideGame
import com.gamey.offline.games.falling.tetris.TetrisGame
import com.gamey.offline.games.logic.minesweeper.MinesweeperGame
import com.gamey.offline.games.logic.pointers.PointersGame
import com.gamey.offline.games.logic.slidingpuzzle.SlidingPuzzleGame
import com.gamey.offline.games.logic.sudoku.SudokuGame
import com.gamey.offline.games.spatial.escape.EscapeGame
import com.gamey.offline.games.spatial.mazepaint.MazePaintGame
import com.gamey.offline.games.spatial.watersort.WaterSortGame
import com.gamey.offline.games.word.memory.MemoryGame
import com.gamey.offline.games.word.wordfinder.WordFinderGame
import com.gamey.offline.games.word.wordguess.WordGuessGame

/**
 * Central plugin registry of all offline mini-games bundled in Gamey.
 * Adding a new game only requires implementing [MiniGame] and appending it to [games].
 */
object GameRegistry {
    val games: List<MiniGame> = listOf(
        // Logic & Grid
        SudokuGame,
        MinesweeperGame,
        SlidingPuzzleGame,
        PointersGame,
        // Sorting & Spatial
        WaterSortGame,
        MazePaintGame,
        EscapeGame,
        // Merge & Falling-Block
        NumberSlideGame,
        NumberMergeGame,
        FruitMergeGame,
        TetrisGame,
        // Board & Strategy
        TicTacToeGame,
        FourInARowGame,
        ReversiGame,
        MahjongGame,
        // Card & Dice
        SolitaireGame,
        // Word & Memory
        MemoryGame,
        WordFinderGame,
        WordGuessGame,
        // Arcade & Physics
        SnakeGame,
        FlappyJumpGame,
        PoolGame,
        PingPongGame
    )

    fun findById(id: String): MiniGame? = games.firstOrNull { it.id == id }

    fun filterByCategory(category: GameCategory?): List<MiniGame> {
        return if (category == null) games else games.filter { it.category == category }
    }

    fun availableCategories(): List<GameCategory> {
        return games.map { it.category }.distinct()
    }
}
