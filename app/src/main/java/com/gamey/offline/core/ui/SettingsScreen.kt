package com.gamey.offline.core.ui

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamey.offline.core.data.AppPreferences
import com.gamey.offline.core.data.ThemeMode
import com.gamey.offline.core.update.GitHubRelease
import com.gamey.offline.core.update.UpdateState
import java.io.File
import java.util.Locale

/**
 * Application settings organized into Appearance, Feedback, Statistics,
 * and Data Management sections.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    currentVersion: String,
    updateState: UpdateState,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (GitHubRelease) -> Unit,
    onInstallUpdate: (GitHubRelease, File) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onOpenStatistics: () -> Unit,
    onResetAllSavedStates: () -> Unit,
    onClearAllHistory: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showThemeDialog by remember { mutableStateOf(false) }
    var showResetSessionsDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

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
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            SettingsSectionHeader("Appearance")
            ListItem(
                modifier = Modifier.clickable { showThemeDialog = true },
                headlineContent = { Text("Theme") },
                supportingContent = { Text(preferences.themeMode.label) }
            )
            ListItem(
                headlineContent = { Text("Dynamic Color") },
                supportingContent = {
                    Text(
                        if (supportsDynamicColor) {
                            "Adapt colors from your wallpaper"
                        } else {
                            "Available on Android 12 and later"
                        }
                    )
                },
                trailingContent = {
                    Switch(
                        checked = supportsDynamicColor && preferences.dynamicColorEnabled,
                        enabled = supportsDynamicColor,
                        onCheckedChange = onDynamicColorChange
                    )
                }
            )

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

            SettingsSectionHeader("Feedback")
            ListItem(
                headlineContent = { Text("Haptic Feedback") },
                supportingContent = { Text("Tactile cues for moves and wins") },
                trailingContent = {
                    Switch(
                        checked = preferences.hapticsEnabled,
                        onCheckedChange = onHapticsChange
                    )
                }
            )
            ListItem(
                headlineContent = { Text("Sound Effects") },
                supportingContent = { Text("Audio feedback during play") },
                trailingContent = {
                    Switch(
                        checked = preferences.soundEnabled,
                        onCheckedChange = onSoundChange
                    )
                }
            )

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

            SettingsSectionHeader("Statistics")
            ListItem(
                modifier = Modifier.clickable(onClick = onOpenStatistics),
                headlineContent = { Text("Gameplay Statistics") },
                supportingContent = { Text("View play counts, best scores, and time played") },
                trailingContent = {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

            SettingsSectionHeader("Data Management")
            ListItem(
                modifier = Modifier.clickable { showResetSessionsDialog = true },
                headlineContent = { Text("Reset All In-Progress Sessions") },
                supportingContent = { Text("Discard saved boards across all games") }
            )
            ListItem(
                modifier = Modifier.clickable { showClearHistoryDialog = true },
                headlineContent = {
                    Text(
                        text = "Clear All Gameplay History",
                        color = MaterialTheme.colorScheme.error
                    )
                },
                supportingContent = { Text("Remove all recorded scores, wins, and play time") }
            )

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

            SettingsSectionHeader("App Updates")
            AppUpdatesSection(
                currentVersion = currentVersion,
                updateState = updateState,
                onCheckForUpdates = onCheckForUpdates,
                onDownloadUpdate = onDownloadUpdate,
                onInstallUpdate = onInstallUpdate
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            shape = GameDialogShape,
            title = { Text("Theme") },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onThemeModeChange(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = preferences.themeMode == mode,
                                onClick = {
                                    onThemeModeChange(mode)
                                    showThemeDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showResetSessionsDialog) {
        AlertDialog(
            onDismissRequest = { showResetSessionsDialog = false },
            shape = GameDialogShape,
            title = { Text("Reset In-Progress Sessions?") },
            text = {
                Text(
                    "All saved mid-game boards will be cleared. Your recorded scores and history will stay intact."
                )
            },
            dismissButton = {
                TextButton(onClick = { showResetSessionsDialog = false }) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetAllSavedStates()
                        showResetSessionsDialog = false
                    }
                ) {
                    Text("Reset")
                }
            }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            shape = GameDialogShape,
            title = { Text("Clear Gameplay History?") },
            text = {
                Text(
                    "This permanently removes all recorded plays, wins, high scores, and time played."
                )
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllHistory()
                        showClearHistoryDialog = false
                    }
                ) {
                    Text(
                        text = "Clear",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        )
    }
}

@Composable
private fun AppUpdatesSection(
    currentVersion: String,
    updateState: UpdateState,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (GitHubRelease) -> Unit,
    onInstallUpdate: (GitHubRelease, File) -> Unit
) {
    val isBusy = updateState is UpdateState.Checking || updateState is UpdateState.Downloading

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Version $currentVersion",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when (updateState) {
                        UpdateState.Idle -> "Check GitHub Releases for a newer version"
                        UpdateState.Checking -> "Checking for updates..."
                        is UpdateState.UpToDate -> "You are on the latest version"
                        is UpdateState.UpdateAvailable -> "Version ${updateState.release.tagName} is available"
                        is UpdateState.Downloading -> "Downloading ${updateState.release.tagName}..."
                        is UpdateState.ReadyToInstall -> {
                            if (updateState.needsInstallPermission) {
                                "Allow installing updates, then tap Install Update"
                            } else {
                                "${updateState.release.tagName} is ready to install"
                            }
                        }
                        is UpdateState.Error -> updateState.message
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (updateState is UpdateState.Error) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            if (updateState is UpdateState.Checking) {
                Spacer(modifier = Modifier.width(12.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp
                )
            }
        }

        when (updateState) {
            is UpdateState.UpdateAvailable -> {
                val release = updateState.release
                val sizeLabel = release.apkAsset?.sizeBytes
                    ?.takeIf { it > 0L }
                    ?.let { " • ${formatBytes(it)}" }
                    .orEmpty()

                Surface(
                    shape = GameCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${release.name}$sizeLabel",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (release.body.isNotBlank()) {
                            Text(
                                text = release.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onDownloadUpdate(release) },
                                enabled = release.apkAsset != null,
                                shape = PillShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Download & Install")
                            }
                            OutlinedButton(
                                onClick = onCheckForUpdates,
                                shape = PillShape
                            ) {
                                Text("Recheck")
                            }
                        }
                    }
                }
            }

            is UpdateState.Downloading -> {
                val progress = if (updateState.totalBytes > 0L) {
                    (updateState.downloadedBytes.toFloat() / updateState.totalBytes.toFloat())
                        .coerceIn(0f, 1f)
                } else {
                    null
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    val progressText = if (updateState.totalBytes > 0L) {
                        "${formatBytes(updateState.downloadedBytes)} / ${formatBytes(updateState.totalBytes)}"
                    } else {
                        formatBytes(updateState.downloadedBytes)
                    }
                    Text(
                        text = progressText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            is UpdateState.ReadyToInstall -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { onInstallUpdate(updateState.release, updateState.apkFile) },
                        shape = PillShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Install Update")
                    }
                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        shape = PillShape
                    ) {
                        Text("Check Again")
                    }
                }
            }

            else -> {
                OutlinedButton(
                    onClick = onCheckForUpdates,
                    enabled = !isBusy,
                    shape = PillShape
                ) {
                    Text(
                        if (updateState is UpdateState.Error) "Retry Update Check"
                        else "Check for Updates"
                    )
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
    )
}
