package com.gamey.offline.games.spatial.mazepaint

import androidx.compose.runtime.Composable
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

object MazePaintGame : MiniGame {
    override val id: String = "maze_paint"
    override val title: String = "Maze Paint"
    override val subtitle: String = "Slide and paint every floor tile"
    override val category: GameCategory = GameCategory.SORTING_SPATIAL
    override val supportedDifficulties: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD,
        DifficultyTier.EXTRA_HARD
    )
    override val supportsVsBot: Boolean = false
    override val supportsLocal2P: Boolean = false
    override val supportsMidGameSave: Boolean = false
    override val rulesSummary: String =
        "Swipe or tap the directional buttons to slide the roller across the maze. Once moving, you glide straight until you hit a wall, painting every open tile along your path. Cover all floor tiles to complete the level."

    @Composable
    override fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    ) {
        MazePaintScreen(
            difficulty = difficulty,
            onExit = onExit,
            onScoreRecorded = onScoreRecorded
        )
    }
}
