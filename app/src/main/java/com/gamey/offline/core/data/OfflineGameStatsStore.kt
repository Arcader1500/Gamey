package com.gamey.offline.core.data

import android.content.Context
import android.content.SharedPreferences
import com.gamey.offline.registry.DifficultyTier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Zero-KSP SharedPreferences-backed implementation of [GameStatsRepository].
 * Keys follow a deterministic flat namespace so they can be migrated 1:1 into a Room
 * database when cross-session analytics or replays are added.
 */
class OfflineGameStatsStore(context: Context) : GameStatsRepository {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _allStats = MutableStateFlow(loadAllStats())
    override val allStats: StateFlow<Map<String, GameStats>> = _allStats.asStateFlow()

    private val _savedGameIds = MutableStateFlow(loadSavedGameIds())
    override val savedGameIds: StateFlow<Set<String>> = _savedGameIds.asStateFlow()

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
        won: Boolean,
        durationSeconds: Long
    ) {
        val current = getStats(gameId)
        val safeDuration = durationSeconds.coerceAtLeast(0L)
        val newHighScore = maxOf(current.highScore, score)
        val newDiffHighScore = maxOf(getDifficultyHighScore(gameId, difficulty), score)
        val newWins = current.wins + if (won) 1 else 0
        val newPlayed = current.gamesPlayed + 1
        val newTotalTime = current.totalTimeSeconds + safeDuration
        val newBestTime = if (won && safeDuration > 0L) {
            current.bestTimeSeconds?.let { minOf(it, safeDuration) } ?: safeDuration
        } else {
            current.bestTimeSeconds
        }
        val newStreak = if (won) current.currentStreak + 1 else 0
        val now = System.currentTimeMillis()

        val knownIds = ((prefs.getStringSet(KEY_GAME_IDS, emptySet()) ?: emptySet()) + gameId).toSet()

        val editor = prefs.edit()
            .putStringSet(KEY_GAME_IDS, knownIds)
            .putLong(highScoreKey(gameId), newHighScore)
            .putInt(winsKey(gameId), newWins)
            .putInt(playedKey(gameId), newPlayed)
            .putLong(lastPlayedKey(gameId), now)
            .putLong(totalTimeKey(gameId), newTotalTime)
            .putInt(streakKey(gameId), newStreak)
            .putLong(difficultyScoreKey(gameId, difficulty), newDiffHighScore)

        if (newBestTime != null) {
            editor.putLong(bestTimeKey(gameId), newBestTime)
        }
        editor.apply()

        val updated = GameStats(
            gameId = gameId,
            highScore = newHighScore,
            wins = newWins,
            gamesPlayed = newPlayed,
            lastPlayedEpochMs = now,
            totalTimeSeconds = newTotalTime,
            bestTimeSeconds = newBestTime,
            currentStreak = newStreak
        )
        _allStats.value = _allStats.value + (gameId to updated)
    }

    override fun getLastDifficulty(gameId: String): DifficultyTier? {
        val raw = prefs.getString(lastDifficultyKey(gameId), null) ?: return null
        return DifficultyTier.entries.firstOrNull { it.name == raw }
    }

    override fun getLastVsBot(gameId: String): Boolean? {
        val key = lastVsBotKey(gameId)
        return if (prefs.contains(key)) prefs.getBoolean(key, true) else null
    }

    override fun saveLaunchPreference(gameId: String, difficulty: DifficultyTier, vsBot: Boolean) {
        prefs.edit()
            .putString(lastDifficultyKey(gameId), difficulty.name)
            .putBoolean(lastVsBotKey(gameId), vsBot)
            .apply()
    }

    override fun hasSavedState(gameId: String): Boolean {
        return gameId in _savedGameIds.value
    }

    override fun saveSnapshot(gameId: String, serializedState: String) {
        val updatedIds = (_savedGameIds.value + gameId).toSet()
        prefs.edit()
            .putString(snapshotKey(gameId), serializedState)
            .putStringSet(KEY_SAVED_GAME_IDS, updatedIds)
            .apply()
        _savedGameIds.value = updatedIds
    }

    override fun loadSnapshot(gameId: String): String? {
        return prefs.getString(snapshotKey(gameId), null)
    }

    override fun clearSavedState(gameId: String) {
        val updatedIds = (_savedGameIds.value - gameId).toSet()
        prefs.edit()
            .remove(snapshotKey(gameId))
            .putStringSet(KEY_SAVED_GAME_IDS, updatedIds)
            .apply()
        _savedGameIds.value = updatedIds
    }

    override fun clearAllSavedStates() {
        val ids = _savedGameIds.value
        val editor = prefs.edit()
        for (id in ids) {
            editor.remove(snapshotKey(id))
        }
        editor.remove(KEY_SAVED_GAME_IDS).apply()
        _savedGameIds.value = emptySet()
    }

    override fun clearAll() {
        val knownIds = prefs.getStringSet(KEY_GAME_IDS, emptySet()) ?: emptySet()
        val editor = prefs.edit()
        for (id in knownIds) {
            editor.remove(highScoreKey(id))
            editor.remove(winsKey(id))
            editor.remove(playedKey(id))
            editor.remove(lastPlayedKey(id))
            editor.remove(totalTimeKey(id))
            editor.remove(bestTimeKey(id))
            editor.remove(streakKey(id))
            for (tier in DifficultyTier.entries) {
                editor.remove(difficultyScoreKey(id, tier))
            }
        }
        editor.remove(KEY_GAME_IDS).apply()
        _allStats.value = emptyMap()
    }

    private fun loadAllStats(): Map<String, GameStats> {
        val ids = prefs.getStringSet(KEY_GAME_IDS, emptySet()) ?: emptySet()
        return ids.associateWith { id ->
            val bestTimeKey = bestTimeKey(id)
            GameStats(
                gameId = id,
                highScore = prefs.getLong(highScoreKey(id), 0L),
                wins = prefs.getInt(winsKey(id), 0),
                gamesPlayed = prefs.getInt(playedKey(id), 0),
                lastPlayedEpochMs = prefs.getLong(lastPlayedKey(id), 0L),
                totalTimeSeconds = prefs.getLong(totalTimeKey(id), 0L),
                bestTimeSeconds = if (prefs.contains(bestTimeKey)) prefs.getLong(bestTimeKey, 0L) else null,
                currentStreak = prefs.getInt(streakKey(id), 0)
            )
        }
    }

    private fun loadSavedGameIds(): Set<String> {
        return (prefs.getStringSet(KEY_SAVED_GAME_IDS, emptySet()) ?: emptySet())
            .filter { prefs.contains(snapshotKey(it)) }
            .toSet()
    }

    private fun highScoreKey(gameId: String) = "${PREFIX}${gameId}_high_score"
    private fun winsKey(gameId: String) = "${PREFIX}${gameId}_wins"
    private fun playedKey(gameId: String) = "${PREFIX}${gameId}_played"
    private fun lastPlayedKey(gameId: String) = "${PREFIX}${gameId}_last_played"
    private fun totalTimeKey(gameId: String) = "${PREFIX}${gameId}_total_time_s"
    private fun bestTimeKey(gameId: String) = "${PREFIX}${gameId}_best_time_s"
    private fun streakKey(gameId: String) = "${PREFIX}${gameId}_streak"
    private fun difficultyScoreKey(gameId: String, difficulty: DifficultyTier) =
        "${PREFIX}${gameId}_diff_${difficulty.name}_high_score"

    private fun lastDifficultyKey(gameId: String) = "${PREF_PREFIX}${gameId}_last_difficulty"
    private fun lastVsBotKey(gameId: String) = "${PREF_PREFIX}${gameId}_last_vs_bot"
    private fun snapshotKey(gameId: String) = "${SNAPSHOT_PREFIX}${gameId}"

    companion object {
        private const val PREFS_NAME = "gamey_offline_stats"
        private const val PREFIX = "game_"
        private const val PREF_PREFIX = "launch_pref_"
        private const val SNAPSHOT_PREFIX = "snapshot_"
        private const val KEY_GAME_IDS = "registered_game_ids"
        private const val KEY_SAVED_GAME_IDS = "saved_game_ids"
    }
}
