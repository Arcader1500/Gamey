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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.gamey.offline.core.ui.GameyTheme
import com.gamey.offline.core.ui.HomeScreen
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameRegistry

private data class ActiveGameSession(
    val gameId: String,
    val difficulty: DifficultyTier,
    val vsBot: Boolean
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val statsRepository = (application as GameyApp).statsRepository

        setContent {
            var isDarkTheme by rememberSaveable { mutableStateOf(true) }
            var activeSession by remember { mutableStateOf<ActiveGameSession?>(null) }
            val statsMap by statsRepository.allStats.collectAsState()

            GameyTheme(darkTheme = isDarkTheme) {
                val session = activeSession
                val activeGame = session?.let { GameRegistry.findById(it.gameId) }

                if (session != null && activeGame != null) {
                    BackHandler {
                        activeSession = null
                    }
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .safeDrawingPadding()
                        ) {
                            activeGame.GameScreen(
                                difficulty = session.difficulty,
                                vsBot = session.vsBot,
                                onExit = { activeSession = null },
                                onScoreRecorded = { score, won ->
                                    statsRepository.recordGameResult(
                                        gameId = activeGame.id,
                                        difficulty = session.difficulty,
                                        score = score,
                                        won = won
                                    )
                                }
                            )
                        }
                    }
                } else {
                    HomeScreen(
                        games = GameRegistry.games,
                        statsMap = statsMap,
                        difficultyHighScoreProvider = { gameId, difficulty ->
                            statsRepository.getDifficultyHighScore(gameId, difficulty)
                        },
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = { isDarkTheme = !isDarkTheme },
                        onLaunchGame = { game, difficulty, vsBot ->
                            activeSession = ActiveGameSession(
                                gameId = game.id,
                                difficulty = difficulty,
                                vsBot = vsBot
                            )
                        }
                    )
                }
            }
        }
    }
}
