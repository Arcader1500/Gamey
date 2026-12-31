package com.gamey.offline.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.GameCategory
import com.gamey.offline.registry.MiniGame

/**
 * Minimalist catalog home screen featuring a pinned top bar with inline search,
 * pill category filters, and an adaptive grid of clean game cards.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    games: List<MiniGame>,
    savedGameIds: Set<String>,
    lastDifficultyProvider: (gameId: String) -> DifficultyTier?,
    lastVsBotProvider: (gameId: String) -> Boolean?,
    onSaveLaunchPreference: (gameId: String, difficulty: DifficultyTier, vsBot: Boolean) -> Unit,
    onClearSavedState: (gameId: String) -> Unit,
    onOpenSettings: () -> Unit,
    onLaunchGame: (game: MiniGame, difficulty: DifficultyTier, vsBot: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<GameCategory?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingGame by remember { mutableStateOf<MiniGame?>(null) }

    val focusRequester = remember { FocusRequester() }
    val haptics = LocalGameHaptics.current

    val availableCategories = remember(games) {
        games.map { it.category }.distinct()
    }
    val visibleGames = remember(games, selectedCategory, searchQuery) {
        val trimmed = searchQuery.trim()
        games.filter { game ->
            val matchesCategory = selectedCategory == null || game.category == selectedCategory
            val matchesQuery = trimmed.isEmpty() ||
                game.title.contains(trimmed, ignoreCase = true) ||
                game.category.displayName.contains(trimmed, ignoreCase = true) ||
                game.category.shortLabel.contains(trimmed, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            focusRequester.requestFocus()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                title = {
                    if (searchExpanded) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search games",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onBackground
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                            )
                        }
                    } else {
                        Text(
                            text = "Games",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                },
                actions = {
                    if (searchExpanded) {
                        IconButton(
                            onClick = {
                                if (searchQuery.isNotEmpty()) {
                                    searchQuery = ""
                                } else {
                                    searchExpanded = false
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close search"
                            )
                        }
                    } else {
                        IconButton(onClick = { searchExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search games"
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            CategoryFilterRow(
                categories = availableCategories,
                selected = selectedCategory,
                onSelect = { category ->
                    haptics.moveSnap()
                    selectedCategory = category
                }
            )

            if (visibleGames.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No matching games found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 24.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = visibleGames, key = { it.id }) { game ->
                        GameGridCard(
                            game = game,
                            inProgress = game.id in savedGameIds,
                            onClick = {
                                haptics.moveSnap()
                                pendingGame = game
                            }
                        )
                    }
                }
            }
        }
    }

    pendingGame?.let { game ->
        val hasSavedState = game.id in savedGameIds
        PreGameSheet(
            game = game,
            lastDifficulty = lastDifficultyProvider(game.id),
            lastVsBot = lastVsBotProvider(game.id),
            hasSavedState = hasSavedState,
            onDismiss = { pendingGame = null },
            onSaveLaunchPreference = { difficulty, vsBot ->
                onSaveLaunchPreference(game.id, difficulty, vsBot)
            },
            onLaunch = { difficulty, vsBot, startNew ->
                if (startNew && hasSavedState) {
                    onClearSavedState(game.id)
                }
                pendingGame = null
                onLaunchGame(game, difficulty, vsBot)
            }
        )
    }
}

@Composable
private fun CategoryFilterRow(
    categories: List<GameCategory>,
    selected: GameCategory?,
    onSelect: (GameCategory?) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = {
                    Text(
                        text = "All",
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                shape = PillShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected == null,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )
        }
        items(categories) { category ->
            val isSelected = selected == category
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(if (isSelected) null else category) },
                label = {
                    Text(
                        text = category.shortLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                shape = PillShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )
        }
    }
}

@Composable
private fun GameGridCard(
    game: MiniGame,
    inProgress: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalGamePalette.current
    val accent = categoryAccentColor(game.category, palette)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(GameCardShape)
            .clickable(onClick = onClick),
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = gameCategoryIcon(game.category),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = game.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (inProgress) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "In Progress",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

internal fun gameCategoryIcon(category: GameCategory): ImageVector = when (category) {
    GameCategory.LOGIC_GRID -> Icons.Rounded.GridOn
    GameCategory.SORTING_SPATIAL -> Icons.Rounded.Extension
    GameCategory.MERGE_FALLING -> Icons.Rounded.AutoAwesomeMotion
    GameCategory.BOARD_STRATEGY -> Icons.Rounded.Psychology
    GameCategory.CARD_DICE -> Icons.Rounded.Style
    GameCategory.WORD_MEMORY -> Icons.Rounded.TextFields
    GameCategory.ARCADE_PHYSICS -> Icons.Rounded.Bolt
}
