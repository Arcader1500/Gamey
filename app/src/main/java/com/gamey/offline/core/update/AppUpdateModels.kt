package com.gamey.offline.core.update

import java.io.File

data class ReleaseApkAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

data class GitHubRelease(
    val tagName: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val apkAsset: ReleaseApkAsset?
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val currentVersion: String) : UpdateState
    data class UpdateAvailable(
        val release: GitHubRelease,
        val currentVersion: String
    ) : UpdateState
    data class Downloading(
        val release: GitHubRelease,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateState
    data class ReadyToInstall(
        val release: GitHubRelease,
        val apkFile: File,
        val needsInstallPermission: Boolean = false
    ) : UpdateState
    data class Error(val message: String) : UpdateState
}

/**
 * Pure-Kotlin semantic version comparator used to compare GitHub release tags
 * (e.g. "v0.2.0", "1.0.1") against the installed app versionName.
 */
object VersionComparator {
    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        val withoutPrefix = if (trimmed.startsWith("v", ignoreCase = true)) {
            trimmed.substring(1)
        } else {
            trimmed
        }
        return withoutPrefix.substringBefore('-').substringBefore('+').trim()
    }

    fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
        val latestParts = parseSegments(latestTag)
        val currentParts = parseSegments(currentVersion)
        if (latestParts.isEmpty()) return false
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    private fun parseSegments(raw: String): List<Int> {
        val normalized = normalize(raw)
        if (normalized.isEmpty()) return emptyList()
        return normalized.split('.')
            .map { part -> part.takeWhile { it.isDigit() } }
            .filter { it.isNotEmpty() }
            .map { it.toIntOrNull() ?: 0 }
    }
}
