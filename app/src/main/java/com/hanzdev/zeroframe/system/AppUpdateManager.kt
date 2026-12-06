package com.hanzdev.zeroframe.system

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.hanzdev.zeroframe.BuildConfig
import com.hanzdev.zeroframe.R
import com.hanzdev.zeroframe.data.model.AppUpdateInfo
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

sealed class UpdateCheckResult {
    data class UpdateAvailable(
        val info: AppUpdateInfo,
        val requiresForceUpdate: Boolean = false
    ) : UpdateCheckResult()

    data class UpToDate(
        val currentVersion: String,
        val latestRemoteTag: String,
        val remoteInfo: AppUpdateInfo? = null
    ) : UpdateCheckResult()

    data class NoReleaseFound(val repo: String) : UpdateCheckResult()
    data class Error(val repo: String, val reason: String) : UpdateCheckResult()
}

class AppUpdateManager(
    private val context: Context,
    private val thermalNotifier: ThermalAlertNotifier
) {
    private val prefs = context.getSharedPreferences("zeroframe_app_updater", Context.MODE_PRIVATE)

    companion object {
        const val DEFAULT_REPO_SLUG = "hanzcodereal/ZeroFrame"
        private const val HTTP_TIMEOUT_MS = 10_000

        private const val KEY_GITHUB_REPO = "github_repo"
        private const val KEY_GITHUB_REPO_CUSTOM = "github_repo_custom"
        private const val KEY_NOTIFIED_VERSION = "notified_version"
        private const val KEY_DISMISSED_VERSION = "dismissed_version"
    }

    private fun buildRepoSlug(): String =
        normalizeRepoSlug(BuildConfig.DEFAULT_GITHUB_REPO).ifBlank { DEFAULT_REPO_SLUG }

    fun getGitHubRepo(): String {
        val isCustom = prefs.getBoolean(KEY_GITHUB_REPO_CUSTOM, false)
        val saved = prefs.getString(KEY_GITHUB_REPO, "")?.trim().orEmpty()
        if (isCustom && saved.isNotBlank()) return saved
        val buildRepo = buildRepoSlug()
        if (saved != buildRepo) {
            prefs.edit().putString(KEY_GITHUB_REPO, buildRepo).apply()
        }
        return buildRepo
    }

    fun setGitHubRepo(rawInput: String): String {
        val cleaned = normalizeRepoSlug(rawInput)
        if (cleaned.isBlank()) {
            prefs.edit()
                .remove(KEY_GITHUB_REPO)
                .putBoolean(KEY_GITHUB_REPO_CUSTOM, false)
                .remove(KEY_DISMISSED_VERSION)
                .apply()
            return buildRepoSlug()
        }
        prefs.edit()
            .putString(KEY_GITHUB_REPO, cleaned)
            .putBoolean(KEY_GITHUB_REPO_CUSTOM, true)
            .remove(KEY_DISMISSED_VERSION)
            .apply()
        return cleaned
    }

    fun normalizeRepoSlug(rawInput: String): String {
        val trimmed = rawInput.trim()
            .removeSuffix("/")
            .removeSuffix(".git")
            .substringBefore("?")
            .substringBefore("#")
        if (trimmed.isBlank()) return ""
        val afterDomain = trimmed
            .substringAfter("github.com/", trimmed)
            .substringAfter("api.github.com/repos/", trimmed)
            .trim('/')
        val parts = afterDomain.split("/").filter { it.isNotBlank() }
        return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else ""
    }

    fun getCurrentVersionName(): String = BuildConfig.VERSION_NAME

    fun dismissUpdateBanner(version: String) {
        prefs.edit().putString(KEY_DISMISSED_VERSION, version).apply()
    }

    fun isVersionDismissed(version: String): Boolean =
        prefs.getString(KEY_DISMISSED_VERSION, "") == version

    suspend fun checkForUpdatesDetailed(forceNotify: Boolean = false): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val repo = getGitHubRepo()
            try {
                val response = httpGet("https://api.github.com/repos/$repo/releases/latest")
                if (response.first == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext UpdateCheckResult.NoReleaseFound(repo)
                }
                if (response.first != HttpURLConnection.HTTP_OK) {
                    return@withContext UpdateCheckResult.Error(repo, "HTTP ${response.first}")
                }

                val release = JSONObject(response.second)
                val currentVersion = normalizeVersionTag(getCurrentVersionName())
                val latestVersion = normalizeVersionTag(release.str("tag_name"))
                val pageUrl = release.str("html_url").ifBlank { "https://github.com/$repo/releases" }
                val apkUrl = findApkUrl(release.optJSONArray("assets"))

                val updateInfo = AppUpdateInfo(
                    latestVersion = latestVersion.ifBlank { currentVersion },
                    currentVersion = currentVersion,
                    releaseNotes = release.str("body"),
                    downloadUrl = apkUrl.ifBlank { pageUrl },
                    releasePageUrl = pageUrl,
                    repoSlug = repo,
                    publishedAt = release.str("published_at").take(10),
                    minVersion = "",
                    forceUpdate = false
                )

                if (!isRemoteVersionNewer(currentVersion, latestVersion)) {
                    return@withContext UpdateCheckResult.UpToDate(
                        currentVersion = currentVersion,
                        latestRemoteTag = updateInfo.latestVersion,
                        remoteInfo = updateInfo
                    )
                }

                val alreadyNotified = prefs.getString(KEY_NOTIFIED_VERSION, "") == updateInfo.latestVersion
                if (forceNotify || !alreadyNotified) {
                    if (sendUpdateNotification(updateInfo)) {
                        prefs.edit().putString(KEY_NOTIFIED_VERSION, updateInfo.latestVersion).apply()
                    }
                }

                UpdateCheckResult.UpdateAvailable(info = updateInfo)
            } catch (e: Exception) {
                UpdateCheckResult.Error(repo, e.localizedMessage ?: "Network offline")
            }
        }

    private fun httpGet(url: String): Pair<Int, String> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            useCaches = false
            connectTimeout = HTTP_TIMEOUT_MS
            readTimeout = HTTP_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "ZeroFrame-Android/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { input ->
                BufferedReader(InputStreamReader(input)).use { it.readText() }
            }.orEmpty()
            code to body
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    private fun findApkUrl(assets: JSONArray?): String {
        if (assets == null) return ""
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            if (asset.str("name").endsWith(".apk", ignoreCase = true)) {
                return asset.str("browser_download_url")
            }
        }
        return ""
    }

    private fun JSONObject.str(key: String): String =
        if (isNull(key)) "" else optString(key, "").trim()

    fun normalizeVersionTag(rawTag: String): String {
        val trimmed = rawTag.trim()
        val afterPrefix = trimmed
            .removePrefix("ZeroFrame-")
            .removePrefix("zeroframe-")
            .removePrefix("release-")
            .removePrefix("v")
            .removePrefix("V")
            .trim()
        return afterPrefix.ifBlank { trimmed }
    }

    fun compareSemver(v1: String, v2: String): Int {
        val parts1 = parseVersionNumbers(v1)
        val parts2 = parseVersionNumbers(v2)
        if (parts1.isEmpty() && parts2.isEmpty()) return 0
        val maxLen = maxOf(parts1.size, parts2.size)
        for (i in 0 until maxLen) {
            val p1 = parts1.getOrElse(i) { 0 }
            val p2 = parts2.getOrElse(i) { 0 }
            if (p1 != p2) return p1.compareTo(p2)
        }
        return 0
    }

    fun isRemoteVersionNewer(current: String, remote: String): Boolean {
        if (parseVersionNumbers(remote).isEmpty()) return false
        return compareSemver(remote, current) > 0
    }

    private fun parseVersionNumbers(version: String): List<Int> {
        val cleaned = normalizeVersionTag(version)
        return Regex("\\d+").findAll(cleaned)
            .mapNotNull { it.value.toIntOrNull() }
            .toList()
    }

    fun openUpdateDownload(url: String) {
        if (url.isBlank()) return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun openGitHubReleasesPage(repo: String = getGitHubRepo()) {
        val slug = normalizeRepoSlug(repo).ifBlank { DEFAULT_REPO_SLUG }
        openUpdateDownload("https://github.com/$slug/releases")
    }

    fun sendUpdateNotification(info: AppUpdateInfo): Boolean {
        if (!thermalNotifier.hasNotificationPermission()) return false
        thermalNotifier.ensureChannels()

        val downloadIntent = Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            ThermalAlertNotifier.UPDATE_NOTIFICATION_ID,
            downloadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = context.getString(R.string.update_notif_title, info.latestVersion)
        val body = context.getString(R.string.update_notif_body, info.latestVersion)

        val notification = NotificationCompat.Builder(context, ThermalAlertNotifier.CHANNEL_UPDATE_ID)
            .setSmallIcon(R.drawable.ic_zeroframe_update_download)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(
                R.drawable.ic_zeroframe_update_download,
                context.getString(R.string.update_download_button),
                pendingIntent
            )
            .build()

        return runCatching {
            NotificationManagerCompat.from(context)
                .notify(ThermalAlertNotifier.UPDATE_NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }
}
