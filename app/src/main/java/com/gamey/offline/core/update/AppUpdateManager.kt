package com.gamey.offline.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Checks GitHub Releases for a newer APK build, downloads it into the app cache,
 * and launches the system package installer using a [FileProvider] URI.
 */
class AppUpdateManager(
    private val context: Context,
    private val owner: String = GITHUB_OWNER,
    private val repo: String = GITHUB_REPO
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    val currentVersion: String
        get() = try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "0.0.0"
        } catch (_: Exception) {
            "0.0.0"
        }

    suspend fun checkForUpdates() {
        if (_state.value is UpdateState.Checking || _state.value is UpdateState.Downloading) return
        _state.value = UpdateState.Checking

        val result = withContext(Dispatchers.IO) {
            try {
                val url = URL("https://api.github.com/repos/$owner/$repo/releases/latest")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Gamey-Android/$currentVersion")
                }

                try {
                    val code = conn.responseCode
                    if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                        return@withContext UpdateState.UpToDate(currentVersion)
                    }
                    if (code !in 200..299) {
                        return@withContext UpdateState.Error("Unable to check for updates (HTTP $code).")
                    }

                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val release = parseRelease(body)
                    if (VersionComparator.isNewerVersion(release.tagName, currentVersion)) {
                        UpdateState.UpdateAvailable(release, currentVersion)
                    } else {
                        UpdateState.UpToDate(currentVersion)
                    }
                } finally {
                    conn.disconnect()
                }
            } catch (e: Exception) {
                UpdateState.Error(e.message?.takeIf { it.isNotBlank() } ?: "Could not reach GitHub Releases.")
            }
        }

        _state.value = result
    }

    suspend fun downloadAndInstall(release: GitHubRelease) {
        val asset = release.apkAsset
        if (asset == null) {
            _state.value = UpdateState.Error("This release does not include an APK download.")
            return
        }

        _state.value = UpdateState.Downloading(
            release = release,
            downloadedBytes = 0L,
            totalBytes = asset.sizeBytes
        )

        val downloadedFile = withContext(Dispatchers.IO) {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Clear older cached APKs before downloading the new one.
            updatesDir.listFiles()?.forEach { it.delete() }

            val safeFileName = asset.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val targetFile = File(updatesDir, safeFileName)
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(asset.downloadUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("User-Agent", "Gamey-Android/$currentVersion")
                }

                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("Download failed (HTTP $code).")
                }

                val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: asset.sizeBytes
                var downloadedBytes = 0L
                var lastEmitTime = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= PROGRESS_THROTTLE_MS || downloadedBytes == totalBytes) {
                                lastEmitTime = now
                                _state.value = UpdateState.Downloading(
                                    release = release,
                                    downloadedBytes = downloadedBytes,
                                    totalBytes = totalBytes
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (!targetFile.exists() || targetFile.length() == 0L) {
                    throw IllegalStateException("Downloaded file was empty.")
                }

                Result.success(targetFile)
            } catch (e: Exception) {
                targetFile.delete()
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }

        downloadedFile.fold(
            onSuccess = { apkFile ->
                val needsPermission = !canInstallPackages()
                _state.value = UpdateState.ReadyToInstall(
                    release = release,
                    apkFile = apkFile,
                    needsInstallPermission = needsPermission
                )
                installApk(release, apkFile)
            },
            onFailure = { error ->
                _state.value = UpdateState.Error(
                    error.message?.takeIf { it.isNotBlank() } ?: "Download failed."
                )
            }
        )
    }

    fun installApk(release: GitHubRelease, apkFile: File) {
        if (!apkFile.exists()) {
            _state.value = UpdateState.Error("Update file is missing. Download again.")
            return
        }

        if (!canInstallPackages()) {
            _state.value = UpdateState.ReadyToInstall(
                release = release,
                apkFile = apkFile,
                needsInstallPermission = true
            )
            openInstallPermissionSettings()
            return
        }

        _state.value = UpdateState.ReadyToInstall(
            release = release,
            apkFile = apkFile,
            needsInstallPermission = false
        )

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun resetState() {
        _state.value = UpdateState.Idle
    }

    private fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    private fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun parseRelease(jsonText: String): GitHubRelease {
        val json = JSONObject(jsonText)
        val tagName = json.optString("tag_name", "")
        val name = json.optString("name", tagName).ifBlank { tagName }
        val body = json.optString("body", "").trim()
        val htmlUrl = json.optString("html_url", "")

        var chosenAsset: ReleaseApkAsset? = null
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val assetJson = assets.optJSONObject(i) ?: continue
                val assetName = assetJson.optString("name", "")
                if (!assetName.endsWith(".apk", ignoreCase = true)) continue
                val downloadUrl = assetJson.optString("browser_download_url", "")
                if (downloadUrl.isBlank()) continue
                val sizeBytes = assetJson.optLong("size", 0L)
                val candidate = ReleaseApkAsset(assetName, downloadUrl, sizeBytes)
                if (chosenAsset == null || assetName.contains("Gamey", ignoreCase = true)) {
                    chosenAsset = candidate
                }
            }
        }

        return GitHubRelease(
            tagName = tagName,
            name = name,
            body = body,
            htmlUrl = htmlUrl,
            apkAsset = chosenAsset
        )
    }

    companion object {
        const val GITHUB_OWNER = "Arcader1500"
        const val GITHUB_REPO = "Gamey"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val DOWNLOAD_READ_TIMEOUT_MS = 60_000
        private const val PROGRESS_THROTTLE_MS = 100L
    }
}
