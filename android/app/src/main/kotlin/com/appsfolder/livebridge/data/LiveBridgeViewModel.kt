package com.appsfolder.livebridge.data

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor
import com.appsfolder.livebridge.liveupdate.ChargingLiveMonitor
import com.appsfolder.livebridge.liveupdate.ConverterPrefs
import com.appsfolder.livebridge.liveupdate.LauncherIconSwitcher
import com.appsfolder.livebridge.liveupdate.LiveBridgeTileService
import com.appsfolder.livebridge.liveupdate.LiveParserDictionaryLoader
import com.appsfolder.livebridge.liveupdate.LiveUpdateNotificationListenerService
import com.appsfolder.livebridge.liveupdate.UpdateCheckScheduler
import com.appsfolder.livebridge.liveupdate.LiveUpdateNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ToastEvent(
    val id: Long = System.nanoTime(),
    val message: String
)

data class LiveBridgeUiState(
    val isLoading: Boolean = true,
    val converterEnabled: Boolean = true,
    val listenerEnabled: Boolean = false,
    val notificationsGranted: Boolean = false,
    val promotedAccess: PromotedAccessState = PromotedAccessState("unknown", apiAvailable = false, settingsAvailable = false),
    val hidePromotedAccess: Boolean = false,
    val currentVersion: String = "2.3.6",
    val latestReleaseVersion: String = "",
    val latestReleaseApkUrl: String = "",
    val updateAvailable: Boolean = false,
    val updateChecksEnabled: Boolean = true,
    val isCheckingUpdates: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Float? = null,
    val updateDownloadDetail: String = "",
    val releaseNotes: String = "",
    // Home conversion log
    val conversionLogEnabled: Boolean = false,
    val conversionLogMaxBytes: Int = 5 * 1024 * 1024,
    val conversionLogEntries: List<ConversionLogItem> = emptyList(),
    val conversionLogHasMore: Boolean = false,
    val isConversionLogLoading: Boolean = false,
    // Installed apps
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val installedAppsByPackage: Map<String, InstalledAppInfo> = emptyMap(),
    val hasLoadedInstalledApps: Boolean = false,
    val isAppsLoading: Boolean = false,
    // Rules: Progress
    val nativeProgressEnabled: Boolean = true,
    val textProgressEnabled: Boolean = true,
    val progressMode: ConversionPackageMode = ConversionPackageMode.ALL,
    val progressPackages: Set<String> = emptySet(),
    // Rules: OTP
    val otpEnabled: Boolean = true,
    val otpAutoCopyEnabled: Boolean = false,
    val otpAutoClearSeconds: Int = 10,
    val otpRemoveOriginalEnabled: Boolean = true,
    val otpMode: ConversionPackageMode = ConversionPackageMode.INCLUDE,
    val otpPackages: Set<String> = emptySet(),
    // Rules: Smart
    val smartTaxiEnabled: Boolean = true,
    val smartDeliveryEnabled: Boolean = true,
    val smartRemoveOriginalEnabled: Boolean = true,
    val smartMode: ConversionPackageMode = ConversionPackageMode.ALL,
    val smartPackages: Set<String> = emptySet(),
    // Rules: Network & Connections
    val smartVpnEnabled: Boolean = true,
    val smartExternalDevicesEnabled: Boolean = true,
    val ignoreDebuggingDevices: Boolean = false,
    val accessoryBatteryLiveEnabled: Boolean = true,
    val accessoryBatteryBudsEnabled: Boolean = true,
    val accessoryBatteryWatchesEnabled: Boolean = true,
    val accessoryBatteryOtherEnabled: Boolean = true,
    val accessoryDeviceIconOverrides: Map<String, String> = emptyMap(),
    val chargingLiveEnabled: Boolean = true,
    val networkSpeedEnabled: Boolean = false,
    val networkSpeedHideWhenLocked: Boolean = false,
    val networkSpeedThresholdBytesPerSec: Long = 0L,
    // Rules: Miscellaneous
    val smartMediaEnabled: Boolean = true,
    val smartMediaShowOnLock: Boolean = false,
    val smartMediaUseSymbols: Boolean = false,
    val smartCallsEnabled: Boolean = true,
    val smartNavigationEnabled: Boolean = true,
    val smartWeatherEnabled: Boolean = true,
    // Rules: Bypass & Per-App
    val bypassPackages: Set<String> = emptySet(),
    val presentationOverrides: PresentationOverridesUiState = PresentationOverridesUiState(),
    // Rules: Dictionary
    val dictionaryEnabledLanguages: Set<String> = LiveBridgeConstants.DICTIONARY_LANGUAGES.map { it.id }.toSet(),
    val isUpdatingDictionaries: Boolean = false,
    val dictionaryWordAdditions: Map<String, List<String>> = emptyMap(),
    // Settings: Experimental & Brand-Specific
    val animatedIslandEnabled: Boolean = false,
    val animatedIslandFrequencyMs: Int = 2250,
    val hyperBridgeEnabled: Boolean = false,
    val aospCuttingEnabled: Boolean = false,
    val aospCuttingLength: Int = 7,
    val oneUiIconsEnabled: Boolean = true,
    // Settings: App Config
    val appThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val hapticsEnabled: Boolean = true,
    val appLanguageTag: String = "system",
    val hideFromRecents: Boolean = false,
    val wearOsAvailable: Boolean = false,
    val wearOsEnabled: Boolean = false,
    val keepAliveForeground: Boolean = false,
    val snoozedPollIntervalMs: Long = ConverterPrefs.DEFAULT_SNOOZED_POLL_INTERVAL_MS,
    val syncDnd: Boolean = true,
    val preventMirrorDismiss: Boolean = false,
    val hideLockscreenContent: Boolean = false,
    val convertedSound: Boolean = false,
    val perAppSound: Boolean = false,
    val convertedVibration: Boolean = false,
    val hintsDisabled: Boolean = false,
    // Settings: Channels & Text Filters
    val sourceChannels: List<SourceChannelItem> = emptyList(),
    val isSourceChannelsLoading: Boolean = false,
    val textFilters: Map<String, TextFilterRuleState> = emptyMap(),
    // Settings: Bug Report
    val bugReportAutoCopy: Boolean = false,
    val isBusyBackup: Boolean = false,
    val liveNotificationsGuideSeen: Boolean = true
) {
    val canToggleMaster: Boolean get() = listenerEnabled && notificationsGranted
    val displayMasterRunning: Boolean get() = canToggleMaster && converterEnabled
    val hasPermissionIssues: Boolean
        get() = !(listenerEnabled && notificationsGranted && (hidePromotedAccess || promotedAccess.granted))
    val strings: AppStrings get() = AppStrings.forTag(appLanguageTag)
}

class LiveBridgeViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = LiveBridgeRepository(application.applicationContext)
    private val _uiState = MutableStateFlow(LiveBridgeUiState())
    val uiState: StateFlow<LiveBridgeUiState> = _uiState.asStateFlow()

    private val _toasts = MutableSharedFlow<ToastEvent>(extraBufferCapacity = 8)
    val toasts: SharedFlow<ToastEvent> = _toasts.asSharedFlow()

    private val _recentsChanged = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val recentsChanged: SharedFlow<Boolean> = _recentsChanged.asSharedFlow()

    init {
        repo.initializeServicesOnLaunch()
        viewModelScope.launch(Dispatchers.IO) {
            repo.cleanupStaleUpdateApks()
        }
        refreshAllState()
        maybeCheckForUpdatesAutomatically()
    }

    fun onResume() {
        repo.onAppResumed()
        refreshAllState()
        maybeCheckForUpdatesAutomatically()
    }

    fun showToast(message: String) {
        if (message.isNotBlank()) {
            _toasts.tryEmit(ToastEvent(message = message))
        }
    }

    fun refreshAllState() {
        val prefs = repo.prefs
        val currentVersion = repo.getAppVersionName().ifBlank { "2.3.0" }
        val cachedUpdate = prefs.getUpdateCachedAvailable()
        val cachedLatest = prefs.getUpdateCachedLatestVersion()
        val sanitizedUpdate = cachedUpdate && VersionCompare.isReleaseNewer(currentVersion, cachedLatest)
        if (cachedUpdate && !sanitizedUpdate) {
            prefs.setUpdateCachedAvailable(false)
            prefs.setUpdateCachedLatestVersion("")
        }
        val deviceInfo = repo.getDeviceInfo()
        val promoted = repo.getPromotedNotificationAccess()
        val hidePromoted = deviceInfo.shouldHideLiveUpdatesPromotion || (!promoted.granted && !promoted.needsPermission)
        val wordAdditions = parseWordAdditionsMap(prefs.getDictionaryWordAdditionsRaw())
        val textFilters = parseTextFiltersMap(prefs.getNotificationTextFiltersRaw())
        val overrides = repo.loadPresentationOverrides()
        val logEnabled = prefs.getConversionLogEnabled()

        _uiState.update { state ->
            state.copy(
                isLoading = false,
                converterEnabled = prefs.getConverterEnabled(),
                listenerEnabled = repo.isNotificationListenerEnabled(),
                notificationsGranted = repo.isNotificationPermissionGranted(),
                promotedAccess = promoted,
                hidePromotedAccess = hidePromoted,
                currentVersion = currentVersion,
                latestReleaseVersion = if (sanitizedUpdate) cachedLatest else "",
                updateAvailable = sanitizedUpdate,
                updateChecksEnabled = prefs.getUpdateChecksEnabled(),
                conversionLogEnabled = logEnabled,
                conversionLogMaxBytes = prefs.getConversionLogMaxBytes(),
                nativeProgressEnabled = prefs.getOnlyWithProgress(),
                textProgressEnabled = prefs.getTextProgressEnabled(),
                progressMode = ConversionPackageMode.from(prefs.getPackageMode()),
                progressPackages = parsePackageRulesSet(prefs.getPackageRulesRaw()),
                otpEnabled = prefs.getOtpDetectionEnabled(),
                otpAutoCopyEnabled = prefs.getOtpAutoCopyEnabled(),
                otpAutoClearSeconds = prefs.getOtpAutoClearSeconds(),
                otpRemoveOriginalEnabled = prefs.getOtpRemoveOriginalMessageEnabled(),
                otpMode = ConversionPackageMode.from(prefs.getOtpPackageMode()),
                otpPackages = parsePackageRulesSet(prefs.getOtpPackageRulesRaw()),
                smartTaxiEnabled = prefs.getSmartTaxiEnabled(),
                smartDeliveryEnabled = prefs.getSmartDeliveryEnabled(),
                smartRemoveOriginalEnabled = prefs.getSmartRemoveOriginalMessageEnabled(),
                smartMode = ConversionPackageMode.from(prefs.getSmartPackageMode()),
                smartPackages = parsePackageRulesSet(prefs.getSmartPackageRulesRaw()),
                smartVpnEnabled = prefs.getSmartVpnEnabled(),
                smartExternalDevicesEnabled = prefs.getSmartExternalDevicesEnabled(),
                ignoreDebuggingDevices = prefs.getSmartExternalDevicesIgnoreDebugging(),
                accessoryBatteryLiveEnabled = prefs.getAccessoryBatteryLiveEnabled(),
                accessoryBatteryBudsEnabled = prefs.getAccessoryBatteryBudsEnabled(),
                accessoryBatteryWatchesEnabled = prefs.getAccessoryBatteryWatchesEnabled(),
                accessoryBatteryOtherEnabled = prefs.getAccessoryBatteryOtherEnabled(),
                accessoryDeviceIconOverrides = prefs.getAccessoryDeviceIconOverrides(),
                chargingLiveEnabled = prefs.getChargingLiveEnabled(),
                networkSpeedEnabled = prefs.getNetworkSpeedEnabled(),
                networkSpeedHideWhenLocked = prefs.getNetworkSpeedHideWhenLocked(),
                networkSpeedThresholdBytesPerSec = prefs.getNetworkSpeedMinThresholdBytesPerSecond(),
                smartMediaEnabled = prefs.getSmartMediaPlaybackEnabled(),
                smartMediaShowOnLock = prefs.getSmartMediaPlaybackShowOnLockScreen(),
                smartMediaUseSymbols = prefs.getSmartMediaPlaybackUseSymbolsInPlayer(),
                smartCallsEnabled = prefs.getSmartCallsEnabled(),
                smartNavigationEnabled = prefs.getSmartNavigationEnabled(),
                smartWeatherEnabled = prefs.getSmartWeatherEnabled(),
                bypassPackages = parsePackageRulesSet(prefs.getBypassPackageRulesRaw()),
                presentationOverrides = overrides,
                dictionaryEnabledLanguages = prefs.getParserDictionaryEnabledLanguageIds(),
                dictionaryWordAdditions = wordAdditions,
                animatedIslandEnabled = prefs.getAnimatedIslandEnabled(),
                animatedIslandFrequencyMs = prefs.getAnimatedIslandUpdateFrequencyMs(),
                hyperBridgeEnabled = prefs.getHyperBridgeEnabled(),
                aospCuttingEnabled = prefs.getAospCuttingEnabled(),
                aospCuttingLength = prefs.getAospCuttingLength(),
                oneUiIconsEnabled = prefs.getOneUiIconsEnabled(),
                appThemeMode = AppThemeMode.from(prefs.getAppThemeMode()),
                hapticsEnabled = prefs.getHapticsEnabled(),
                appLanguageTag = prefs.getAppLanguageTag(),
                hideFromRecents = prefs.getHideFromRecentsEnabled(),
                wearOsAvailable = repo.isWearOsAvailable(),
                wearOsEnabled = repo.isWearOsEnabled(),
                keepAliveForeground = prefs.getKeepAliveForegroundEnabled(),
                snoozedPollIntervalMs = prefs.getSnoozedPollIntervalMs(),
                syncDnd = prefs.getSyncDndEnabled(),
                preventMirrorDismiss = prefs.getPreventMirrorDismissEnabled(),
                hideLockscreenContent = prefs.getHideLockscreenContentEnabled(),
                convertedSound = prefs.getConvertedNotificationSoundEnabled(),
                perAppSound = prefs.getPerAppNotificationSoundEnabled(),
                convertedVibration = prefs.getConvertedNotificationVibrationEnabled(),
                hintsDisabled = prefs.getHintsDisabled(),
                textFilters = textFilters,
                bugReportAutoCopy = prefs.getBugReportAutoCopyEnabled(),
                liveNotificationsGuideSeen = prefs.getLiveNotificationsGuideSeen()
            )
        }
        if (logEnabled) {
            reloadConversionLog()
        } else {
            _uiState.update {
                it.copy(
                    conversionLogEntries = emptyList(),
                    conversionLogHasMore = false,
                    isConversionLogLoading = false
                )
            }
        }
    }

    fun ensureInstalledAppsLoaded() {
        val current = _uiState.value
        if (current.hasLoadedInstalledApps || current.isAppsLoading) return
        loadInstalledApps(forceRefresh = false)
    }

    fun loadInstalledApps(forceRefresh: Boolean = false) {
        if (!forceRefresh && _uiState.value.isAppsLoading) return
        _uiState.update { it.copy(isAppsLoading = true) }
        viewModelScope.launch {
            val apps = repo.loadInstalledApps(forceRefresh)
            _uiState.update {
                it.copy(
                    installedApps = apps,
                    installedAppsByPackage = apps.associateBy { app -> app.packageName.lowercase() },
                    hasLoadedInstalledApps = true,
                    isAppsLoading = false
                )
            }
        }
    }

    fun reloadConversionLog() {
        viewModelScope.launch {
            _uiState.update { it.copy(isConversionLogLoading = true) }
            val page = repo.loadConversionLogPage(offset = 0, limit = LOG_PAGE_SIZE)
            _uiState.update {
                it.copy(
                    conversionLogEntries = page.entries,
                    conversionLogHasMore = page.hasMore,
                    isConversionLogLoading = false
                )
            }
        }
    }

    fun loadMoreConversionLog() {
        val snapshot = _uiState.value
        if (snapshot.isConversionLogLoading || !snapshot.conversionLogHasMore || !snapshot.conversionLogEnabled) return
        viewModelScope.launch {
            _uiState.update { it.copy(isConversionLogLoading = true) }
            val page = repo.loadConversionLogPage(offset = snapshot.conversionLogEntries.size, limit = LOG_PAGE_SIZE)
            _uiState.update {
                it.copy(
                    conversionLogEntries = it.conversionLogEntries + page.entries,
                    conversionLogHasMore = page.hasMore,
                    isConversionLogLoading = false
                )
            }
        }
    }

    fun setConverterEnabled(enabled: Boolean): Boolean {
        if (!_uiState.value.canToggleMaster) return false
        _uiState.update { it.copy(converterEnabled = enabled) }
        repo.applyConverterEnabled(enabled)
        return true
    }

    fun setConversionLogEnabled(enabled: Boolean) {
        repo.prefs.setConversionLogEnabled(enabled)
        _uiState.update { it.copy(conversionLogEnabled = enabled) }
        if (enabled) reloadConversionLog() else _uiState.update {
            it.copy(conversionLogEntries = emptyList(), conversionLogHasMore = false)
        }
    }

    fun markLiveNotificationsGuideSeen() {
        repo.prefs.setLiveNotificationsGuideSeen(true)
        _uiState.update { it.copy(liveNotificationsGuideSeen = true) }
    }

    fun openDeveloperOptionsSettings() {
        if (!repo.openDeveloperOptionsSettings()) {
            showToast(_uiState.value.strings.linkOpenFailed)
        }
    }

    fun setConversionLogMaxMb(mb: Int) {
        val bytes = mb.coerceIn(1, 25) * 1024 * 1024
        _uiState.update { it.copy(conversionLogMaxBytes = bytes) }
        viewModelScope.launch {
            repo.trimConversionLogToMaxBytes(bytes)
            if (_uiState.value.conversionLogEnabled) reloadConversionLog()
        }
    }

    fun clearConversionLog() {
        viewModelScope.launch {
            repo.clearConversionLog()
            _uiState.update {
                it.copy(
                    conversionLogEntries = emptyList(),
                    conversionLogHasMore = false,
                    isConversionLogLoading = false
                )
            }
            showToast(_uiState.value.strings.conversionLogCleared)
        }
    }

    // Progress
    fun setNativeProgressEnabled(v: Boolean) {
        repo.prefs.setOnlyWithProgress(v)
        _uiState.update { it.copy(nativeProgressEnabled = v) }
    }

    fun setTextProgressEnabled(v: Boolean) {
        repo.prefs.setTextProgressEnabled(v)
        _uiState.update { it.copy(textProgressEnabled = v) }
    }

    fun setProgressMode(mode: ConversionPackageMode) {
        repo.prefs.setPackageMode(mode.id)
        _uiState.update { it.copy(progressMode = mode) }
    }

    fun toggleProgressPackage(pkg: String, enabled: Boolean) {
        val next = updatePackageSet(_uiState.value.progressPackages, pkg, enabled)
        repo.prefs.setPackageRulesRaw(encodePackageRulesSet(next))
        _uiState.update { it.copy(progressPackages = next) }
    }

    // OTP
    fun setOtpEnabled(v: Boolean) {
        repo.prefs.setOtpDetectionEnabled(v)
        _uiState.update { it.copy(otpEnabled = v) }
    }

    fun setOtpAutoCopyEnabled(v: Boolean) {
        repo.prefs.setOtpAutoCopyEnabled(v)
        _uiState.update { it.copy(otpAutoCopyEnabled = v) }
    }

    fun setOtpAutoClearSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 60)
        repo.prefs.setOtpAutoClearSeconds(clamped)
        _uiState.update { it.copy(otpAutoClearSeconds = clamped) }
    }

    fun setOtpRemoveOriginalEnabled(v: Boolean) {
        repo.prefs.setOtpRemoveOriginalMessageEnabled(v)
        _uiState.update { it.copy(otpRemoveOriginalEnabled = v) }
    }

    fun setOtpMode(mode: ConversionPackageMode) {
        repo.prefs.setOtpPackageMode(mode.id)
        _uiState.update { it.copy(otpMode = mode) }
    }

    fun toggleOtpPackage(pkg: String, enabled: Boolean) {
        val next = updatePackageSet(_uiState.value.otpPackages, pkg, enabled)
        repo.prefs.setOtpPackageRulesRaw(encodePackageRulesSet(next))
        _uiState.update { it.copy(otpPackages = next) }
    }

    // Smart conversion
    fun setSmartTaxiEnabled(v: Boolean) {
        repo.prefs.setSmartTaxiEnabled(v)
        _uiState.update { it.copy(smartTaxiEnabled = v) }
    }

    fun setSmartDeliveryEnabled(v: Boolean) {
        repo.prefs.setSmartDeliveryEnabled(v)
        _uiState.update { it.copy(smartDeliveryEnabled = v) }
    }

    fun setSmartRemoveOriginalEnabled(v: Boolean) {
        repo.prefs.setSmartRemoveOriginalMessageEnabled(v)
        _uiState.update { it.copy(smartRemoveOriginalEnabled = v) }
    }

    fun setSmartMode(mode: ConversionPackageMode) {
        repo.prefs.setSmartPackageMode(mode.id)
        _uiState.update { it.copy(smartMode = mode) }
    }

    fun toggleSmartPackage(pkg: String, enabled: Boolean) {
        val next = updatePackageSet(_uiState.value.smartPackages, pkg, enabled)
        repo.prefs.setSmartPackageRulesRaw(encodePackageRulesSet(next))
        _uiState.update { it.copy(smartPackages = next) }
    }

    // Network & Connections
    fun setSmartVpnEnabled(v: Boolean) {
        repo.prefs.setSmartVpnEnabled(v)
        _uiState.update { it.copy(smartVpnEnabled = v) }
    }

    fun setSmartExternalDevicesEnabled(v: Boolean) {
        repo.prefs.setSmartExternalDevicesEnabled(v)
        _uiState.update { it.copy(smartExternalDevicesEnabled = v) }
    }

    fun setIgnoreDebuggingDevices(v: Boolean) {
        repo.prefs.setSmartExternalDevicesIgnoreDebugging(v)
        _uiState.update { it.copy(ignoreDebuggingDevices = v) }
    }

    fun setAccessoryBatteryLiveEnabled(v: Boolean) {
        repo.prefs.setAccessoryBatteryLiveEnabled(v)
        _uiState.update { it.copy(accessoryBatteryLiveEnabled = v) }
        com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor.syncNow(getApplication())
    }

    fun setAccessoryBatteryBudsEnabled(v: Boolean) {
        repo.prefs.setAccessoryBatteryBudsEnabled(v)
        _uiState.update { it.copy(accessoryBatteryBudsEnabled = v) }
        com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor.syncNow(getApplication())
    }

    fun setAccessoryBatteryWatchesEnabled(v: Boolean) {
        repo.prefs.setAccessoryBatteryWatchesEnabled(v)
        _uiState.update { it.copy(accessoryBatteryWatchesEnabled = v) }
        com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor.syncNow(getApplication())
    }

    fun setAccessoryBatteryOtherEnabled(v: Boolean) {
        repo.prefs.setAccessoryBatteryOtherEnabled(v)
        _uiState.update { it.copy(accessoryBatteryOtherEnabled = v) }
        com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor.syncNow(getApplication())
    }

    fun setAccessoryDeviceIconOverride(
        deviceAddress: String,
        type: com.appsfolder.livebridge.liveupdate.AccessoryDeviceType?
    ) {
        repo.prefs.setAccessoryDeviceIconOverride(deviceAddress, type)
        val updated = repo.prefs.getAccessoryDeviceIconOverrides()
        _uiState.update { it.copy(accessoryDeviceIconOverrides = updated) }
        com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor.syncNow(getApplication())
    }

    fun setChargingLiveEnabled(v: Boolean) {
        repo.prefs.setChargingLiveEnabled(v)
        _uiState.update { it.copy(chargingLiveEnabled = v) }
        com.appsfolder.livebridge.liveupdate.ChargingLiveMonitor.syncNow(getApplication())
    }

    fun setNetworkSpeedEnabled(v: Boolean) {
        repo.prefs.setNetworkSpeedEnabled(v)
        _uiState.update { it.copy(networkSpeedEnabled = v) }
        repo.syncNetworkSpeedForegroundService()
    }

    fun setNetworkSpeedHideWhenLocked(v: Boolean) {
        repo.prefs.setNetworkSpeedHideWhenLocked(v)
        _uiState.update { it.copy(networkSpeedHideWhenLocked = v) }
        repo.syncNetworkSpeedForegroundService()
    }

    fun setNetworkSpeedThreshold(bytesPerSec: Long) {
        val clamped = bytesPerSec.coerceIn(0L, 1024L * 1024L)
        repo.prefs.setNetworkSpeedMinThresholdBytesPerSecond(clamped)
        _uiState.update { it.copy(networkSpeedThresholdBytesPerSec = clamped) }
        repo.syncNetworkSpeedForegroundService()
    }

    // Miscellaneous
    fun setSmartMediaEnabled(v: Boolean) {
        repo.prefs.setSmartMediaPlaybackEnabled(v)
        _uiState.update { it.copy(smartMediaEnabled = v) }
    }

    fun setSmartMediaShowOnLock(v: Boolean) {
        repo.prefs.setSmartMediaPlaybackShowOnLockScreen(v)
        _uiState.update { it.copy(smartMediaShowOnLock = v) }
    }

    fun setSmartMediaUseSymbols(v: Boolean) {
        repo.prefs.setSmartMediaPlaybackUseSymbolsInPlayer(v)
        _uiState.update { it.copy(smartMediaUseSymbols = v) }
    }

    fun setSmartCallsEnabled(v: Boolean) {
        repo.prefs.setSmartCallsEnabled(v)
        if (!v) LiveUpdateNotifier.cancelCallMirrors(getApplication())
        _uiState.update { it.copy(smartCallsEnabled = v) }
    }

    fun setSmartNavigationEnabled(v: Boolean) {
        repo.prefs.setSmartNavigationEnabled(v)
        _uiState.update { it.copy(smartNavigationEnabled = v) }
    }

    fun setSmartWeatherEnabled(v: Boolean) {
        repo.prefs.setSmartWeatherEnabled(v)
        _uiState.update { it.copy(smartWeatherEnabled = v) }
    }

    // Bypass & Per-App Behavior
    fun toggleBypassPackage(pkg: String, enabled: Boolean) {
        val next = updatePackageSet(_uiState.value.bypassPackages, pkg, enabled)
        repo.prefs.setBypassPackageRulesRaw(encodePackageRulesSet(next))
        _uiState.update { it.copy(bypassPackages = next) }
    }

    fun updateDefaultPresentationOverride(updated: PresentationOverrideUi) {
        val current = _uiState.value.presentationOverrides
        val cleaned = current.packageOverrides.filterValues { it != updated }
        val next = PresentationOverridesUiState(defaultOverride = updated, packageOverrides = cleaned)
        savePresentationOverridesState(next)
    }

    fun updateAppPresentationOverride(packageName: String, updated: PresentationOverrideUi) {
        val key = packageName.trim().lowercase()
        val current = _uiState.value.presentationOverrides
        val nextMap = current.packageOverrides.toMutableMap()
        if (updated == current.defaultOverride) nextMap.remove(key) else nextMap[key] = updated
        savePresentationOverridesState(current.copy(packageOverrides = nextMap))
    }

    private fun savePresentationOverridesState(next: PresentationOverridesUiState) {
        if (repo.savePresentationOverrides(next)) {
            _uiState.update { it.copy(presentationOverrides = next) }
        } else {
            showToast(_uiState.value.strings.appPresentationSaveFailed)
        }
    }

    fun exportPresentationOverrides() {
        viewModelScope.launch {
            val saved = repo.exportPresentationOverridesToDownloads()
            val s = _uiState.value.strings
            showToast(if (saved.isNullOrBlank()) s.appPresentationDownloadFailed else s.appPresentationSaved)
        }
    }

    fun importPresentationOverridesFromUri(uri: Uri) {
        viewModelScope.launch {
            val s = _uiState.value.strings
            val raw = readUriText(uri)
            if (raw != null && repo.importPresentationOverridesJson(raw)) {
                _uiState.update { it.copy(presentationOverrides = repo.loadPresentationOverrides()) }
                showToast(s.appPresentationSaved)
            } else {
                showToast(s.appPresentationInvalidJson)
            }
        }
    }

    // Dictionary
    fun setDictionaryEnabledLanguages(ids: Set<String>) {
        repo.prefs.setParserDictionaryEnabledLanguageIds(ids)
        LiveParserDictionaryLoader.invalidate()
        _uiState.update { it.copy(dictionaryEnabledLanguages = repo.prefs.getParserDictionaryEnabledLanguageIds()) }
    }

    fun updateRemoteDictionaries() {
        if (_uiState.value.isUpdatingDictionaries) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingDictionaries = true) }
            val ok = repo.updateRemoteDictionaries()
            val s = _uiState.value.strings
            _uiState.update { it.copy(isUpdatingDictionaries = false) }
            showToast(if (ok) s.dictionaryUpdateDone else s.dictionaryUpdateFailed)
        }
    }

    fun saveDictionaryWordAdditions(fields: Map<String, List<String>>): Boolean {
        val s = _uiState.value.strings
        if (!fields.values.all(::validateEditorWords)) {
            showToast(s.editorLimit)
            return false
        }
        val obj = JSONObject()
        LiveBridgeConstants.DICTIONARY_WORD_FIELDS.forEach { key ->
            obj.put(key, JSONArray(fields[key].orEmpty()))
        }
        return try {
            repo.prefs.setDictionaryWordAdditionsRaw(obj.toString())
            LiveParserDictionaryLoader.invalidate()
            LiveUpdateNotificationListenerService.invalidateSnapshotCache()
            _uiState.update { it.copy(dictionaryWordAdditions = fields) }
            showToast(s.appPresentationSaved)
            true
        } catch (_: Throwable) {
            showToast(s.settingsSaveError)
            false
        }
    }

    // Settings: Experimental & Brand-Specific
    fun setAnimatedIslandEnabled(v: Boolean) {
        repo.prefs.setAnimatedIslandEnabled(v)
        _uiState.update { it.copy(animatedIslandEnabled = v) }
    }

    fun setAnimatedIslandFrequencyMs(ms: Int) {
        val clamped = ms.coerceIn(750, 3000)
        repo.prefs.setAnimatedIslandUpdateFrequencyMs(clamped)
        _uiState.update { it.copy(animatedIslandFrequencyMs = clamped) }
    }

    fun setHyperBridgeEnabled(v: Boolean) {
        repo.prefs.setHyperBridgeEnabled(v)
        _uiState.update { it.copy(hyperBridgeEnabled = v) }
    }

    fun setAospCuttingEnabled(v: Boolean) {
        repo.prefs.setAospCuttingEnabled(v)
        _uiState.update { it.copy(aospCuttingEnabled = v) }
    }

    fun setAospCuttingLength(len: Int) {
        val clamped = len.coerceIn(7, 12)
        repo.prefs.setAospCuttingLength(clamped)
        _uiState.update { it.copy(aospCuttingLength = clamped) }
    }

    fun setOneUiIconsEnabled(v: Boolean) {
        repo.prefs.setOneUiIconsEnabled(v)
        _uiState.update { it.copy(oneUiIconsEnabled = v) }
        val app = getApplication<Application>()
        LauncherIconSwitcher.apply(app, v)
        LiveUpdateNotificationListenerService.invalidateSnapshotCache()
        ChargingLiveMonitor.syncNow(app)
        AccessoryBatteryLiveMonitor.syncNow(app)
        LiveBridgeTileService.requestStateSync(app)
        repo.syncNetworkSpeedForegroundService()
    }

    // Settings: App Config
    fun setAppThemeMode(mode: AppThemeMode) {
        repo.prefs.setAppThemeMode(mode.id)
        _uiState.update { it.copy(appThemeMode = mode) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        repo.prefs.setHapticsEnabled(enabled)
        _uiState.update { it.copy(hapticsEnabled = enabled) }
    }

    fun setAppLanguageTag(tag: String) {
        repo.setAppLanguageTag(tag)
        _uiState.update { it.copy(appLanguageTag = repo.prefs.getAppLanguageTag()) }
    }

    fun setHideFromRecents(v: Boolean) {
        repo.prefs.setHideFromRecentsEnabled(v)
        _uiState.update { it.copy(hideFromRecents = v) }
        _recentsChanged.tryEmit(v)
    }

    fun setWearOsEnabled(v: Boolean) {
        if (repo.setWearOsEnabled(v)) {
            _uiState.update { it.copy(wearOsEnabled = v) }
        } else {
            showToast(_uiState.value.strings.settingsSaveError)
        }
    }

    fun setKeepAliveForeground(v: Boolean) {
        repo.prefs.setKeepAliveForegroundEnabled(v)
        _uiState.update { it.copy(keepAliveForeground = v) }
        repo.syncKeepAliveForegroundService()
    }

    fun setSnoozedPollIntervalMs(ms: Long) {
        repo.prefs.setSnoozedPollIntervalMs(ms)
        val clamped = repo.prefs.getSnoozedPollIntervalMs()
        _uiState.update { it.copy(snoozedPollIntervalMs = clamped) }
        LiveUpdateNotificationListenerService.rescheduleSnoozedPoll()
    }

    fun setSyncDnd(v: Boolean) {
        repo.prefs.setSyncDndEnabled(v)
        _uiState.update { it.copy(syncDnd = v) }
    }

    fun setPreventMirrorDismiss(v: Boolean) {
        repo.prefs.setPreventMirrorDismissEnabled(v)
        _uiState.update { it.copy(preventMirrorDismiss = v) }
    }

    fun setHideLockscreenContent(v: Boolean) {
        repo.prefs.setHideLockscreenContentEnabled(v)
        LiveUpdateNotifier.ensureChannel(getApplication())
        _uiState.update { it.copy(hideLockscreenContent = v) }
    }

    fun setConvertedSound(v: Boolean) {
        repo.prefs.setConvertedNotificationSoundEnabled(v)
        LiveUpdateNotifier.ensureChannel(getApplication())
        _uiState.update { it.copy(convertedSound = v) }
    }

    fun setPerAppSound(v: Boolean) {
        repo.prefs.setPerAppNotificationSoundEnabled(v)
        LiveUpdateNotifier.ensureChannel(getApplication())
        _uiState.update { it.copy(perAppSound = v) }
    }

    fun setConvertedVibration(v: Boolean) {
        repo.prefs.setConvertedNotificationVibrationEnabled(v)
        LiveUpdateNotifier.ensureChannel(getApplication())
        _uiState.update { it.copy(convertedVibration = v) }
    }

    fun setHintsDisabled(v: Boolean) {
        repo.prefs.setHintsDisabled(v)
        _uiState.update { it.copy(hintsDisabled = v) }
    }

    // Source Channels
    fun loadSourceChannels() {
        _uiState.update { it.copy(isSourceChannelsLoading = true) }
        viewModelScope.launch {
            val list = repo.loadSourceChannels()
            _uiState.update { it.copy(sourceChannels = list, isSourceChannelsLoading = false) }
        }
    }

    fun setSourceChannelEnabled(item: SourceChannelItem, enabled: Boolean) {
        viewModelScope.launch {
            if (repo.setSourceChannelEnabled(item.packageName, item.channelId, enabled)) {
                _uiState.update { state ->
                    state.copy(
                        sourceChannels = state.sourceChannels.map {
                            if (it.packageName == item.packageName && it.channelId == item.channelId) {
                                it.copy(enabled = enabled)
                            } else {
                                it
                            }
                        }
                    )
                }
            } else {
                showToast(_uiState.value.strings.sourceChannelsError)
            }
        }
    }

    // Text Filters
    fun saveTextFilters(map: Map<String, TextFilterRuleState>): Boolean {
        val s = _uiState.value.strings
        val valid = map.values.all {
            validateEditorWords(it.allow) && validateEditorWords(it.deny) && it.template.length <= 200
        }
        if (!valid) {
            showToast(s.editorLimit)
            return false
        }
        return try {
            val encoded = encodeTextFiltersMap(map)
            repo.prefs.setNotificationTextFiltersRaw(encoded)
            LiveUpdateNotificationListenerService.invalidateSnapshotCache()
            _uiState.update { it.copy(textFilters = parseTextFiltersMap(encoded)) }
            showToast(s.appPresentationSaved)
            true
        } catch (_: Throwable) {
            showToast(s.settingsSaveError)
            false
        }
    }

    // Updater
    fun setUpdateChecksEnabled(enabled: Boolean) {
        repo.prefs.setUpdateChecksEnabled(enabled)
        repo.syncUpdateCheckSchedule(enabled)
        _uiState.update { it.copy(updateChecksEnabled = enabled) }
        if (enabled) checkForUpdates(showFailureToast = false)
    }

    fun maybeCheckForUpdatesAutomatically() {
        if (_uiState.value.isCheckingUpdates) return
        val enabled = repo.prefs.getUpdateChecksEnabled()
        val lastCheckAtMs = repo.prefs.getUpdateLastCheckAtMs()
        if (UpdateCheckScheduler.shouldRunForegroundCheck(enabled, lastCheckAtMs)) {
            checkForUpdates(showFailureToast = false)
        }
    }

    fun checkForUpdates(showFailureToast: Boolean = true) {
        if (_uiState.value.isCheckingUpdates) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdates = true) }
            val current = _uiState.value.currentVersion
            val latest = repo.checkAndCacheLatestRelease()
            if (latest == null) {
                _uiState.update { it.copy(isCheckingUpdates = false) }
                if (showFailureToast) showToast(_uiState.value.strings.updateCheckFailed)
                return@launch
            }
            val hasUpdate = VersionCompare.isReleaseNewer(current, latest.version)
            _uiState.update {
                it.copy(
                    isCheckingUpdates = false,
                    updateAvailable = hasUpdate,
                    latestReleaseVersion = if (hasUpdate) latest.version else "",
                    latestReleaseApkUrl = if (hasUpdate) latest.apkDownloadUrl else "",
                    releaseNotes = if (hasUpdate) latest.body else ""
                )
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val currentState = _uiState.value
        if (currentState.isDownloadingUpdate) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDownloadingUpdate = true,
                    updateDownloadProgress = 0f,
                    updateDownloadDetail = ""
                )
            }
            var apkUrl = _uiState.value.latestReleaseApkUrl
            if (apkUrl.isBlank()) {
                val latest = repo.fetchLatestGithubRelease(_uiState.value.currentVersion)
                if (latest != null) {
                    apkUrl = latest.apkDownloadUrl
                    _uiState.update {
                        it.copy(
                            latestReleaseApkUrl = apkUrl,
                            latestReleaseVersion = latest.version.ifBlank { it.latestReleaseVersion },
                            releaseNotes = latest.body.ifBlank { it.releaseNotes }
                        )
                    }
                }
            }
            if (apkUrl.isBlank()) {
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateDownloadProgress = null,
                        updateDownloadDetail = ""
                    )
                }
                showToast(_uiState.value.strings.appUpdateDownloadFailed)
                return@launch
            }
            val apkFile = repo.downloadReleaseApk(apkUrl, _uiState.value.currentVersion) { progress ->
                val detail = formatDownloadProgress(progress)
                _uiState.update {
                    it.copy(
                        updateDownloadProgress = progress.fraction,
                        updateDownloadDetail = detail
                    )
                }
            }
            _uiState.update {
                it.copy(
                    isDownloadingUpdate = false,
                    updateDownloadProgress = null,
                    updateDownloadDetail = ""
                )
            }
            if (apkFile == null) {
                showToast(_uiState.value.strings.appUpdateDownloadFailed)
                return@launch
            }
            when (repo.installDownloadedApk(apkFile)) {
                ApkInstallResult.LAUNCHED -> Unit
                ApkInstallResult.NEEDS_PERMISSION -> showToast(_uiState.value.strings.appUpdateInstallPermissionNeeded)
                ApkInstallResult.FAILED -> showToast(_uiState.value.strings.appUpdateDownloadFailed)
            }
        }
    }

    private fun formatDownloadProgress(progress: ApkDownloadProgress): String {
        val dlMb = progress.downloadedBytes / (1024.0 * 1024.0)
        val sizePart = if (progress.totalBytes > 0L) {
            val totalMb = progress.totalBytes / (1024.0 * 1024.0)
            val pct = ((progress.fraction ?: 0f) * 100f).toInt().coerceIn(0, 100)
            String.format(java.util.Locale.US, "%d%% · %.1f / %.1f MB", pct, dlMb, totalMb)
        } else {
            String.format(java.util.Locale.US, "%.1f MB", dlMb)
        }
        val speedPart = when {
            progress.bytesPerSecond >= 1024L * 1024L ->
                String.format(java.util.Locale.US, " · %.1f MB/s", progress.bytesPerSecond / (1024.0 * 1024.0))
            progress.bytesPerSecond >= 1024L ->
                String.format(java.util.Locale.US, " · %d KB/s", progress.bytesPerSecond / 1024L)
            else -> ""
        }
        return sizePart + speedPart
    }

    // Backup & Restore
    fun exportSettingsBackup() {
        if (_uiState.value.isBusyBackup) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyBackup = true) }
            val saved = repo.saveSettingsBackupToDownloads()
            val s = _uiState.value.strings
            _uiState.update { it.copy(isBusyBackup = false) }
            showToast(if (saved.isNullOrBlank()) s.liveBridgeSettingsExportFailed else s.liveBridgeSettingsExported)
        }
    }

    fun importSettingsBackupFromUri(uri: Uri) {
        if (_uiState.value.isBusyBackup) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyBackup = true) }
            val raw = readUriText(uri)
            importSettingsBackupRaw(raw.orEmpty())
            _uiState.update { it.copy(isBusyBackup = false) }
        }
    }

    fun importSettingsBackupFromClipboard() {
        if (_uiState.value.isBusyBackup) return
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val raw = cm.primaryClip?.getItemAt(0)?.coerceToText(getApplication())?.toString()?.trim().orEmpty()
        val isObj = raw.startsWith("{") && raw.endsWith("}") && runCatching { JSONObject(raw) }.isSuccess
        if (!isObj) {
            showToast(_uiState.value.strings.copyOldDebugJsonFirst)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusyBackup = true) }
            importSettingsBackupRaw(raw)
            _uiState.update { it.copy(isBusyBackup = false) }
        }
    }

    private suspend fun importSettingsBackupRaw(raw: String) {
        val ok = repo.importSettingsBackup(raw)
        if (ok) {
            refreshAllState()
            val app = getApplication<Application>()
            LauncherIconSwitcher.apply(app, repo.prefs.getOneUiIconsEnabled())
            ChargingLiveMonitor.syncNow(app)
            AccessoryBatteryLiveMonitor.syncNow(app)
            _recentsChanged.tryEmit(repo.prefs.getHideFromRecentsEnabled())
            showToast(_uiState.value.strings.liveBridgeSettingsImported)
        } else {
            showToast(_uiState.value.strings.liveBridgeSettingsImportFailed)
        }
    }

    // Bug Report & Clipboard
    fun setBugReportAutoCopy(v: Boolean) {
        repo.prefs.setBugReportAutoCopyEnabled(v)
        _uiState.update { it.copy(bugReportAutoCopy = v) }
    }

    fun copyTextToClipboard(label: String, text: String, toastMessage: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        showToast(toastMessage)
    }

    fun copyDebugJson(onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            val s = _uiState.value.strings
            val ok = runCatching {
                val json = repo.buildDebugReportJson()
                val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("LiveBridge Debug JSON", json))
                true
            }.getOrDefault(false)
            showToast(if (ok) s.bugReportCopied else s.bugReportCopyFailed)
            onDone?.invoke()
        }
    }

    // Permission actions
    fun openListenerSettings() = repo.openNotificationListenerSettings()
    fun openAppNotificationSettings() = repo.openAppNotificationSettings()
    fun openPromotedNotificationSettings() = repo.openPromotedNotificationSettings()

    private suspend fun readUriText(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            getApplication<Application>().contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
        }.getOrNull()
    }

    private fun updatePackageSet(current: Set<String>, pkg: String, enabled: Boolean): Set<String> {
        val normalized = pkg.trim().lowercase()
        return current.toMutableSet().apply {
            if (enabled) add(normalized) else remove(normalized)
        }
    }

    private fun parseWordAdditionsMap(raw: String): Map<String, List<String>> {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
        val result = linkedMapOf<String, List<String>>()
        LiveBridgeConstants.DICTIONARY_WORD_FIELDS.forEach { key ->
            val arr = obj.optJSONArray(key) ?: return@forEach
            result[key] = (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }
        return result
    }

    companion object {
        private const val LOG_PAGE_SIZE = 10
    }
}
