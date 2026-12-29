package com.appsfolder.livebridge.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.pm.ShortcutManagerCompat
import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.liveupdate.AppAccentColorMode
import com.appsfolder.livebridge.liveupdate.AppAccentColorPolicy
import com.appsfolder.livebridge.liveupdate.AppNotificationSoundMode
import com.appsfolder.livebridge.liveupdate.AppPresentationOverride
import com.appsfolder.livebridge.liveupdate.AppPresentationOverridesCodec
import com.appsfolder.livebridge.liveupdate.AppPresentationOverridesLoader
import com.appsfolder.livebridge.liveupdate.AppPresentationOverridesState
import com.appsfolder.livebridge.liveupdate.ConversionLogStore
import com.appsfolder.livebridge.liveupdate.ConverterPrefs
import com.appsfolder.livebridge.liveupdate.KeepAliveForegroundService
import com.appsfolder.livebridge.liveupdate.LiveBridgeTileService
import com.appsfolder.livebridge.liveupdate.LiveParserDictionaryLoader
import com.appsfolder.livebridge.liveupdate.LiveUpdateNotificationListenerService
import com.appsfolder.livebridge.liveupdate.UpdateCheckScheduler
import com.appsfolder.livebridge.liveupdate.LiveUpdateNotifier
import com.appsfolder.livebridge.liveupdate.NativeAppStrings
import com.appsfolder.livebridge.liveupdate.NotificationContentSource
import com.appsfolder.livebridge.liveupdate.NotificationIconSource
import com.appsfolder.livebridge.liveupdate.NotificationTitleSource
import com.appsfolder.livebridge.liveupdate.PromotedAccessPolicy
import com.appsfolder.livebridge.liveupdate.SourceChannelStore
import com.appsfolder.livebridge.liveupdate.WearOsLiveUpdatesPolicy
import com.appsfolder.livebridge.liveupdate.networkspeed.NetworkSpeedController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

data class PresentationOverrideUi(
    val titleSource: TitleSource = TitleSource.NOTIFICATION_TITLE,
    val contentSource: ContentSource = ContentSource.NOTIFICATION_TEXT,
    val iconSource: IconSource = IconSource.NOTIFICATION,
    val removeOriginalMessage: Boolean = true,
    val soundMode: SoundMode = SoundMode.DEFAULT,
    val soundUri: String? = null,
    val accentColorMode: AccentColorMode = AccentColorMode.DEFAULT,
    val accentColorArgb: Int? = null,
    val interactiveActions: Boolean = true
) {
    enum class TitleSource { NOTIFICATION_TITLE, APP_TITLE }
    enum class ContentSource { NOTIFICATION_TEXT, NOTIFICATION_TITLE }
    enum class IconSource { NOTIFICATION, APP }
    enum class SoundMode { DEFAULT, CUSTOM, SILENT }
    enum class AccentColorMode { DEFAULT, AUTO, CUSTOM }
}

data class PresentationOverridesUiState(
    val defaultOverride: PresentationOverrideUi = PresentationOverrideUi(),
    val packageOverrides: Map<String, PresentationOverrideUi> = emptyMap()
)

data class ApkDownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long
) {
    val fraction: Float?
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
}

class LiveBridgeRepository(private val appContext: Context) {
    val prefs: ConverterPrefs = ConverterPrefs(appContext)

    private val appsCacheLock = Any()
    private var cachedApps: List<InstalledAppInfo>? = null
    private var cachedAppsAtMs: Long = 0L

    fun initializeServicesOnLaunch() {
        initializeKeepAliveDefaultIfNeeded()
        syncKeepAliveForegroundService()
        syncNetworkSpeedForegroundService()
        syncUpdateCheckSchedule(prefs.getUpdateChecksEnabled())
        runCatching { ShortcutManagerCompat.removeAllDynamicShortcuts(appContext) }
        LiveBridgeTileService.requestStateSync(appContext)
    }

    fun syncUpdateCheckSchedule(enabled: Boolean) {
        UpdateCheckScheduler.sync(appContext, enabled)
    }

    fun onAppResumed() {
        if (prefs.getConverterEnabled() && !LiveUpdateNotificationListenerService.isConnected()) {
            LiveUpdateNotificationListenerService.requestRebindIfEnabled(appContext, "app_resumed")
        }
        LiveUpdateNotificationListenerService.invalidateSnapshotCache()
    }

    fun isNotificationListenerEnabled(): Boolean {
        val enabled = Settings.Secure.getString(appContext.contentResolver, "enabled_notification_listeners")
            ?: return false
        val service = ComponentName(appContext, LiveUpdateNotificationListenerService::class.java)
        return enabled.split(":")
            .mapNotNull(ComponentName::unflattenFromString)
            .any { it == service }
    }

    fun requestNotificationListenerRebind(): Boolean {
        if (!isNotificationListenerEnabled()) return false
        return try {
            NotificationListenerService.requestRebind(
                ComponentName(appContext, LiveUpdateNotificationListenerService::class.java)
            )
            true
        } catch (error: Throwable) {
            Log.e(TAG, "Failed to request listener rebind", error)
            false
        }
    }

    fun isNotificationPermissionGranted(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun getPromotedNotificationAccess(): PromotedAccessState {
        val settingsAvailable = runCatching {
            promotionSettingsIntent().resolveActivity(appContext.packageManager) != null
        }.getOrDefault(false)
        var apiAvailable = false
        val status = if (Build.VERSION.SDK_INT < 36) {
            "unavailable"
        } else {
            try {
                val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val method = manager.javaClass.getMethod("canPostPromotedNotifications")
                apiAvailable = true
                PromotedAccessPolicy.status(
                    apiAvailable = true,
                    granted = method.invoke(manager) as? Boolean,
                    settingsAvailable = settingsAvailable
                )
            } catch (_: NoSuchMethodException) {
                "unavailable"
            } catch (_: Exception) {
                "unknown"
            }
        }
        return PromotedAccessState(
            status = status,
            apiAvailable = apiAvailable,
            settingsAvailable = settingsAvailable
        )
    }

    fun openNotificationListenerSettings(): Boolean {
        return launchSettingsIntent(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) ||
            launchSettingsIntent(appDetailsIntent())
    }

    fun openAppNotificationSettings(): Boolean {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
        }
        return launchSettingsIntent(intent) || launchSettingsIntent(appDetailsIntent())
    }

    fun openPromotedNotificationSettings(): Boolean {
        return launchSettingsIntent(promotionSettingsIntent()) || openAppNotificationSettings()
    }

    fun openDeveloperOptionsSettings(): Boolean {
        val devEnabled = runCatching {
            Settings.Global.getInt(appContext.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        }.getOrDefault(false)
        if (devEnabled && launchSettingsIntent(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))) {
            return true
        }
        return launchSettingsIntent(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)) ||
            launchSettingsIntent(Intent(Settings.ACTION_SETTINGS))
    }

    private fun promotionSettingsIntent(): Intent =
        Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS").apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
        }

    private fun appDetailsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", appContext.packageName, null)
        }

    private fun launchSettingsIntent(intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(appContext.packageManager) == null) {
                false
            } else {
                appContext.startActivity(intent)
                true
            }
        } catch (_: ActivityNotFoundException) {
            false
        } catch (error: SecurityException) {
            Log.e(TAG, "Unable to open settings: ${intent.action}", error)
            false
        }
    }

    fun getAppVersionName(): String {
        return try {
            val info = appContext.packageManager.getPackageInfo(
                appContext.packageName,
                PackageManager.PackageInfoFlags.of(0L)
            )
            info.versionName?.trim().orEmpty()
        } catch (error: Throwable) {
            Log.e(TAG, "Failed to resolve app version", error)
            ""
        }
    }

    fun getDeviceInfo(): DeviceInfoSnapshot = DeviceInfoSnapshot()

    fun applyConverterEnabled(value: Boolean) {
        prefs.setConverterEnabled(value)
        if (!value) {
            LiveUpdateNotifier.clearRuntimeState()
            NotificationManagerCompat.from(appContext).cancelAll()
        } else {
            requestNotificationListenerRebind()
        }
        syncKeepAliveForegroundService()
        syncNetworkSpeedForegroundService()
        com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor.syncNow(appContext)
        com.appsfolder.livebridge.liveupdate.ChargingLiveMonitor.syncNow(appContext)
        LiveBridgeTileService.requestStateSync(appContext)
    }

    fun syncKeepAliveForegroundService() {
        val shouldRun =
            prefs.getConverterEnabled() &&
                prefs.getKeepAliveForegroundEnabled() &&
                isNotificationListenerEnabled()
        if (shouldRun) {
            KeepAliveForegroundService.start(appContext)
        } else {
            KeepAliveForegroundService.stop(appContext)
        }
    }

    fun syncNetworkSpeedForegroundService() {
        NetworkSpeedController.sync(appContext, prefs)
    }

    private fun initializeKeepAliveDefaultIfNeeded() {
        if (prefs.hasKeepAliveForegroundPreference()) return
        val combined = "${Build.MANUFACTURER} ${Build.BRAND} ${Build.FINGERPRINT} ${Build.DISPLAY} ${Build.PRODUCT}"
            .lowercase(Locale.ROOT)
        val markers = listOf(
            "xiaomi", "redmi", "poco", "realme", "oppo", "oneplus", "vivo", "iqoo",
            "huawei", "honor", "zte", "nubia", "meizu", "lenovo",
            "miui", "hyperos", "coloros", "originos", "funtouch", "harmony", "emui"
        )
        if (markers.any(combined::contains)) {
            prefs.setKeepAliveForegroundEnabled(true)
        }
    }

    fun setAppLanguageTag(tag: String) {
        prefs.setAppLanguageTag(tag)
        LiveUpdateNotificationListenerService.invalidateSnapshotCache()
        LiveUpdateNotifier.ensureChannel(appContext)
        syncKeepAliveForegroundService()
        syncNetworkSpeedForegroundService()
        com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor.syncNow(appContext)
        com.appsfolder.livebridge.liveupdate.ChargingLiveMonitor.syncNow(appContext)
        LiveBridgeTileService.requestStateSync(appContext)
        ensureUpdateNotificationChannel()
    }

    fun isWearOsAvailable(): Boolean = WearOsLiveUpdatesPolicy.isAvailable(Build.VERSION.SDK_INT)

    fun isWearOsEnabled(): Boolean =
        !WearOsLiveUpdatesPolicy.isLocalOnly(Build.VERSION.SDK_INT, prefs.getWearOsLiveUpdatesEnabled())

    fun setWearOsEnabled(enabled: Boolean): Boolean {
        if (enabled && !isWearOsAvailable()) return false
        prefs.setWearOsLiveUpdatesEnabled(enabled)
        LiveUpdateNotifier.refreshWearOsBridging(appContext)
        LiveUpdateNotificationListenerService.invalidateSnapshotCache()
        syncNetworkSpeedForegroundService()
        com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor.syncNow(appContext)
        com.appsfolder.livebridge.liveupdate.ChargingLiveMonitor.syncNow(appContext)
        return true
    }

    suspend fun loadInstalledApps(forceRefresh: Boolean = false): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (!forceRefresh) {
                synchronized(appsCacheLock) {
                    val cached = cachedApps
                    if (cached != null && now - cachedAppsAtMs <= INSTALLED_APPS_CACHE_TTL_MS) {
                        return@withContext cached
                    }
                }
            }

            val pm = appContext.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolved = pm.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )

            val entriesByPackage = linkedMapOf<String, InstalledAppInfo>()
            resolved.forEach { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo ?: return@forEach
                val pkg = activityInfo.packageName
                if (pkg == appContext.packageName) return@forEach
                val label = resolveInfo.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                entriesByPackage[pkg] = InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    isSystem = isSystemApp(activityInfo.applicationInfo),
                    iconBitmap = null
                )
            }

            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L)).forEach { packageInfo ->
                val appInfo = packageInfo.applicationInfo ?: return@forEach
                val pkg = packageInfo.packageName.orEmpty()
                if (pkg.isEmpty() || pkg == appContext.packageName) return@forEach
                if (!isSystemApp(appInfo) || entriesByPackage.containsKey(pkg)) return@forEach
                val label = appInfo.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                entriesByPackage[pkg] = InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    isSystem = true,
                    iconBitmap = null
                )
            }

            val result = entriesByPackage.values.sortedBy { it.label.lowercase(Locale.getDefault()) }
            synchronized(appsCacheLock) {
                cachedApps = result
                cachedAppsAtMs = now
            }
            result
        }

    private fun isSystemApp(info: ApplicationInfo?): Boolean {
        if (info == null) return false
        return (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
            (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
    }

    suspend fun loadConversionLogPage(offset: Int, limit: Int): ConversionLogPageResult =
        withContext(Dispatchers.IO) {
            val raw = ConversionLogStore.getEntriesPageRaw(appContext, offset, limit)
            val root = JSONObject(raw)
            val arr = root.optJSONArray("entries") ?: JSONArray()
            val items = (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                ConversionLogItem(
                    logKey = obj.optString("log_key"),
                    sourceKey = obj.optString("source_key"),
                    packageName = obj.optString("package_name"),
                    appLabel = obj.optString("app_label").ifBlank { obj.optString("package_name") },
                    postedAtMs = obj.optLong("posted_at_ms"),
                    title = obj.optString("title"),
                    text = obj.optString("text"),
                    payloadJson = obj.optString("payload_json")
                )
            }
            ConversionLogPageResult(
                entries = items,
                hasMore = root.optBoolean("has_more", false),
                totalCount = root.optInt("total_count", items.size)
            )
        }

    suspend fun trimConversionLogToMaxBytes(maxBytes: Int) = withContext(Dispatchers.IO) {
        prefs.setConversionLogMaxBytes(maxBytes)
        ConversionLogStore.trimToPrefs(appContext, prefs)
    }

    suspend fun clearConversionLog() = withContext(Dispatchers.IO) {
        ConversionLogStore.clear(appContext)
    }

    suspend fun loadSourceChannels(): List<SourceChannelItem> = withContext(Dispatchers.IO) {
        val raw = SourceChannelStore.listJson(appContext, prefs)
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
            val item = arr.optJSONObject(idx) ?: return@mapNotNull null
            SourceChannelItem(
                packageName = item.optString("packageName"),
                appLabel = item.optString("appLabel").ifBlank { item.optString("packageName") },
                channelId = item.optString("channelId"),
                name = item.optString("name").ifBlank { item.optString("channelId") },
                enabled = item.optBoolean("enabled", true)
            )
        }
    }

    suspend fun setSourceChannelEnabled(packageName: String, channelId: String, enabled: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            if (packageName.isBlank() || channelId.isEmpty()) return@withContext false
            val blocked = JSONObject(prefs.getBlockedSourceChannelsRaw())
            val ids = blocked.optJSONArray(packageName) ?: JSONArray()
            val values = (0 until ids.length()).map { ids.getString(it) }.toMutableSet()
            if (enabled) values.remove(channelId) else values.add(channelId)
            if (values.isEmpty()) blocked.remove(packageName) else blocked.put(packageName, JSONArray(values.toList()))
            prefs.setBlockedSourceChannelsRaw(blocked.toString())
            LiveUpdateNotificationListenerService.invalidateSnapshotCache()
            true
        }

    fun loadPresentationOverrides(): PresentationOverridesUiState {
        val parsed = AppPresentationOverridesLoader.get(prefs)
        return PresentationOverridesUiState(
            defaultOverride = parsed.defaultOverride.toUi(),
            packageOverrides = parsed.packageOverrides.mapValues { (_, v) -> v.toUi() }
        )
    }

    fun savePresentationOverrides(state: PresentationOverridesUiState): Boolean {
        val raw = encodePresentationOverrides(state)
        val normalized = AppPresentationOverridesCodec.normalizeForStorage(raw) ?: return false
        prefs.setAppPresentationOverridesRaw(normalized)
        AppPresentationOverridesLoader.invalidate()
        LiveUpdateNotificationListenerService.invalidateSnapshotCache()
        return true
    }

    fun importPresentationOverridesJson(rawJson: String): Boolean {
        val normalized = AppPresentationOverridesCodec.normalizeForStorage(rawJson) ?: return false
        prefs.setAppPresentationOverridesRaw(normalized)
        AppPresentationOverridesLoader.invalidate()
        LiveUpdateNotificationListenerService.invalidateSnapshotCache()
        return true
    }

    suspend fun exportPresentationOverridesToDownloads(): String? = withContext(Dispatchers.IO) {
        val raw = AppPresentationOverridesCodec.normalizeForDownload(prefs.getAppPresentationOverridesRaw())
            ?: return@withContext null
        saveTextToDownloads(raw = raw, filePrefix = "livebridge_app_overrides", extension = "json")
    }

    private fun encodePresentationOverrides(state: PresentationOverridesUiState): String {
        val internalState = AppPresentationOverridesState(
            defaultOverride = state.defaultOverride.toInternal(),
            packageOverrides = state.packageOverrides.mapValues { (_, v) -> v.toInternal() }
        )
        return AppPresentationOverridesCodec.encode(internalState)
    }

    private fun AppPresentationOverride.toUi(): PresentationOverrideUi {
        val t = when (resolvedTitleSource()) {
            NotificationTitleSource.NOTIFICATION_TITLE -> PresentationOverrideUi.TitleSource.NOTIFICATION_TITLE
            NotificationTitleSource.APP_TITLE -> PresentationOverrideUi.TitleSource.APP_TITLE
        }
        val c = when (resolvedContentSource()) {
            NotificationContentSource.NOTIFICATION_TEXT -> PresentationOverrideUi.ContentSource.NOTIFICATION_TEXT
            NotificationContentSource.NOTIFICATION_TITLE -> PresentationOverrideUi.ContentSource.NOTIFICATION_TITLE
        }
        val i = when (iconSource) {
            NotificationIconSource.NOTIFICATION -> PresentationOverrideUi.IconSource.NOTIFICATION
            NotificationIconSource.APP -> PresentationOverrideUi.IconSource.APP
        }
        val sm = when (soundMode) {
            AppNotificationSoundMode.DEFAULT -> PresentationOverrideUi.SoundMode.DEFAULT
            AppNotificationSoundMode.CUSTOM -> PresentationOverrideUi.SoundMode.CUSTOM
            AppNotificationSoundMode.SILENT -> PresentationOverrideUi.SoundMode.SILENT
        }
        val cm = when (accentColorMode) {
            AppAccentColorMode.DEFAULT -> PresentationOverrideUi.AccentColorMode.DEFAULT
            AppAccentColorMode.AUTO -> PresentationOverrideUi.AccentColorMode.AUTO
            AppAccentColorMode.CUSTOM -> PresentationOverrideUi.AccentColorMode.CUSTOM
        }
        return PresentationOverrideUi(
            titleSource = t,
            contentSource = c,
            iconSource = i,
            removeOriginalMessage = removeOriginalMessage,
            soundMode = sm,
            soundUri = normalizedSoundUri(),
            accentColorMode = cm,
            accentColorArgb = normalizedAccentColorArgb(),
            interactiveActions = interactiveActions
        )
    }

    private fun PresentationOverrideUi.toInternal(): AppPresentationOverride {
        val internalSoundMode = when (soundMode) {
            PresentationOverrideUi.SoundMode.DEFAULT -> AppNotificationSoundMode.DEFAULT
            PresentationOverrideUi.SoundMode.CUSTOM -> AppNotificationSoundMode.CUSTOM
            PresentationOverrideUi.SoundMode.SILENT -> AppNotificationSoundMode.SILENT
        }
        val cleanSoundUri = if (internalSoundMode == AppNotificationSoundMode.CUSTOM) {
            soundUri?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            null
        }
        val internalColorMode = when (accentColorMode) {
            PresentationOverrideUi.AccentColorMode.DEFAULT -> AppAccentColorMode.DEFAULT
            PresentationOverrideUi.AccentColorMode.AUTO -> AppAccentColorMode.AUTO
            PresentationOverrideUi.AccentColorMode.CUSTOM -> AppAccentColorMode.CUSTOM
        }
        val cleanColorArgb = if (internalColorMode == AppAccentColorMode.CUSTOM) {
            AppAccentColorPolicy.normalizeOpaqueColor(accentColorArgb)
        } else {
            null
        }
        return AppPresentationOverride(
            iconSource = when (iconSource) {
                PresentationOverrideUi.IconSource.NOTIFICATION -> NotificationIconSource.NOTIFICATION
                PresentationOverrideUi.IconSource.APP -> NotificationIconSource.APP
            },
            titleSource = when (titleSource) {
                PresentationOverrideUi.TitleSource.NOTIFICATION_TITLE -> NotificationTitleSource.NOTIFICATION_TITLE
                PresentationOverrideUi.TitleSource.APP_TITLE -> NotificationTitleSource.APP_TITLE
            },
            contentSource = when (contentSource) {
                PresentationOverrideUi.ContentSource.NOTIFICATION_TEXT -> NotificationContentSource.NOTIFICATION_TEXT
                PresentationOverrideUi.ContentSource.NOTIFICATION_TITLE -> NotificationContentSource.NOTIFICATION_TITLE
            },
            removeOriginalMessage = removeOriginalMessage,
            soundMode = if (internalSoundMode == AppNotificationSoundMode.CUSTOM && cleanSoundUri == null) {
                AppNotificationSoundMode.DEFAULT
            } else {
                internalSoundMode
            },
            soundUri = cleanSoundUri,
            accentColorMode = if (internalColorMode == AppAccentColorMode.CUSTOM && cleanColorArgb == null) {
                AppAccentColorMode.DEFAULT
            } else {
                internalColorMode
            },
            accentColorArgb = cleanColorArgb,
            interactiveActions = interactiveActions
        )
    }

    suspend fun updateRemoteDictionaries(): Boolean = withContext(Dispatchers.IO) {
        try {
            for (option in LiveBridgeConstants.DICTIONARY_LANGUAGES) {
                val url = "${LiveBridgeConstants.DICTIONARY_REMOTE_BASE_URL}/${option.assetFileName}"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "LiveBridge/dictionary-update")
                }
                val raw = try {
                    if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext false
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
                } finally {
                    conn.disconnect()
                }
                if (raw.isEmpty()) return@withContext false
                val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return@withContext false
                if (!prefs.setParserDictionaryLanguageOverrideRaw(option.id, obj.toString(2))) {
                    return@withContext false
                }
            }
            LiveParserDictionaryLoader.invalidate()
            LiveUpdateNotificationListenerService.invalidateSnapshotCache()
            true
        } catch (error: Throwable) {
            Log.w(TAG, "Dictionary update failed", error)
            false
        }
    }

    suspend fun checkAndCacheLatestRelease(): GithubReleaseInfo? {
        val currentVersion = getAppVersionName().ifBlank { "2.3.0" }
        val latest = fetchLatestGithubRelease(currentVersion) ?: return null
        val hasUpdate = VersionCompare.isReleaseNewer(currentVersion, latest.version)
        prefs.setUpdateLastCheckAtMs(System.currentTimeMillis())
        prefs.setUpdateCachedLatestVersion(if (hasUpdate) latest.version else "")
        prefs.setUpdateCachedAvailable(hasUpdate)
        if (hasUpdate && prefs.getUpdateLastNotifiedVersion() != latest.version) {
            if (showUpdateAvailableNotification(latest.version, latest.htmlUrl)) {
                prefs.setUpdateLastNotifiedVersion(latest.version)
            }
        }
        return latest
    }

    suspend fun fetchLatestGithubRelease(currentVersion: String): GithubReleaseInfo? =
        withContext(Dispatchers.IO) {
            try {
                val conn = (URL(LiveBridgeConstants.LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty(
                        "User-Agent",
                        if (currentVersion.isNotBlank()) "LiveBridge/$currentVersion" else "LiveBridge/update-check"
                    )
                }
                val payload = try {
                    if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } finally {
                    conn.disconnect()
                }
                val data = JSONObject(payload)
                val tag = data.optString("tag_name").trim()
                val name = data.optString("name").trim()
                val version = tag.ifEmpty { name }
                if (version.isEmpty()) return@withContext null
                val assets = data.optJSONArray("assets")
                var apkUrl = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val assetName = asset.optString("name").lowercase(Locale.ROOT)
                        val downloadUrl = asset.optString("browser_download_url").trim()
                        if (assetName.endsWith(".apk") && downloadUrl.isNotEmpty()) {
                            apkUrl = downloadUrl
                            break
                        }
                    }
                }
                GithubReleaseInfo(
                    version = version,
                    htmlUrl = data.optString("html_url").trim().ifEmpty { LiveBridgeConstants.PROJECT_RELEASES_URL },
                    body = formatReleaseNotes(data.optString("body")),
                    apkDownloadUrl = apkUrl
                )
            } catch (error: Throwable) {
                Log.w(TAG, "Release check failed", error)
                null
            }
        }

    suspend fun downloadReleaseApk(
        downloadUrl: String,
        currentVersion: String,
        onProgress: (ApkDownloadProgress) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        if (downloadUrl.isBlank()) return@withContext null
        isDownloadingUpdateApk = true
        try {
            var currentUrl = downloadUrl
            var conn: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 6) {
                val next = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("Accept-Encoding", "identity")
                    setRequestProperty(
                        "User-Agent",
                        if (currentVersion.isNotBlank()) "LiveBridge/$currentVersion" else "LiveBridge/updater"
                    )
                }
                val code = next.responseCode
                if (code in 300..399) {
                    val location = next.getHeaderField("Location")?.trim().orEmpty()
                    next.disconnect()
                    if (location.isEmpty()) return@withContext null
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                } else {
                    conn = next
                    break
                }
            }
            val activeConn = conn ?: return@withContext null
            try {
                if (activeConn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                val totalBytes = activeConn.contentLengthLong
                val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
                val targetFile = File(updatesDir, "livebridge-update.apk")
                val tmpFile = File(updatesDir, "livebridge-update.apk.part")
                val bufferSize = 128 * 1024
                val startedAtMs = System.currentTimeMillis()
                BufferedInputStream(activeConn.inputStream, bufferSize).use { input ->
                    BufferedOutputStream(FileOutputStream(tmpFile), bufferSize).use { output ->
                        val buffer = ByteArray(bufferSize)
                        var downloaded = 0L
                        var lastEmitMs = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 150L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastEmitMs = now
                                val elapsedMs = (now - startedAtMs).coerceAtLeast(1L)
                                val bps = (downloaded * 1000L) / elapsedMs
                                onProgress(
                                    ApkDownloadProgress(
                                        downloadedBytes = downloaded,
                                        totalBytes = totalBytes,
                                        bytesPerSecond = bps
                                    )
                                )
                            }
                        }
                        output.flush()
                    }
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tmpFile.renameTo(targetFile)) {
                    tmpFile.copyTo(targetFile, overwrite = true)
                    tmpFile.delete()
                }
                val finalSize = if (totalBytes > 0L) totalBytes else targetFile.length()
                val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                onProgress(
                    ApkDownloadProgress(
                        downloadedBytes = finalSize,
                        totalBytes = finalSize,
                        bytesPerSecond = (finalSize * 1000L) / elapsedMs
                    )
                )
                targetFile
            } finally {
                activeConn.disconnect()
            }
        } catch (error: Throwable) {
            Log.e(TAG, "Failed to download release APK", error)
            null
        } finally {
            isDownloadingUpdateApk = false
        }
    }

    /**
     * Removes leftover update APKs and partial downloads from `cacheDir/updates` once the
     * downloaded version has already been installed (or is corrupt / abandoned for > 24h),
     * preventing a ~21 MB APK from staying in app cache indefinitely.
     */
    fun cleanupStaleUpdateApks() {
        if (isDownloadingUpdateApk) return
        runCatching {
            val updatesDir = File(appContext.cacheDir, "updates")
            if (!updatesDir.exists() || !updatesDir.isDirectory) return
            val files = updatesDir.listFiles() ?: return
            if (files.isEmpty()) {
                updatesDir.delete()
                return
            }
            val pm = appContext.packageManager
            val installedVersionCode = runCatching {
                pm.getPackageInfo(appContext.packageName, 0).longVersionCode
            }.getOrNull() ?: return
            val nowMs = System.currentTimeMillis()
            for (file in files) {
                if (!file.isFile) continue
                val name = file.name.lowercase(Locale.ROOT)
                if (name.endsWith(".part")) {
                    file.delete()
                    continue
                }
                if (name.endsWith(".apk")) {
                    val archiveInfo = runCatching {
                        pm.getPackageArchiveInfo(file.absolutePath, 0)
                    }.getOrNull()
                    val archiveVersionCode = if (archiveInfo != null && archiveInfo.packageName == appContext.packageName) {
                        archiveInfo.longVersionCode
                    } else {
                        null
                    }
                    val fileAgeMs = (nowMs - file.lastModified()).coerceAtLeast(0L)
                    if (UpdateCheckScheduler.shouldDeleteCachedUpdateApk(
                            archiveVersionCode = archiveVersionCode,
                            installedVersionCode = installedVersionCode,
                            fileAgeMs = fileAgeMs
                        )
                    ) {
                        file.delete()
                    }
                }
            }
            if (updatesDir.listFiles().isNullOrEmpty()) {
                updatesDir.delete()
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to clean up cached update APKs", error)
        }
    }

    fun installDownloadedApk(apkFile: File): ApkInstallResult {
        if (!apkFile.exists()) return ApkInstallResult.FAILED
        if (!appContext.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { appContext.startActivity(permIntent) }
            return ApkInstallResult.NEEDS_PERMISSION
        }
        return try {
            val apkUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(installIntent)
            ApkInstallResult.LAUNCHED
        } catch (error: Throwable) {
            Log.e(TAG, "Failed to launch APK installer", error)
            ApkInstallResult.FAILED
        }
    }

    fun formatReleaseNotes(raw: String): String {
        val normalized = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("""<!--[\s\S]*?-->"""), "")
            .trim()
        if (normalized.isEmpty()) return ""
        val lines = mutableListOf<String>()
        for (rawLine in normalized.split('\n')) {
            var line = rawLine.trimEnd()
            if (line.trim().isEmpty()) {
                if (lines.isNotEmpty() && lines.last().isNotEmpty()) lines.add("")
                continue
            }
            line = line
                .replace(Regex("""^#{1,6}\s*"""), "")
                .replace(Regex("""^[-*]\s+"""), "• ")
                .replace(Regex("""^\d+\.\s+"""), "• ")
                .replace(Regex("""!\[[^\]]*\]\([^)]*\)"""), "")
                .replace(Regex("""\[([^\]]+)\]\([^)]*\)"""), "$1")
                .replace(Regex("""`([^`]+)`"""), "$1")
                .replace(Regex("""\*\*([^*]+)\*\*"""), "$1")
                .replace(Regex("""__([^_]+)__"""), "$1")
                .trimEnd()
            if (line.trim().isNotEmpty()) lines.add(line)
        }
        return lines.joinToString("\n").replace(Regex("""\n{3,}"""), "\n\n").trim()
    }

    fun showUpdateAvailableNotification(version: String, releaseUrl: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isNotificationPermissionGranted()) {
            return false
        }
        val manager = NotificationManagerCompat.from(appContext)
        if (!manager.areNotificationsEnabled()) return false
        ensureUpdateNotificationChannel()

        val openUpdaterIntent = Intent(appContext, com.appsfolder.livebridge.MainActivity::class.java).apply {
            putExtra(com.appsfolder.livebridge.MainActivity.EXTRA_OPEN_UPDATES, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val contentIntent = PendingIntent.getActivity(
            appContext,
            UPDATE_NOTIFICATION_ID,
            openUpdaterIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = NativeAppStrings.text(
            appContext,
            "LiveBridge update available",
            "Доступно обновление LiveBridge",
            "Actualización de LiveBridge disponible",
            "LiveBridge-Update verfügbar"
        )
        val content = NativeAppStrings.text(
            appContext,
            "New version: $version",
            "Новая версия: $version",
            "Nueva versión: $version",
            "Neue Version: $version"
        )

        val notification = NotificationCompat.Builder(appContext, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_liveupdate)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        manager.notify(UPDATE_NOTIFICATION_ID, notification)
        return true
    }

    fun ensureUpdateNotificationChannel() {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val name = NativeAppStrings.text(
            appContext,
            "LiveBridge Updates",
            "Обновления LiveBridge",
            "Actualizaciones de LiveBridge",
            "LiveBridge-Updates"
        )
        val description = NativeAppStrings.text(
            appContext,
            "LiveBridge app update notifications",
            "Уведомления об обновлениях LiveBridge",
            "Notificaciones de actualizaciones de LiveBridge",
            "Benachrichtigungen über LiveBridge-Updates"
        )
        val existing = manager.getNotificationChannel(UPDATE_CHANNEL_ID)
        if (existing != null && existing.name == name && existing.description == description) return
        val channel = existing ?: NotificationChannel(
            UPDATE_CHANNEL_ID,
            name,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        channel.name = name
        channel.description = description
        manager.createNotificationChannel(channel)
    }

    suspend fun saveSettingsBackupToDownloads(): String? = withContext(Dispatchers.IO) {
        saveTextToDownloads(
            raw = prefs.exportSettingsBackupJson(),
            filePrefix = "livebridge_settings",
            extension = "lbst",
            mimeType = "application/json"
        )
    }

    suspend fun importSettingsBackup(raw: String): Boolean = withContext(Dispatchers.IO) {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return@withContext false
        val imported = prefs.importSettingsBackupJson(trimmed)
        if (imported) {
            LiveUpdateNotifier.refreshWearOsBridging(appContext)
            AppPresentationOverridesLoader.invalidate()
            LiveParserDictionaryLoader.invalidate()
            ConversionLogStore.trimToPrefs(appContext, prefs)
            LiveUpdateNotifier.ensureChannel(appContext)
            applyConverterEnabled(prefs.getConverterEnabled())
            LiveBridgeTileService.requestStateSync(appContext)
        }
        imported
    }

    suspend fun buildDebugReportJson(): String = withContext(Dispatchers.IO) {
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val localNow = OffsetDateTime.now(zone)
        val deviceInfo = getDeviceInfo()
        val promoted = getPromotedNotificationAccess()
        val sourceChannelsJson = runCatching {
            JSONArray(SourceChannelStore.listJson(appContext, prefs))
        }.getOrDefault(JSONArray())

        val payload = JSONObject().apply {
            put("schema", "livebridge_bug_report_v2")
            put("generated_at_utc", now.toString())
            put("generated_at_local", localNow.toString())
            put("timezone_name", TimeZone.getDefault().id)
            put("timezone_offset_minutes", localNow.offset.totalSeconds / 60)
            put("locale", Locale.getDefault().toLanguageTag())
            put(
                "platform",
                JSONObject().apply {
                    put("os", "android")
                    put("sdk_int", Build.VERSION.SDK_INT)
                    put("release", Build.VERSION.RELEASE)
                }
            )
            put(
                "app",
                JSONObject().apply {
                    put("version", getAppVersionName())
                    put("latest_release_version", prefs.getUpdateCachedLatestVersion())
                    put("update_available", prefs.getUpdateCachedAvailable())
                }
            )
            put(
                "device",
                JSONObject().apply {
                    put("label", deviceInfo.label)
                    put("manufacturer", deviceInfo.manufacturer)
                    put("brand", deviceInfo.brand)
                    put("market_name", deviceInfo.marketName)
                    put("model", deviceInfo.model)
                    put("raw_model", deviceInfo.rawModel)
                    put("product", deviceInfo.product)
                    put("device", deviceInfo.device)
                    put("board", deviceInfo.board)
                    put("hardware", deviceInfo.hardware)
                    put("bootloader", deviceInfo.bootloader)
                    put("host", deviceInfo.host)
                    put("id", deviceInfo.id)
                    put("tags", deviceInfo.tags)
                    put("type", deviceInfo.type)
                    put("user", deviceInfo.user)
                    put("display", deviceInfo.display)
                    put("fingerprint", deviceInfo.fingerprint)
                    put("is_pixel", deviceInfo.isPixel)
                    put("is_samsung", deviceInfo.isSamsung)
                    put("is_aosp_device", deviceInfo.isAospDevice)
                    put("hide_live_updates_promotion", deviceInfo.shouldHideLiveUpdatesPromotion)
                }
            )
            put(
                "permissions",
                JSONObject().apply {
                    put("listener_enabled", isNotificationListenerEnabled())
                    put("notifications_granted", isNotificationPermissionGranted())
                    put("can_post_promoted", promoted.granted)
                    put(
                        "promoted_access",
                        JSONObject().apply {
                            put("status", promoted.status)
                            put("apiAvailable", promoted.apiAvailable)
                            put("settingsAvailable", promoted.settingsAvailable)
                        }
                    )
                }
            )
            put(
                "settings",
                JSONObject().apply {
                    put("converter_enabled", prefs.getConverterEnabled())
                    put("keep_alive_foreground_enabled", prefs.getKeepAliveForegroundEnabled())
                    put("hide_from_recents_enabled", prefs.getHideFromRecentsEnabled())
                    put("conversion_log_enabled", prefs.getConversionLogEnabled())
                    put("conversion_log_max_bytes", prefs.getConversionLogMaxBytes())
                    put("network_speed_enabled", prefs.getNetworkSpeedEnabled())
                    put("wear_os_live_updates_available", isWearOsAvailable())
                    put("wear_os_live_updates_enabled", isWearOsEnabled())
                    put("network_speed_hide_when_locked", prefs.getNetworkSpeedHideWhenLocked())
                    put("network_speed_min_threshold_bytes_per_second", prefs.getNetworkSpeedMinThresholdBytesPerSecond())
                    put("sync_dnd_enabled", prefs.getSyncDndEnabled())
                    put("prevent_mirror_dismiss_enabled", prefs.getPreventMirrorDismissEnabled())
                    put("hide_lockscreen_content_enabled", prefs.getHideLockscreenContentEnabled())
                    put("converted_notification_vibration_enabled", prefs.getConvertedNotificationVibrationEnabled())
                    put("converted_notification_sound_enabled", prefs.getConvertedNotificationSoundEnabled())
                    put("per_app_notification_sound_enabled", prefs.getPerAppNotificationSoundEnabled())
                    put("hints_disabled", prefs.getHintsDisabled())
                    put("update_checks_enabled", prefs.getUpdateChecksEnabled())
                    put("app_language", prefs.getAppLanguageTag())
                    put("app_theme_mode", prefs.getAppThemeMode())
                    put("haptics_enabled", prefs.getHapticsEnabled())
                    put("only_with_progress", prefs.getOnlyWithProgress())
                    put("text_progress_enabled", prefs.getTextProgressEnabled())
                    put("smart_detection_enabled", prefs.getSmartStatusDetectionEnabled())
                    put("smart_media_playback_enabled", prefs.getSmartMediaPlaybackEnabled())
                    put("smart_media_playback_show_on_lock_screen", prefs.getSmartMediaPlaybackShowOnLockScreen())
                    put("smart_media_playback_use_symbols_in_player", prefs.getSmartMediaPlaybackUseSymbolsInPlayer())
                    put("smart_calls_enabled", prefs.getSmartCallsEnabled())
                    put("smart_navigation_enabled", prefs.getSmartNavigationEnabled())
                    put("smart_weather_enabled", prefs.getSmartWeatherEnabled())
                    put("smart_external_devices_enabled", prefs.getSmartExternalDevicesEnabled())
                    put("smart_external_devices_ignore_debugging", prefs.getSmartExternalDevicesIgnoreDebugging())
                    put("smart_vpn_enabled", prefs.getSmartVpnEnabled())
                    put("otp_detection_enabled", prefs.getOtpDetectionEnabled())
                    put("otp_auto_copy_enabled", prefs.getOtpAutoCopyEnabled())
                    put("otp_auto_clear_seconds", prefs.getOtpAutoClearSeconds())
                    put("aosp_cutting_enabled", prefs.getAospCuttingEnabled())
                    put("aosp_cutting_length", prefs.getAospCuttingLength())
                    put("animated_island_enabled", prefs.getAnimatedIslandEnabled())
                    put("animated_island_update_frequency_ms", prefs.getAnimatedIslandUpdateFrequencyMs())
                    put("hyper_bridge_enabled", prefs.getHyperBridgeEnabled())
                    put("notification_dedup_enabled", prefs.getNotificationDedupEnabled())
                    put("notification_dedup_mode", prefs.getNotificationDedupMode())
                    put("bug_report_auto_copy_enabled", prefs.getBugReportAutoCopyEnabled())
                }
            )
            put(
                "rules",
                JSONObject().apply {
                    put("package_mode", prefs.getPackageMode())
                    put("source_channels", sourceChannelsJson)
                    put("package_rules", JSONArray(parsePackageRulesSet(prefs.getPackageRulesRaw()).sorted()))
                    put("bypass_package_rules", JSONArray(parsePackageRulesSet(prefs.getBypassPackageRulesRaw()).sorted()))
                    put("otp_package_mode", prefs.getOtpPackageMode())
                    put("otp_package_rules", JSONArray(parsePackageRulesSet(prefs.getOtpPackageRulesRaw()).sorted()))
                    put("smart_package_mode", prefs.getSmartPackageMode())
                    put("smart_package_rules", JSONArray(parsePackageRulesSet(prefs.getSmartPackageRulesRaw()).sorted()))
                }
            )
            put(
                "additional_state",
                JSONObject().apply {
                    put("has_custom_parser_dictionary", prefs.hasCustomParserDictionary())
                    put(
                        "parser_dictionary_enabled_languages",
                        JSONArray(prefs.getParserDictionaryEnabledLanguageIds().sorted())
                    )
                    put("app_presentation_overrides_length", prefs.getAppPresentationOverridesRaw().length)
                }
            )
        }
        payload.toString(2)
    }

    private fun saveTextToDownloads(
        raw: String,
        filePrefix: String,
        extension: String = "json",
        mimeType: String = "application/json"
    ): String? {
        val resolver = appContext.contentResolver
        val normalizedExt = extension.trim().trimStart('.').ifBlank { "json" }
        val fileName = "${filePrefix}_${System.currentTimeMillis()}.$normalizedExt"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8).use { writer ->
                if (writer == null) throw IllegalStateException("Unable to open output stream for $uri")
                writer.write(raw)
                writer.flush()
            }
            val publishValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(uri, publishValues, null, null)
            uri.toString()
        } catch (error: Throwable) {
            Log.e(TAG, "Failed to save $filePrefix to Downloads", error)
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    companion object {
        private const val TAG = "LiveBridgeRepository"
        private const val INSTALLED_APPS_CACHE_TTL_MS = 10 * 60 * 1000L
        private const val UPDATE_CHANNEL_ID = "livebridge_update_checks"
        private const val UPDATE_NOTIFICATION_ID = 32001

        @Volatile
        private var isDownloadingUpdateApk: Boolean = false
    }
}
