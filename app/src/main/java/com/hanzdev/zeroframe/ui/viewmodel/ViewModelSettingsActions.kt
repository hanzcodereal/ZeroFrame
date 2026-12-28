package com.hanzdev.zeroframe.ui.viewmodel

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.net.Uri
import android.os.Build
import androidx.lifecycle.viewModelScope
import com.hanzdev.zeroframe.R
import com.hanzdev.zeroframe.data.local.QuickChatAppEntity
import com.hanzdev.zeroframe.data.model.CrosshairColor
import com.hanzdev.zeroframe.data.model.CrosshairStyle
import com.hanzdev.zeroframe.data.model.DarkModeOption
import com.hanzdev.zeroframe.data.model.InstalledAppInfo
import com.hanzdev.zeroframe.data.model.OverlaySide
import com.hanzdev.zeroframe.data.model.OverlayStyle
import com.hanzdev.zeroframe.data.model.RecorderAudioSource
import com.hanzdev.zeroframe.data.model.RecorderBitrate
import com.hanzdev.zeroframe.data.model.RecorderFps
import com.hanzdev.zeroframe.data.model.RecorderResolution
import com.hanzdev.zeroframe.data.model.ThemePalette
import com.hanzdev.zeroframe.system.*
import com.hanzdev.zeroframe.widget.ZeroFrameWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun ZeroFrameViewModel.openSystemStorageSettings() {
    boostEngine.openSystemStorageSettings()
}

fun ZeroFrameViewModel.toggleFocusMode() {
    if (!boostEngine.hasDndPermission()) {
        boostEngine.openDndSettings()
        return
    }
    val target = !_isFocusModeActive.value
    if (boostEngine.setFocusMode(target)) {
        _isFocusModeActive.value = boostEngine.isFocusModeActive()
    }
}

fun ZeroFrameViewModel.openDndPermissionSettings() {
    boostEngine.openDndSettings()
}

fun ZeroFrameViewModel.toggleFloatingOverlay() {
    if (!boostEngine.hasOverlayPermission()) {
        boostEngine.openOverlayPermissionSettings()
        return
    }
    if (FloatingBoosterService.isRunning.value) {
        boostEngine.setManualOverlayEnabled(false)
        FloatingBoosterService.stop(appContext)
    } else {
        boostEngine.setManualOverlayEnabled(true)
        FloatingBoosterService.start(appContext)
    }
}

fun ZeroFrameViewModel.openOverlayPermissionSettings() {
    boostEngine.openOverlayPermissionSettings()
}

fun ZeroFrameViewModel.openWriteSettingsPermissionSettings() {
    boostEngine.openWriteSettingsPermissionSettings()
}

fun ZeroFrameViewModel.openUsageStatsPermissionSettings() {
    boostEngine.openUsageStatsPermissionSettings()
}

fun ZeroFrameViewModel.toggleAutoDetectGame() {
    val currentlyActive = SmartGameWatcherService.isRunning.value || preferences.value.autoDetectGameEnabled
    setAutoDetectGameEnabled(!currentlyActive)
}

fun ZeroFrameViewModel.setAutoDetectGameEnabled(enabled: Boolean) {
    if (enabled && !boostEngine.hasUsageStatsPermission()) {
        updatePrefsInstant(
            transform = { it.copy(autoDetectGameEnabled = true) },
            persist = { repository.setAutoDetectGameEnabled(true) }
        )
        boostEngine.openUsageStatsPermissionSettings()
        return
    }
    updatePrefsInstant(
        transform = { it.copy(autoDetectGameEnabled = enabled) },
        persist = { repository.setAutoDetectGameEnabled(enabled) }
    )
    if (enabled) {
        SmartGameWatcherService.start(appContext)
    } else {
        SmartGameWatcherService.stop(appContext)
    }
}

fun ZeroFrameViewModel.openDeveloperOptionsForFreeform() {
    boostEngine.openDeveloperOptionsForFreeform()
}

fun ZeroFrameViewModel.toggleQuickChatApp(app: QuickChatAppEntity, enabled: Boolean) {
    viewModelScope.launch {
        repository.upsertQuickChatApp(app.copy(isEnabled = enabled))
        FloatingBoosterService.refreshStyle(appContext)
    }
}

fun ZeroFrameViewModel.addInstalledAppAsQuickChat(app: InstalledAppInfo) {
    viewModelScope.launch {
        val nextOrder = (quickChatApps.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
        repository.upsertQuickChatApp(
            QuickChatAppEntity(
                packageName = app.packageName,
                label = app.label,
                isEnabled = true,
                sortOrder = nextOrder,
                preferFreeformWindow = true
            )
        )
        FloatingBoosterService.refreshStyle(appContext)
    }
}

fun ZeroFrameViewModel.removeQuickChatApp(packageName: String) {
    viewModelScope.launch {
        repository.removeQuickChatApp(packageName)
        FloatingBoosterService.refreshStyle(appContext)
    }
}

fun ZeroFrameViewModel.testLaunchQuickChat(app: QuickChatAppEntity) {
    boostEngine.launchAppInFloatingOrQuickSwitch(app.packageName, app.preferFreeformWindow)
}

fun ZeroFrameViewModel.setThemePalette(palette: ThemePalette) {
    if (_preferences.value.themePalette == palette) return
    updatePrefsInstant(
        transform = { it.copy(themePalette = palette) },
        persist = {
            repository.setThemePalette(palette)
            FloatingBoosterService.refreshStyle(appContext)
        }
    )
}

fun ZeroFrameViewModel.setDarkModeOption(option: DarkModeOption) {
    if (_preferences.value.darkModeOption == option) return
    updatePrefsInstant(
        transform = { it.copy(darkModeOption = option) },
        persist = { repository.setDarkModeOption(option) }
    )
}

fun ZeroFrameViewModel.uploadCustomAppIcon(uri: Uri) {
    viewModelScope.launch {
        val savedBitmap = boostEngine.saveCustomAppIcon(uri)
        if (savedBitmap != null) {
            _customAppIcon.value = savedBitmap
            FloatingBoosterService.refreshStyle(appContext)
            _snackbarMessage.value = appContext.getString(R.string.icon_changed_note)
        } else {
            _snackbarMessage.value = appContext.getString(R.string.icon_upload_failed_note)
        }
    }
}

fun ZeroFrameViewModel.resetCustomAppIcon() {
    viewModelScope.launch {
        boostEngine.resetCustomAppIcon()
        _customAppIcon.value = null
        FloatingBoosterService.refreshStyle(appContext)
        _snackbarMessage.value = appContext.getString(R.string.icon_reset_note)
    }
}

fun ZeroFrameViewModel.pinCustomIconShortcut() {
    boostEngine.pinCustomAppIconShortcut(_customAppIcon.value)
}

fun ZeroFrameViewModel.setOverlayStyle(style: OverlayStyle) {
    updatePrefsInstant(
        transform = { it.copy(overlayStyle = style) },
        persist = {
            repository.setOverlayStyle(style)
            FloatingBoosterService.refreshStyle(appContext)
        }
    )
}

fun ZeroFrameViewModel.setOverlaySide(side: OverlaySide) {
    updatePrefsInstant(
        transform = { it.copy(overlaySide = side) },
        persist = {
            repository.setOverlaySide(side)
            FloatingBoosterService.refreshStyle(appContext)
        }
    )
}

fun ZeroFrameViewModel.setMiniHudEnabled(enabled: Boolean) {
    if (enabled && !boostEngine.hasOverlayPermission()) {
        boostEngine.openOverlayPermissionSettings()
        return
    }
    updatePrefsInstant(
        transform = { it.copy(miniHudEnabled = enabled) },
        persist = {
            repository.setMiniHudEnabled(enabled)
            if (enabled && boostEngine.hasOverlayPermission() && !FloatingBoosterService.isRunning.value) {
                withContext(Dispatchers.Main) {
                    FloatingBoosterService.start(appContext)
                }
            } else {
                FloatingBoosterService.refreshStyle(appContext)
            }
        }
    )
}

fun ZeroFrameViewModel.setCrosshairEnabled(enabled: Boolean) {
    if (enabled && !boostEngine.hasOverlayPermission()) {
        boostEngine.openOverlayPermissionSettings()
        return
    }
    updatePrefsInstant(
        transform = { it.copy(crosshairEnabled = enabled) },
        persist = {
            repository.setCrosshairEnabled(enabled)
            if (enabled && boostEngine.hasOverlayPermission() && !FloatingBoosterService.isRunning.value) {
                withContext(Dispatchers.Main) {
                    FloatingBoosterService.start(appContext)
                }
            } else {
                FloatingBoosterService.refreshStyle(appContext)
            }
        }
    )
}

fun ZeroFrameViewModel.setCrosshairStyle(style: CrosshairStyle) {
    updatePrefsInstant(
        transform = { it.copy(crosshairStyle = style) },
        persist = {
            repository.setCrosshairStyle(style)
            FloatingBoosterService.refreshStyle(appContext)
        }
    )
}

fun ZeroFrameViewModel.setCrosshairColor(color: CrosshairColor) {
    updatePrefsInstant(
        transform = { it.copy(crosshairColor = color) },
        persist = {
            repository.setCrosshairColor(color)
            FloatingBoosterService.refreshStyle(appContext)
        }
    )
}

fun ZeroFrameViewModel.setThermalAlertEnabled(enabled: Boolean) {
    updatePrefsInstant(
        transform = { it.copy(thermalAlertEnabled = enabled) },
        persist = { repository.setThermalAlertEnabled(enabled) }
    )
}

fun ZeroFrameViewModel.setThermalThreshold(celsius: Float) {
    updatePrefsInstant(
        transform = { it.copy(thermalThresholdCelsius = celsius) },
        persist = { repository.setThermalThresholdCelsius(celsius) }
    )
}

fun ZeroFrameViewModel.setAutoCacheCleanOnStart(enabled: Boolean) {
    updatePrefsInstant(
        transform = { it.copy(autoCacheCleanOnStart = enabled) },
        persist = { repository.setAutoCacheCleanOnStart(enabled) }
    )
}

fun ZeroFrameViewModel.setRecorderAudioSource(source: RecorderAudioSource) {
    updatePrefsInstant(
        transform = { it.copy(recorderAudioSource = source) },
        persist = { repository.setRecorderAudioSource(source) }
    )
}

fun ZeroFrameViewModel.setRecorderResolution(resolution: RecorderResolution) {
    updatePrefsInstant(
        transform = { it.copy(recorderResolution = resolution) },
        persist = { repository.setRecorderResolution(resolution) }
    )
}

fun ZeroFrameViewModel.setRecorderFps(fps: RecorderFps) {
    updatePrefsInstant(
        transform = { it.copy(recorderFps = fps) },
        persist = { repository.setRecorderFps(fps) }
    )
}

fun ZeroFrameViewModel.setRecorderBitrate(bitrate: RecorderBitrate) {
    updatePrefsInstant(
        transform = { it.copy(recorderBitrate = bitrate) },
        persist = { repository.setRecorderBitrate(bitrate) }
    )
}

fun ZeroFrameViewModel.setRecorderMicGainPercent(gainPercent: Int) {
    updatePrefsInstant(
        transform = { it.copy(recorderMicGainPercent = gainPercent) },
        persist = { repository.setRecorderMicGainPercent(gainPercent) }
    )
}

fun ZeroFrameViewModel.setRecorderCountdownSeconds(seconds: Int) {
    val clamped = seconds.coerceIn(0, 10)
    updatePrefsInstant(
        transform = { it.copy(recorderCountdownSeconds = clamped) },
        persist = { repository.setRecorderCountdownSeconds(clamped) }
    )
}

fun ZeroFrameViewModel.setNativePeakRefreshRateLock(enabled: Boolean) {
    if (enabled && !boostEngine.hasWriteSettingsPermission()) {
        boostEngine.openWriteSettingsPermissionSettings()
        return
    }
    updatePrefsInstant(
        transform = { it.copy(nativePeakRefreshRateLock = enabled) },
        persist = {
            repository.setNativePeakRefreshRateLock(enabled)
            boostEngine.setPeakRefreshRateLock(enabled)
        }
    )
}

fun ZeroFrameViewModel.setNativeWifiLowLatencyLock(enabled: Boolean) {
    updatePrefsInstant(
        transform = { it.copy(nativeWifiLowLatencyLock = enabled) },
        persist = {
            repository.setNativeWifiLowLatencyLock(enabled)
            boostEngine.setWifiLowLatencyLock(enabled)
        }
    )
}

fun ZeroFrameViewModel.setNativeZeroPollingAutoSleep(enabled: Boolean) {
    updatePrefsInstant(
        transform = { it.copy(nativeZeroPollingAutoSleep = enabled) },
        persist = { repository.setNativeZeroPollingAutoSleep(enabled) }
    )
}

fun ZeroFrameViewModel.requestPinHomeWidget() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val widgetManager = AppWidgetManager.getInstance(appContext)
        if (widgetManager.isRequestPinAppWidgetSupported) {
            val provider = ComponentName(appContext, ZeroFrameWidgetProvider::class.java)
            val requested = runCatching {
                widgetManager.requestPinAppWidget(provider, null, null)
            }.getOrDefault(false)
            if (requested) return
        }
    }
    _snackbarMessage.value = appContext.getString(R.string.pin_widget_manual_hint)
}

