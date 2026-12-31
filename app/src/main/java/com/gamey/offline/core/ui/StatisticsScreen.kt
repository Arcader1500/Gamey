package com.gamey.offline.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gamey.offline.core.data.GameStats
import com.gamey.offline.registry.MiniGame

/**
 * Detailed gameplay statistics sub-surface accessed from Settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    games: List<MiniGame>,
    statsMap: Map<String, GameStats>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalPlays = remember(statsMap) { statsMap.values.sumOf { it.gamesPlayed } }
    val totalTimeSeconds = remember(statsMap) { statsMap.values.sumOf { it.totalTimeSeconds } }
    val exploredCount = remember(games, statsMap) {
        games.count { (statsMap[it.id]?.gamesPlayed ?: 0) > 0 }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Text(
                        text = "Gameplay Statistics",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OverviewSummaryCard(
                    totalPlays = totalPlays,
                    totalTimeSeconds = totalTimeSeconds,
                    exploredCount = exploredCount,
                    totalGames = games.size
                )
            }

            item {
                Text(
                    text = "By Game",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
                )
            }

            items(items = games, key = { it.id }) { game ->
                val stats = statsMap[game.id] ?: GameStats(gameId = game.id)
                GameStatRow(game = game, stats = stats)
            }
        }
    }
}

@Composable
private fun OverviewSummaryCard(
    totalPlays: Int,
    totalTimeSeconds: Long,
    exploredCount: Int,
    totalGames: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GameCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OverviewMetric(label = "Total Plays", value = totalPlays.toString())
            OverviewMetric(label = "Time Played", value = formatDuration(totalTimeSeconds))
            OverviewMetric(label = "Explored", value = "$exploredCount / $totalGames")
        }
    }
}

@Composable
private fun OverviewMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GameStatRow(
    game: MiniGame,
    stats: GameStats
) {
    val winRate = if (stats.gamesPlayed > 0) {
        ((stats.wins.toFloat() / stats.gamesPlayed) * 100f).toInt()
    } else {
        null
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = GameCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${stats.gamesPlayed} ${if (stats.gamesPlayed == 1) "play" else "plays"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (stats.gamesPlayed > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatDetail(
                        label = "Wins",
                        value = if (winRate != null) "${stats.wins} ($winRate%)" else stats.wins.toString()
                    )
                    StatDetail(
                        label = "Best Score",
                        value = if (stats.highScore > 0L) stats.highScore.toString() else "—"
                    )
                    stats.bestTimeSeconds?.let { bestTime ->
                        StatDetail(
                            label = "Best Time",
                            value = formatClockTime(bestTime)
                        )
                    }
                    if (stats.currentStreak > 0) {
                        StatDetail(
                            label = "Streak",
                            value = stats.currentStreak.toString()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatDetail(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun formatDuration(totalSeconds: Long): String {
    if (totalSeconds <= 0L) return "0m"
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m"
        else -> "<1m"
    }
}

private fun formatClockTime(totalSeconds: Long): String {
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
