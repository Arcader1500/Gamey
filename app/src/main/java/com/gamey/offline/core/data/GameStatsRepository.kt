package com.gamey.offline.core.data

import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.flow.StateFlow

/**
 * Aggregated statistics for a single game.
 */
data class GameStats(
    val gameId: String,
    val highScore: Long = 0L,
    val wins: Int = 0,
    val gamesPlayed: Int = 0,
    val lastPlayedEpochMs: Long = 0L,
    val totalTimeSeconds: Long = 0L,
    val bestTimeSeconds: Long? = null,
    val currentStreak: Int = 0
)

/**
 * Persistence contract for game scores, play history, launch preferences,
 * and mid-game serialized snapshots.
 * Currently backed by [OfflineGameStatsStore] (SharedPreferences, zero-KSP),
 * structured for a drop-in Room DAO implementation later.
 */
interface GameStatsRepository {
    val allStats: StateFlow<Map<String, GameStats>>
    val savedGameIds: StateFlow<Set<String>>

    fun getStats(gameId: String): GameStats

    fun getDifficultyHighScore(gameId: String, difficulty: DifficultyTier): Long

    fun recordGameResult(
        gameId: String,
        difficulty: DifficultyTier,
        score: Long,
        won: Boolean,
        durationSeconds: Long = 0L
    )

    fun getLastDifficulty(gameId: String): DifficultyTier?

    fun getLastVsBot(gameId: String): Boolean?

    fun saveLaunchPreference(gameId: String, difficulty: DifficultyTier, vsBot: Boolean)

    fun hasSavedState(gameId: String): Boolean

    fun saveSnapshot(gameId: String, serializedState: String)

    fun loadSnapshot(gameId: String): String?

    fun clearSavedState(gameId: String)

    fun clearAllSavedStates()

    fun clearAll()
}
