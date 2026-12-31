package com.gamey.offline.core.data

import android.content.Context
import android.content.SharedPreferences
import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Zero-KSP, 100% offline SharedPreferences-backed implementation of [GameStatsRepository].
 * Keys follow a deterministic flat namespace so they can be migrated 1:1 into a Room
 * `game_stats` table when cross-session analytics or replays are added.
 */
class OfflineGameStatsStore(context: Context) : GameStatsRepository {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _allStats = MutableStateFlow(loadAllStats())
    override val allStats: StateFlow<Map<String, GameStats>> = _allStats.asStateFlow()

    override fun getStats(gameId: String): GameStats {
        return _allStats.value[gameId] ?: GameStats(gameId = gameId)
    }

    override fun getDifficultyHighScore(gameId: String, difficulty: DifficultyTier): Long {
        return prefs.getLong(difficultyScoreKey(gameId, difficulty), 0L)
    }

    override fun recordGameResult(
        gameId: String,
        difficulty: DifficultyTier,
        score: Long,
        won: Boolean
    ) {
        val current = getStats(gameId)
        val newHighScore = maxOf(current.highScore, score)
        val newDiffHighScore = maxOf(getDifficultyHighScore(gameId, difficulty), score)
        val newWins = current.wins + if (won) 1 else 0
        val newPlayed = current.gamesPlayed + 1
        val now = System.currentTimeMillis()

        val knownIds = (prefs.getStringSet(KEY_GAME_IDS, emptySet()) ?: emptySet()) + gameId

        prefs.edit()
            .putStringSet(KEY_GAME_IDS, knownIds)
            .putLong(highScoreKey(gameId), newHighScore)
            .putInt(winsKey(gameId), newWins)
            .putInt(playedKey(gameId), newPlayed)
            .putLong(lastPlayedKey(gameId), now)
            .putLong(difficultyScoreKey(gameId, difficulty), newDiffHighScore)
            .apply()

        val updated = GameStats(
            gameId = gameId,
            highScore = newHighScore,
            wins = newWins,
            gamesPlayed = newPlayed,
            lastPlayedEpochMs = now
        )
        _allStats.value = _allStats.value + (gameId to updated)
    }

    override fun clearAll() {
        prefs.edit().clear().apply()
        _allStats.value = emptyMap()
    }

    private fun loadAllStats(): Map<String, GameStats> {
        val ids = prefs.getStringSet(KEY_GAME_IDS, emptySet()) ?: emptySet()
        return ids.associateWith { id ->
            GameStats(
                gameId = id,
                highScore = prefs.getLong(highScoreKey(id), 0L),
                wins = prefs.getInt(winsKey(id), 0),
                gamesPlayed = prefs.getInt(playedKey(id), 0),
                lastPlayedEpochMs = prefs.getLong(lastPlayedKey(id), 0L)
            )
        }
    }

    private fun highScoreKey(gameId: String) = "${PREFIX}${gameId}_high_score"
    private fun winsKey(gameId: String) = "${PREFIX}${gameId}_wins"
    private fun playedKey(gameId: String) = "${PREFIX}${gameId}_played"
    private fun lastPlayedKey(gameId: String) = "${PREFIX}${gameId}_last_played"
    private fun difficultyScoreKey(gameId: String, difficulty: DifficultyTier) =
        "${PREFIX}${gameId}_diff_${difficulty.name}_high_score"

    companion object {
        private const val PREFS_NAME = "gamey_offline_stats"
        private const val PREFIX = "game_"
        private const val KEY_GAME_IDS = "registered_game_ids"
    }
}
