package com.gamey.offline.core.data

import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.flow.StateFlow

/**
 * Aggregated offline statistics for a single game (or per difficulty tier).
 */
data class GameStats(
    val gameId: String,
    val highScore: Long = 0L,
    val wins: Int = 0,
    val gamesPlayed: Int = 0,
    val lastPlayedEpochMs: Long = 0L
)

/**
 * Clean persistence contract for offline game scores and progress.
 * Currently backed by [OfflineGameStatsStore] (SharedPreferences, zero-KSP),
 * and intentionally structured for a drop-in Room DAO implementation later.
 */
interface GameStatsRepository {
    val allStats: StateFlow<Map<String, GameStats>>

    fun getStats(gameId: String): GameStats

    fun getDifficultyHighScore(gameId: String, difficulty: DifficultyTier): Long

    fun recordGameResult(
        gameId: String,
        difficulty: DifficultyTier,
        score: Long,
        won: Boolean
    )

    fun clearAll()
}
