package com.hanzdev.zeroframe.ui.viewmodel

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.hanzdev.zeroframe.R
import com.hanzdev.zeroframe.data.model.AdbConnectionStatus
import com.hanzdev.zeroframe.data.model.RecordedVideoItem
import com.hanzdev.zeroframe.data.model.RemoteFeedResponse
import com.hanzdev.zeroframe.system.AppUpdateManager
import com.hanzdev.zeroframe.system.FloatingBoosterService
import com.hanzdev.zeroframe.system.InternalAdbEngine
import com.hanzdev.zeroframe.system.OverlayMediaCaptureEngine
import com.hanzdev.zeroframe.system.ScreenCapturePermissionActivity
import com.hanzdev.zeroframe.system.UpdateCheckResult
import com.hanzdev.zeroframe.system.UpdateDownloadOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun ZeroFrameViewModel.isAdbConnected(): Boolean {
    return preferences.value.adbPaired ||
        adbRuntimeState.value.status == AdbConnectionStatus.CONNECTED_READY
}

fun ZeroFrameViewModel.setAdbEngineEnabled(enabled: Boolean) {
    if (!isAdbConnected()) {
        _snackbarMessage.value = appContext.getString(R.string.adb_modules_locked_notice)
        return
    }
    updatePrefsInstant(
        transform = { it.copy(adbEngineEnabled = enabled) },
        persist = { repository.setAdbEngineEnabled(enabled) }
    )
}

fun ZeroFrameViewModel.setAdbForceStopBackground(enabled: Boolean) {
    if (!isAdbConnected()) {
        _snackbarMessage.value = appContext.getString(R.string.adb_modules_locked_notice)
        return
    }
    updatePrefsInstant(
        transform = { it.copy(adbForceStopBackground = enabled) },
        persist = { repository.setAdbForceStopBackground(enabled) }
    )
}

fun ZeroFrameViewModel.setAdbGameModePerformance(enabled: Boolean) {
    if (!isAdbConnected()) {
        _snackbarMessage.value = appContext.getString(R.string.adb_modules_locked_notice)
        return
    }
    updatePrefsInstant(
        transform = { it.copy(adbGameModePerformance = enabled) },
        persist = { repository.setAdbGameModePerformance(enabled) }
    )
}

fun ZeroFrameViewModel.setAdbTrimSystemCache(enabled: Boolean) {
    if (!isAdbConnected()) {
        _snackbarMessage.value = appContext.getString(R.string.adb_modules_locked_notice)
        return
    }
    updatePrefsInstant(
        transform = { it.copy(adbTrimSystemCache = enabled) },
        persist = { repository.setAdbTrimSystemCache(enabled) }
    )
}

fun ZeroFrameViewModel.setAdbCompileSpeedProfile(enabled: Boolean) {
    if (!isAdbConnected()) {
        _snackbarMessage.value = appContext.getString(R.string.adb_modules_locked_notice)
        return
    }
    updatePrefsInstant(
        transform = { it.copy(adbCompileSpeedProfile = enabled) },
        persist = { repository.setAdbCompileSpeedProfile(enabled) }
    )
}

fun ZeroFrameViewModel.startAdbPortDiscovery() {
    InternalAdbEngine.startPortDiscovery(appContext)
}

fun ZeroFrameViewModel.stopAdbPortDiscovery() {
    InternalAdbEngine.stopPortDiscovery(appContext)
}

fun ZeroFrameViewModel.startAdbNotificationPairing() {
    InternalAdbEngine.startNotificationPairingFlow(
        context = appContext,
        openDeveloperSettings = true
    )
}

fun ZeroFrameViewModel.cancelAdbPairing() {
    InternalAdbEngine.cancelPairingFlow(appContext)
}

fun ZeroFrameViewModel.submitManualAdbPairing(
    pairingCode: String,
    pairingPort: Int,
    connectPort: Int
) {
    InternalAdbEngine.processPairingInputAsync(
        context = appContext,
        rawInput = pairingCode,
        explicitPairingPort = pairingPort,
        explicitConnectPort = connectPort
    ) { _, message ->
        _snackbarMessage.value = message
    }
}

fun ZeroFrameViewModel.disconnectAdbEngine() {
    viewModelScope.launch {
        InternalAdbEngine.disconnectAdbEngine(appContext)
        _snackbarMessage.value = appContext.getString(R.string.adb_status_disconnected_detail)
    }
}

fun ZeroFrameViewModel.runOnDemandAdbBoostNow() {
    if (!isAdbConnected()) {
        _snackbarMessage.value = appContext.getString(R.string.adb_modules_locked_notice)
        return
    }
    viewModelScope.launch {
        val currentPrefs = preferences.value
        val whitelist = quickChatApps.value
            .filter { it.isEnabled }
            .map { it.packageName }
            .toSet()
        val batch = InternalAdbEngine.executeOnDemandOptimization(
            context = appContext,
            prefs = currentPrefs,
            targetGamePackages = gameProfiles.value.map { it.packageName },
            whitelistedPackages = whitelist,
            forceRunEvenIfDisabled = true
        )
        if (batch.summaryText.isNotBlank()) {
            _snackbarMessage.value = batch.summaryText
        }
    }
}

fun ZeroFrameViewModel.testAdbConnectionNow() {
    viewModelScope.launch {
        val result = InternalAdbEngine.testAdbConnection(
            context = appContext,
            prefs = preferences.value
        )
        _snackbarMessage.value = result.detail
    }
}

fun ZeroFrameViewModel.openWirelessDebuggingSettings() {
    openDeveloperOptionsForFreeform()
}

fun ZeroFrameViewModel.toggleScreenRecording() {
    if (FloatingBoosterService.isRecording.value) {
        FloatingBoosterService.stopActiveRecording(appContext)
        viewModelScope.launch {
            delay(500)
            refreshRecordedVideos()
        }
    } else {
        ScreenCapturePermissionActivity.launch(
            appContext,
            ScreenCapturePermissionActivity.MODE_RECORD
        )
    }
}

fun ZeroFrameViewModel.togglePauseScreenRecording() {
    if (FloatingBoosterService.isRecording.value) {
        FloatingBoosterService.togglePauseActiveRecording(appContext)
    }
}

fun ZeroFrameViewModel.takeQuickScreenshot() {
    ScreenCapturePermissionActivity.launch(
        appContext,
        ScreenCapturePermissionActivity.MODE_SCREENSHOT
    )
}

fun ZeroFrameViewModel.refreshRecordedVideos() {
    viewModelScope.launch(Dispatchers.IO) {
        _recordedVideos.value = OverlayMediaCaptureEngine.queryRecordedVideos(appContext)
    }
}

fun ZeroFrameViewModel.playRecordedVideo(item: RecordedVideoItem) {
    runCatching {
        val uri = Uri.parse(item.contentUri)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        appContext.startActivity(intent)
    }.onFailure {
        _snackbarMessage.value = appContext.getString(R.string.recorder_open_video_error)
    }
}

fun ZeroFrameViewModel.shareRecordedVideo(item: RecordedVideoItem) {
    runCatching {
        val uri = Uri.parse(item.contentUri)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, item.displayName).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(chooser)
    }
}

fun ZeroFrameViewModel.deleteRecordedVideo(item: RecordedVideoItem) {
    viewModelScope.launch(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(item.contentUri)
            appContext.contentResolver.delete(uri, null, null)
        }
        _recordedVideos.value = OverlayMediaCaptureEngine.queryRecordedVideos(appContext)
    }
}

fun ZeroFrameViewModel.checkForAppUpdates(userInitiated: Boolean = false) {
    if (_isCheckingUpdate.value) return
    viewModelScope.launch(Dispatchers.IO) {
        _isCheckingUpdate.value = true
        try {
            when (val result = appUpdateManager.checkForUpdatesDetailed(forceNotify = userInitiated)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    val update = result.info
                    val activeRepo = update.repoSlug.ifBlank { AppUpdateManager.REMOTE_FEED_LABEL }
                    _githubRepo.value = activeRepo
                    _syncedReleaseInfo.value = update
                    _forceUpdateInfo.value = if (result.requiresForceUpdate) update else null

                    if (result.requiresForceUpdate || userInitiated || !appUpdateManager.isVersionDismissed(update.latestVersion)) {
                        _availableUpdate.value = update
                    }

                    processRemoteFeedNotices(result.feed)

                    val foundMsg = appContext.getString(
                        R.string.update_found_toast,
                        update.latestVersion
                    )
                    _updateStatusText.value = foundMsg
                    if (userInitiated) {
                        _snackbarMessage.value = foundMsg
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    _availableUpdate.value = null
                    _forceUpdateInfo.value = null
                    _syncedReleaseInfo.value = result.remoteInfo
                    val activeRepo = result.remoteInfo?.repoSlug?.ifBlank { AppUpdateManager.REMOTE_FEED_LABEL }
                        ?: AppUpdateManager.REMOTE_FEED_LABEL
                    _githubRepo.value = activeRepo

                    processRemoteFeedNotices(result.feed)

                    val msg = appContext.getString(
                        R.string.update_up_to_date,
                        result.currentVersion
                    )
                    _updateStatusText.value = msg
                    if (userInitiated) {
                        _snackbarMessage.value = msg
                    }
                }
                is UpdateCheckResult.NoReleaseFound -> {
                    _availableUpdate.value = null
                    _syncedReleaseInfo.value = null
                    val activeRepo = result.repo.ifBlank { AppUpdateManager.REMOTE_FEED_LABEL }
                    _githubRepo.value = activeRepo
                    val msg = appContext.getString(
                        R.string.update_no_releases,
                        currentAppVersion
                    )
                    _updateStatusText.value = msg
                    if (userInitiated) {
                        _snackbarMessage.value = msg
                    }
                }
                is UpdateCheckResult.Error -> {
                    val activeRepo = result.repo.ifBlank { AppUpdateManager.REMOTE_FEED_LABEL }
                    _githubRepo.value = activeRepo
                    val msg = appContext.getString(
                        R.string.update_check_error
                    )
                    _updateStatusText.value = msg
                    if (userInitiated) {
                        _snackbarMessage.value = msg
                    }
                }
            }
        } finally {
            _isCheckingUpdate.value = false
        }
    }
}

internal suspend fun ZeroFrameViewModel.processRemoteFeedNotices(feed: RemoteFeedResponse?) {
    val notices = feed?.notices ?: return
    val nowMs = System.currentTimeMillis()
    val nonExpired = notices.filter { !appUpdateManager.isNoticeExpired(it.expiresAt, nowMs) }
    _remoteNotices.value = nonExpired

    val currentPrefs = repository.getPreferencesSnapshot()
    val alreadyNotified = currentPrefs.notifiedNoticeIds
    val dismissed = currentPrefs.dismissedNoticeIds

    for (notice in nonExpired) {
        if (notice.notify && notice.id !in alreadyNotified && notice.id !in dismissed) {
            if (appUpdateManager.sendNoticeNotification(notice)) {
                repository.addNotifiedNoticeId(notice.id)
            }
        }
    }
}

fun ZeroFrameViewModel.dismissNotice(noticeId: String) {
    viewModelScope.launch(Dispatchers.IO) {
        repository.addDismissedNoticeId(noticeId)
    }
}

fun ZeroFrameViewModel.openNoticeAction(url: String?) {
    if (url.isNullOrBlank()) return
    appUpdateManager.openUpdateDownload(url)
}

fun ZeroFrameViewModel.updateGitHubRepo(rawRepo: String) {
    val updated = appUpdateManager.setGitHubRepo(rawRepo)
    _githubRepo.value = AppUpdateManager.REMOTE_FEED_LABEL
    _availableUpdate.value = null
    _syncedReleaseInfo.value = null
    _updateStatusText.value = null
    _snackbarMessage.value = appContext.getString(R.string.update_repo_saved_toast, updated)
    checkForAppUpdates(userInitiated = true)
}

fun ZeroFrameViewModel.openGitHubReleases() {
    val releasePage = (_availableUpdate.value ?: _syncedReleaseInfo.value)?.releasePageUrl.orEmpty()
    if (releasePage.isNotBlank()) {
        appUpdateManager.openUpdateDownload(releasePage)
    } else {
        appUpdateManager.openGitHubReleasesPage(appUpdateManager.getGitHubRepo())
    }
}

fun ZeroFrameViewModel.downloadLatestUpdate() {
    val info = _forceUpdateInfo.value ?: _availableUpdate.value ?: _syncedReleaseInfo.value
    if (info != null) {
        when (val outcome = appUpdateManager.downloadOrOpenUpdate(info)) {
            is UpdateDownloadOutcome.QueuedInDownloadManager -> {
                _snackbarMessage.value = appContext.getString(
                    R.string.update_download_queued_toast,
                    outcome.fileName
                )
            }
            UpdateDownloadOutcome.OpenedInBrowser -> Unit
            UpdateDownloadOutcome.InvalidUrl -> {
                _snackbarMessage.value = appContext.getString(R.string.update_invalid_url_toast)
            }
        }
    } else {
        appUpdateManager.openGitHubReleasesPage(appUpdateManager.getGitHubRepo())
    }
}

fun ZeroFrameViewModel.dismissUpdateBanner() {
    val info = _availableUpdate.value ?: return
    if (info.forceUpdate) return
    appUpdateManager.dismissUpdateBanner(info.latestVersion)
    _availableUpdate.value = null
}

