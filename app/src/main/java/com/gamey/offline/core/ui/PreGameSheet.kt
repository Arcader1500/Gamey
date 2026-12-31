package com.gamey.offline.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.gamey.offline.registry.DifficultyTier
import com.gamey.offline.registry.MiniGame

/**
 * Unified pre-game launch sheet showing rules summary, optional mode selection,
 * difficulty tiers, and primary play/resume actions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PreGameSheet(
    game: MiniGame,
    lastDifficulty: DifficultyTier?,
    lastVsBot: Boolean?,
    hasSavedState: Boolean,
    onDismiss: () -> Unit,
    onSaveLaunchPreference: (difficulty: DifficultyTier, vsBot: Boolean) -> Unit,
    onLaunch: (difficulty: DifficultyTier, vsBot: Boolean, startNew: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = LocalGamePalette.current
    val accent = categoryAccentColor(game.category, palette)
    val haptics = LocalGameHaptics.current

    var selectedDifficulty by remember(game.id) {
        val preferred = lastDifficulty?.takeIf { it in game.supportedDifficulties }
        val fallback = game.supportedDifficulties.firstOrNull { it == DifficultyTier.MEDIUM }
            ?: game.supportedDifficulties.first()
        mutableStateOf(preferred ?: fallback)
    }
    var vsBot by remember(game.id) {
        val initial = when {
            game.supportsVsBot && game.supportsLocal2P -> lastVsBot ?: true
            game.supportsVsBot -> true
            else -> false
        }
        mutableStateOf(initial)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PreGameSheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = gameCategoryIcon(game.category),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = game.category.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (game.rulesSummary.isNotBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = game.rulesSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (game.supportsVsBot && game.supportsLocal2P) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Players",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = vsBot,
                        onClick = {
                            haptics.moveSnap()
                            vsBot = true
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        label = { Text("Vs. Bot") }
                    )
                    SegmentedButton(
                        selected = !vsBot,
                        onClick = {
                            haptics.moveSnap()
                            vsBot = false
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        label = { Text("Pass & Play") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Difficulty",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            val tiers = game.supportedDifficulties
            if (tiers.size <= 3) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tiers.forEachIndexed { index, tier ->
                        SegmentedButton(
                            selected = tier == selectedDifficulty,
                            onClick = {
                                haptics.moveSnap()
                                selectedDifficulty = tier
                            },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = tiers.size
                            ),
                            label = { Text(tier.displayName) }
                        )
                    }
                }
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tiers.forEach { tier ->
                        val isSelected = tier == selectedDifficulty
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptics.moveSnap()
                                selectedDifficulty = tier
                            },
                            label = {
                                Text(
                                    text = tier.displayName,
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

            Spacer(modifier = Modifier.height(24.dp))

            val effectiveVsBot = vsBot && game.supportsVsBot
            if (hasSavedState) {
                Button(
                    onClick = {
                        haptics.moveSnap()
                        onSaveLaunchPreference(selectedDifficulty, effectiveVsBot)
                        onLaunch(selectedDifficulty, effectiveVsBot, false)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = "Resume",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        haptics.moveSnap()
                        onSaveLaunchPreference(selectedDifficulty, effectiveVsBot)
                        onLaunch(selectedDifficulty, effectiveVsBot, true)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = PillShape
                ) {
                    Text(
                        text = "New Game",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                Button(
                    onClick = {
                        haptics.moveSnap()
                        onSaveLaunchPreference(selectedDifficulty, effectiveVsBot)
                        onLaunch(selectedDifficulty, effectiveVsBot, true)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = "Play",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
