package com.gamey.offline

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import com.gamey.offline.core.ui.GameyTheme
import com.gamey.offline.core.ui.HomeScreen
import com.gamey.offline.core.ui.SettingsScreen
import com.gamey.offline.core.ui.StatisticsScreen
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameRegistry

private sealed interface AppDestination {
    data object Home : AppDestination
    data class ActiveGame(
        val gameId: String,
        val difficulty: DifficultyTier,
        val vsBot: Boolean,
        val startedAtMs: Long
    ) : AppDestination
    data object Settings : AppDestination
    data object Statistics : AppDestination
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as GameyApp
        val statsRepository = app.statsRepository
        val preferencesRepository = app.preferencesRepository
        val updateManager = app.updateManager

        setContent {
            val preferences by preferencesRepository.preferences.collectAsState()
            val statsMap by statsRepository.allStats.collectAsState()
            val savedGameIds by statsRepository.savedGameIds.collectAsState()
            val updateState by updateManager.state.collectAsState()
            val scope = rememberCoroutineScope()

            var destination by remember { mutableStateOf<AppDestination>(AppDestination.Home) }

            GameyTheme(
                themeMode = preferences.themeMode,
                dynamicColor = preferences.dynamicColorEnabled,
                hapticsEnabled = preferences.hapticsEnabled
            ) {
                when (val current = destination) {
                    is AppDestination.ActiveGame -> {
                        val activeGame = GameRegistry.findById(current.gameId)
                        if (activeGame == null) {
                            destination = AppDestination.Home
                        } else {
                            var sessionStartMs by remember(current.gameId, current.startedAtMs) {
                                mutableLongStateOf(current.startedAtMs)
                            }
                            BackHandler {
                                destination = AppDestination.Home
                            }
                            Surface(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .safeDrawingPadding()
                                ) {
                                    activeGame.GameScreen(
                                        difficulty = current.difficulty,
                                        vsBot = current.vsBot,
                                        onExit = { destination = AppDestination.Home },
                                        onScoreRecorded = { score, won ->
                                            val now = System.currentTimeMillis()
                                            val durationSeconds = ((now - sessionStartMs) / 1000L)
                                                .coerceAtLeast(0L)
                                            sessionStartMs = now
                                            statsRepository.recordGameResult(
                                                gameId = activeGame.id,
                                                difficulty = current.difficulty,
                                                score = score,
                                                won = won,
                                                durationSeconds = durationSeconds
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    AppDestination.Statistics -> {
                        BackHandler {
                            destination = AppDestination.Settings
                        }
                        StatisticsScreen(
                            games = GameRegistry.games,
                            statsMap = statsMap,
                            onBack = { destination = AppDestination.Settings }
                        )
                    }

                    AppDestination.Settings -> {
                        BackHandler {
                            destination = AppDestination.Home
                        }
                        SettingsScreen(
                            preferences = preferences,
                            currentVersion = updateManager.currentVersion,
                            updateState = updateState,
                            onCheckForUpdates = {
                                scope.launch { updateManager.checkForUpdates() }
                            },
                            onDownloadUpdate = { release ->
                                scope.launch { updateManager.downloadAndInstall(release) }
                            },
                            onInstallUpdate = { release, apkFile ->
                                updateManager.installApk(release, apkFile)
                            },
                            onThemeModeChange = { preferencesRepository.setThemeMode(it) },
                            onDynamicColorChange = { preferencesRepository.setDynamicColorEnabled(it) },
                            onHapticsChange = { preferencesRepository.setHapticsEnabled(it) },
                            onSoundChange = { preferencesRepository.setSoundEnabled(it) },
                            onOpenStatistics = { destination = AppDestination.Statistics },
                            onResetAllSavedStates = { statsRepository.clearAllSavedStates() },
                            onClearAllHistory = { statsRepository.clearAll() },
                            onBack = { destination = AppDestination.Home }
                        )
                    }

                    AppDestination.Home -> {
                        HomeScreen(
                            games = GameRegistry.games,
                            savedGameIds = savedGameIds,
                            lastDifficultyProvider = { gameId ->
                                statsRepository.getLastDifficulty(gameId)
                            },
                            lastVsBotProvider = { gameId ->
                                statsRepository.getLastVsBot(gameId)
                            },
                            onSaveLaunchPreference = { gameId, difficulty, vsBot ->
                                statsRepository.saveLaunchPreference(gameId, difficulty, vsBot)
                            },
                            onClearSavedState = { gameId ->
                                statsRepository.clearSavedState(gameId)
                            },
                            onOpenSettings = { destination = AppDestination.Settings },
                            onLaunchGame = { game, difficulty, vsBot ->
                                destination = AppDestination.ActiveGame(
                                    gameId = game.id,
                                    difficulty = difficulty,
                                    vsBot = vsBot,
                                    startedAtMs = System.currentTimeMillis()
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
