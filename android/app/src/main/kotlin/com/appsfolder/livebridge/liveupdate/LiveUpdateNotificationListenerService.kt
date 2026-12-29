package com.appsfolder.livebridge.liveupdate

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.appsfolder.livebridge.liveupdate.networkspeed.NetworkSpeedController
import com.appsfolder.livebridge.wear.WearBridge
import kotlin.math.min

class LiveUpdateNotificationListenerService : NotificationListenerService() {
    private val prefs by lazy { ConverterPrefs(applicationContext) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val processingHandler = NotificationProcessing.handler
    private val refreshPolicy = SnapshotRefreshPolicy()
    private val sourceLifecycle = NotificationProcessing.sourceLifecycle
    private val originalRemovalPolicy = NotificationProcessing.originalRemovalPolicy
    private var lastSettings: Map<String, *>? = null
    private var lastInterruptionFilter: Int? = null
    @Volatile
    private var destroyed = false
    private val selfDismissLock = Any()
    private val selfDismissedSourceKeys = mutableSetOf<String>()
    private val snoozedMirroredDigests = mutableMapOf<String, Int>()
    private val legacySnoozedDigests = mutableMapOf<String, Int>()
    private val fastPollSnoozedKeys = mutableSetOf<String>()
    private var snoozedPollScheduled = false
    private var rebindAttempts = 0
    private var rebindScheduled = false
    private var snapshotSyncScheduled = false
    @Volatile
    private var listenerConnected = false

    private val rebindRunnable = object : Runnable {
        override fun run() {
            rebindScheduled = false
            if (listenerConnected || !isListenerEnabled(applicationContext)) {
                return
            }
            requestRebindIfEnabled(applicationContext, "listener_disconnected")
            rebindAttempts++
            scheduleRebind("retry")
        }
    }

    private val snoozedPollRunnable = object : Runnable {
        override fun run() {
            snoozedPollScheduled = false
            if (destroyed || !listenerConnected) return
            processingHandler.post {
                if (destroyed || !listenerConnected) return@post
                if (!prefs.getConverterEnabled()) {
                    snoozedMirroredDigests.clear()
                    legacySnoozedDigests.clear()
                    fastPollSnoozedKeys.clear()
                    return@post
                }
                syncSnoozedLiveUpdates()
                if (fastPollSnoozedKeys.isNotEmpty() && !destroyed && listenerConnected) {
                    mainHandler.post { scheduleSnoozedPoll() }
                }
            }
        }
    }

    private val snapshotSyncRunnable = object : Runnable {
        override fun run() {
            snapshotSyncScheduled = false
            if (!listenerConnected) {
                return
            }
            processingHandler.post {
                if (destroyed || !listenerConnected) return@post
                try {
                    val settings = prefs.runtimeSettingsSnapshot()
                    val filter = (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                        .currentInterruptionFilter
                    val previousFilter = lastInterruptionFilter
                    val dndJustEnded = previousFilter != null &&
                        isDndInterruptionFilter(previousFilter) &&
                        !isDndInterruptionFilter(filter)
                    if (settings != lastSettings || filter != lastInterruptionFilter) {
                        refreshPolicy.invalidate()
                        lastSettings = settings
                        lastInterruptionFilter = filter
                    }
                    if (!prefs.getConverterEnabled()) {
                        refreshPolicy.invalidate()
                        mainHandler.post { if (!destroyed) scheduleSnapshotSync() }
                        return@post
                    }
                    val snapshots = activeNotifications?.toList()
                        ?: throw IllegalStateException("Notification snapshot unavailable")
                    reconcileSources(snapshots)
                    syncSnoozedLiveUpdates(snapshots)
                    refreshPolicy.retain(snapshots.mapTo(mutableSetOf()) { it.key })
                    for (sbn in snapshots) {
                        if (sbn.packageName == packageName) continue
                        if (!refreshPolicy.needsRefresh(
                                sbn.key, sbn.postTime, SystemClock.elapsedRealtime(),
                                LiveUpdateNotifier.needsPeriodicRefresh(sbn.notification)
                            )) continue
                        processSafely(
                            sbn = sbn,
                            fromRecoveryScan = true,
                            suppressAlert = dndJustEnded
                        )
                    }
                } catch (error: Throwable) {
                    Log.w(TAG, "Snapshot sync failed", error)
                    listenerConnected = false
                    mainHandler.post { scheduleRebind("snapshot_sync_failed") }
                }
                mainHandler.post { if (!destroyed) scheduleSnapshotSync() }
            }
            return
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeInstance = this

        if (!prefs.getConverterEnabled()) {
            LiveUpdateNotifier.clearRuntimeState()
            NotificationManagerCompat.from(applicationContext).cancelAll()
        }

        LiveUpdateNotifier.ensureChannel(applicationContext)
        NetworkSpeedController.sync(applicationContext, prefs)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        listenerConnected = true
        mainHandler.removeCallbacks(rebindRunnable)
        rebindAttempts = 0
        rebindScheduled = false
        KeepAliveForegroundService.sync(applicationContext, prefs)
        NetworkSpeedController.sync(applicationContext, prefs)
        AccessoryBatteryLiveMonitor.start(applicationContext)
        ChargingLiveMonitor.start(applicationContext)
        scheduleSnapshotSync()

        if (!prefs.getConverterEnabled()) {
            LiveUpdateNotifier.clearRuntimeState()
            NotificationManagerCompat.from(applicationContext).cancelAll()
            scheduleSnapshotSync()
            return
        }

        processingHandler.post {
            if (destroyed || !listenerConnected) return@post
            recoverStaleSnoozedInteractiveNotifications()
            refreshPolicy.invalidate()
            val snapshots = try {
                activeNotifications?.toList()
            } catch (error: Throwable) {
                Log.w(TAG, "Unable to read active notifications on connect", error)
                null
            } ?: return@post
            reconcileSources(snapshots)
            syncSnoozedLiveUpdates(snapshots)
            for (sbn in snapshots) {
                if (sbn.packageName != packageName) {
                    processSafely(sbn, fromRecoveryScan = true, suppressAlert = true)
                }
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        listenerConnected = false
        mainHandler.removeCallbacks(snapshotSyncRunnable)
        mainHandler.removeCallbacks(snoozedPollRunnable)
        snapshotSyncScheduled = false
        snoozedPollScheduled = false
        scheduleRebind("listener_disconnected")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) {
            return
        }
        processingHandler.post {
            if (!destroyed) {
                val digest = contentDigest(sbn)
                val hadTrackedSnooze = snoozedMirroredDigests.containsKey(sbn.key) ||
                    legacySnoozedDigests.containsKey(sbn.key)
                val wasUnchangedSnoozeExpiry = (snoozedMirroredDigests[sbn.key] == digest) ||
                    (legacySnoozedDigests[sbn.key] == digest)
                val wasIntentionallyRemoved = sourceLifecycle.posted(sbn.key)
                snoozedMirroredDigests.remove(sbn.key)
                legacySnoozedDigests.remove(sbn.key)
                fastPollSnoozedKeys.remove(sbn.key)

                if (wasUnchangedSnoozeExpiry) {
                    // Android's 24h snooze timer expired on an unchanged notification.
                    // Never resurrect a dismissed mirror or re-alert the user hours later.
                    if (isStaleNonOngoingNotification(sbn) && !LiveUpdateNotifier.hasActiveMirrorForSourceKey(sbn.key)) {
                        refreshPolicy.record(sbn.key, sbn.postTime, SystemClock.elapsedRealtime())
                        return@post
                    }
                    if (LiveUpdateNotifier.isUserDismissed(applicationContext, sbn.key)) {
                        reSnoozeIfStillHidden(sbn)
                        refreshPolicy.record(sbn.key, sbn.postTime, SystemClock.elapsedRealtime())
                        return@post
                    }
                    processSafely(sbn, fromRecoveryScan = false, suppressAlert = true)
                    return@post
                }

                // Skip clearable non-ongoing notifications whose postTime is already hours/10m+ old
                // (e.g. a leftover 24h snooze expiring after a process restart).
                if (isStaleNonOngoingNotification(sbn) && !LiveUpdateNotifier.hasActiveMirrorForSourceKey(sbn.key)) {
                    refreshPolicy.record(sbn.key, sbn.postTime, SystemClock.elapsedRealtime())
                    return@post
                }

                if (wasIntentionallyRemoved && !hadTrackedSnooze) {
                    LiveUpdateNotifier.reviveSourceKeyOnFreshPost(applicationContext, sbn.key)
                }
                processSafely(sbn)
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        processingHandler.post {
            if (destroyed) return@post
            if (sbn.packageName == packageName) {
                WearBridge.cancelLiveUpdate(applicationContext, sbn.id, force = true)
                LiveUpdateNotifier.handleMirroredRemoved(applicationContext, sbn)
                return@post
            }
            if (consumeSelfDismissedSourceKey(sbn.key)) {
                refreshPolicy.remove(sbn.key)
                return@post
            }
            if (!sourceLifecycle.removed(sbn.key)) return@post
            // Rebuild any remaining members of an aggregate on the next snapshot.
            refreshPolicy.invalidate()
            refreshPolicy.remove(sbn.key)
            try {
                LiveUpdateNotifier.cancelMirrored(applicationContext, sbn)
            } catch (error: Throwable) {
                Log.e(TAG, "Failed to process removed notification: ${sbn.key}", error)
            }
        }
    }

    override fun onDestroy() {
        destroyed = true
        listenerConnected = false
        AccessoryBatteryLiveMonitor.stop(applicationContext)
        ChargingLiveMonitor.stop(applicationContext)
        mainHandler.removeCallbacksAndMessages(null)
        rebindScheduled = false
        snapshotSyncScheduled = false
        snoozedPollScheduled = false
        snoozedMirroredDigests.clear()
        legacySnoozedDigests.clear()
        fastPollSnoozedKeys.clear()
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    private fun isSourceNotificationActive(key: String): Boolean? {
        return try {
            activeNotifications?.any { it.key == key } ?: false
        } catch (_: Throwable) {
            null
        }
    }

    private fun reconcileSources(snapshots: List<StatusBarNotification>) {
        val activeKeys = snapshots.asSequence().filter { it.packageName != packageName }.map { it.key }.toMutableSet()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { snoozedNotifications }.getOrNull()?.forEach { sbn ->
                if (sbn.packageName != packageName) activeKeys.add(sbn.key)
            }
        }
        val missing = sourceLifecycle.reconcile(activeKeys, LiveUpdateNotifier.trackedSourceKeys())
        if (missing.isNotEmpty()) refreshPolicy.invalidate()
        for (key in missing) {
            refreshPolicy.remove(key)
            snoozedMirroredDigests.remove(key)
            legacySnoozedDigests.remove(key)
            fastPollSnoozedKeys.remove(key)
            LiveUpdateNotifier.cancelMirroredSourceKey(applicationContext, key)
        }
    }

    private fun isDndInterruptionFilter(filter: Int): Boolean {
        return when (filter) {
            NotificationManager.INTERRUPTION_FILTER_NONE,
            NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            NotificationManager.INTERRUPTION_FILTER_ALARMS -> true
            else -> false
        }
    }

    private fun isStaleNonOngoingNotification(sbn: StatusBarNotification): Boolean {
        val extras = sbn.notification.extras
        val hasProgress = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0 ||
            extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        return StaleNotificationPolicy.isStaleNonOngoing(
            nowMs = System.currentTimeMillis(),
            postTimeMs = sbn.postTime,
            isOngoing = sbn.isOngoing,
            isClearable = sbn.isClearable,
            hasProgress = hasProgress
        )
    }

    private fun reSnoozeIfStillHidden(sbn: StatusBarNotification) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !prefs.getConverterEnabled()) return
        val extras = sbn.notification.extras
        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, -1)
        val progressIndeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val shouldSnooze = OriginalDismissStrategy.shouldSnoozeInsteadOfCancel(
            isOngoing = sbn.isOngoing,
            isClearable = sbn.isClearable,
            isProgressDedup = false,
            progressMax = progressMax,
            progressIndeterminate = progressIndeterminate
        )
        if (!shouldSnooze) return
        val overridesState = AppPresentationOverridesLoader.get(prefs)
        if (!overridesState.resolve(sbn.packageName.lowercase()).removeOriginalMessage) return
        runCatching {
            rememberSelfDismissedSourceKey(sbn.key)
            snoozeNotification(sbn.key, ONGOING_SNOOZE_DURATION_MS)
            snoozedMirroredDigests[sbn.key] = contentDigest(sbn)
        }
    }

    private fun processSafely(
        sbn: StatusBarNotification,
        fromRecoveryScan: Boolean = false,
        suppressAlert: Boolean = false
    ) {
        try {
            if (fromRecoveryScan &&
                isStaleNonOngoingNotification(sbn) &&
                !LiveUpdateNotifier.hasActiveMirrorForSourceKey(sbn.key)
            ) {
                refreshPolicy.record(sbn.key, sbn.postTime, SystemClock.elapsedRealtime())
                return
            }
            if (processIncomingNotification(sbn, suppressAlert = suppressAlert)) {
                refreshPolicy.record(sbn.key, sbn.postTime, SystemClock.elapsedRealtime())
            } else {
                refreshPolicy.remove(sbn.key)
            }
        } catch (error: Throwable) {
            Log.e(TAG, "Failed to process notification: ${sbn.key}", error)
        }
    }

    private fun processIncomingNotification(
        sbn: StatusBarNotification,
        suppressAlert: Boolean = false
    ): Boolean {
        val ranking = Ranking()
        val hasRanking = try {
            currentRanking.getRanking(sbn.key, ranking)
        } catch (_: Exception) { false }
        val sourceChannel = if (hasRanking && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ranking.channel
        } else {
            null
        }
        val channelName = sourceChannel?.name?.toString()
        SourceChannelStore.observe(applicationContext, sbn.packageName, sbn.notification.channelId, channelName)
        LiveUpdateNotifier.recordSourceChannelSound(sbn.packageName, sbn.notification.channelId, sourceChannel)
        if (prefs.getConverterEnabled() &&
            prefs.getAccessoryBatteryLiveEnabled() &&
            AccessoryBatteryLiveMonitor.hasBluetoothConnectPermission(applicationContext) &&
            sbn.packageName.equals("com.android.bluetooth", ignoreCase = true) &&
            AccessoryBatteryPolicy.detect(
                packageName = sbn.packageName,
                channelId = sbn.notification.channelId,
                title = extractLogTitle(sbn),
                text = extractLogText(sbn.notification)
            ) != null
        ) {
            // Suppress duplicate system "Battery power low" alert since Live accessory battery shows it directly.
            runCatching {
                if (sbn.isOngoing || !sbn.isClearable) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        snoozeNotification(sbn.key, ONGOING_SNOOZE_DURATION_MS)
                    }
                } else {
                    cancelNotification(sbn.key)
                }
            }
            AccessoryBatteryLiveMonitor.syncNow(applicationContext)
            return true
        }
        val result = LiveUpdateNotifier.maybeMirror(applicationContext, prefs, sbn, suppressAlert = suppressAlert)
        if (!prefs.getConverterEnabled()) return false
        if (result.mirrored) {
            ConversionLogStore.upsertMirroredNotification(
                context = applicationContext,
                prefs = prefs,
                sbn = sbn,
                title = extractLogTitle(sbn),
                text = extractLogText(sbn.notification)
            )
        }
        maybeDismissOriginalSource(sbn, result)
        return !result.retryNeeded
    }

    private fun extractLogTitle(sbn: StatusBarNotification): String {
        val extras = sbn.notification.extras
        return extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
            ?: AppMetadataCache.get(applicationContext, sbn.packageName).label
    }

    private fun extractLogText(notification: android.app.Notification): String {
        val extras = notification.extras
        val direct = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
                ?.joinToString("\n")
                ?.takeIf { it.isNotEmpty() }
        if (direct != null) return direct
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            @Suppress("DEPRECATION")
            val latestMessage = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                ?.let(Notification.MessagingStyle.Message::getMessagesFromBundleArray)
                ?.asReversed()
                ?.firstOrNull { !it.text.isNullOrBlank() }
                ?.text
                ?.toString()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            if (latestMessage != null) return latestMessage
        }
        return ""
    }

    private fun maybeDismissOriginalSource(
        sbn: StatusBarNotification,
        result: LiveUpdateNotifier.MirrorResult
    ) {
        if (!result.mirrored) {
            return
        }
        if (result.retainOriginal) {
            return
        }
        val overridesState = AppPresentationOverridesLoader.get(prefs)
        val pkgLower = sbn.packageName.lowercase()
        val hasExplicitPkgOverride = overridesState.packageOverrides.containsKey(pkgLower)
        val appPresentationRemoveOriginal = overridesState.resolve(pkgLower).removeOriginalMessage
        val shouldDismiss = if (hasExplicitPkgOverride) {
            appPresentationRemoveOriginal
        } else {
            appPresentationRemoveOriginal || when (result.dedupKind) {
                LiveUpdateNotifier.MirrorDedupKind.OTP -> {
                    prefs.getOtpRemoveOriginalMessageEnabled() &&
                        prefs.isOtpPackageAllowed(sbn.packageName)
                }
                LiveUpdateNotifier.MirrorDedupKind.STATUS -> {
                    prefs.getSmartRemoveOriginalMessageEnabled() &&
                        prefs.isSmartPackageAllowed(sbn.packageName)
                }
                LiveUpdateNotifier.MirrorDedupKind.PROGRESS -> {
                    prefs.getSmartRemoveOriginalMessageEnabled()
                }
                else -> false
            }
        }
        if (!shouldDismiss) {
            return
        }

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, -1)
        val progressIndeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val messagingTail = extractMessagingTail(extras)
        val contentRevision = "$title\n${extractLogText(sbn.notification)}\n$messagingTail\n$progress/$progressMax/$progressIndeterminate".hashCode()
        val removalKey = "${sbn.packageName}|${sbn.notification.channelId}|${sbn.id}|$contentRevision"
        if (!originalRemovalPolicy.mayRemove(removalKey, SystemClock.elapsedRealtime(), persistent = false)) return
        rememberSelfDismissedSourceKey(sbn.key)
        sourceLifecycle.retainMirrorAfterRemoval(sbn.key)
        val shouldSnooze = OriginalDismissStrategy.shouldSnoozeInsteadOfCancel(
            isOngoing = sbn.isOngoing,
            isClearable = sbn.isClearable,
            isProgressDedup = result.dedupKind == LiveUpdateNotifier.MirrorDedupKind.PROGRESS,
            progressMax = progressMax,
            progressIndeterminate = progressIndeterminate
        )
        try {
            if (shouldSnooze) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    snoozeNotification(sbn.key, ONGOING_SNOOZE_DURATION_MS)
                    // Track snoozed notification so syncSnoozedLiveUpdates pulls live progress
                    // and ongoing status updates from getSnoozedNotifications() (zero duplicates!).
                    snoozedMirroredDigests[sbn.key] = contentDigest(sbn)
                    if (isLiveProgressOrStore(sbn)) {
                        fastPollSnoozedKeys.add(sbn.key)
                        mainHandler.post { scheduleSnoozedPoll() }
                    }
                }
            } else {
                cancelNotification(sbn.key)
            }
        } catch (error: Throwable) {
            sourceLifecycle.cancelRetention(sbn.key)
            forgetSelfDismissedSourceKey(sbn.key)
            Log.e(TAG, "Failed to auto-dismiss original notification: ${sbn.key}", error)
        }
    }

    private fun extractMessagingTail(extras: android.os.Bundle): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return ""
        @Suppress("DEPRECATION")
        return extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            ?.let(Notification.MessagingStyle.Message::getMessagesFromBundleArray)
            ?.let { msgs -> "${msgs.size}:${msgs.lastOrNull()?.text?.toString().orEmpty()}" }
            .orEmpty()
    }

    private fun hasInteractiveSourceActions(notification: Notification): Boolean {
        if (notification.actions?.any { it.actionIntent != null } == true) return true
        return runCatching {
            Notification.WearableExtender(notification).actions.any { it.actionIntent != null }
        }.getOrDefault(false)
    }

    private fun isClearableInteractiveSnoozeCandidate(sbn: StatusBarNotification): Boolean {
        val extras = sbn.notification.extras
        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, -1)
        val progressIndeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val shouldBeSnoozed = OriginalDismissStrategy.shouldSnoozeInsteadOfCancel(
            isOngoing = sbn.isOngoing,
            isClearable = sbn.isClearable,
            isProgressDedup = false,
            progressMax = progressMax,
            progressIndeterminate = progressIndeterminate
        )
        return !shouldBeSnoozed && !isLiveProgressOrStore(sbn) && hasInteractiveSourceActions(sbn.notification)
    }

    /**
     * Releases any clearable, non-ongoing, non-progress notifications that v2.5.14/v2.5.15
     * snoozed for 24h because they had interactive actions (e.g. WhatsApp Reply / Mark as read).
     * If Android keeps a snoozed key in SnoozeHelper despite snoozeNotification(key, 1L),
     * we record its current digest in [legacySnoozedDigests] so any NEW incoming message on that
     * key still gets mirrored until the source app cancels it or the old snooze expires.
     */
    private fun recoverStaleSnoozedInteractiveNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nowMs = System.currentTimeMillis()
        prefs.ensureLegacyInteractiveSnoozeRecoveryWindow(nowMs, ONGOING_SNOOZE_DURATION_MS)
        if (!prefs.isLegacyInteractiveSnoozeRecoveryActive(nowMs)) return
        val snoozed = runCatching { snoozedNotifications?.toList() }.getOrNull().orEmpty()
        for (sbn in snoozed) {
            if (sbn.packageName == packageName) continue
            if (isClearableInteractiveSnoozeCandidate(sbn)) {
                runCatching { snoozeNotification(sbn.key, 1L) }
                legacySnoozedDigests.putIfAbsent(sbn.key, contentDigest(sbn))
            }
        }
    }

    private fun contentDigest(sbn: StatusBarNotification): Int {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, -1)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val messagingTail = extractMessagingTail(extras)
        return "$title\n${extractLogText(sbn.notification)}\n$messagingTail\n$progress/$progressMax/$indeterminate\n${sbn.postTime}".hashCode()
    }

    private fun isLiveProgressOrStore(sbn: StatusBarNotification): Boolean {
        val extras = sbn.notification.extras
        return extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0 ||
            extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false) ||
            sbn.packageName.equals("com.android.vending", ignoreCase = true)
    }

    /**
     * Polls Android's SnoozeHelper (`getSnoozedNotifications()`) for live updates on snoozed
     * source notifications (Play Store, Chrome/Samsung Internet downloads, Link to Windows, etc.).
     * Android updates snoozed NotificationRecords in place without firing onNotificationPosted(),
     * so reading getSnoozedNotifications() delivers real-time 0%->100% progress with zero
     * duplicate notifications visible in the shade.
     */
    private fun syncSnoozedLiveUpdates(activeSnapshots: List<StatusBarNotification>? = null) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !prefs.getConverterEnabled()) return
        val snoozed = runCatching { snoozedNotifications?.toList() }.getOrNull().orEmpty()
        val snoozedByKey = snoozed.associateBy { it.key }
        val activeKeys = (activeSnapshots ?: runCatching { activeNotifications?.toList() }.getOrNull().orEmpty())
            .mapTo(mutableSetOf()) { it.key }

        val legacyRecoveryActive = prefs.isLegacyInteractiveSnoozeRecoveryActive(System.currentTimeMillis())

        for (sbn in snoozed) {
            if (sbn.packageName == packageName) continue
            val isLegacyRecovered = legacySnoozedDigests.containsKey(sbn.key)
            val isTracked = snoozedMirroredDigests.containsKey(sbn.key)
            val isNewLegacyPendingSnooze = !isTracked &&
                !isLegacyRecovered &&
                legacyRecoveryActive &&
                isClearableInteractiveSnoozeCandidate(sbn)
            if (!isTracked && !isLegacyRecovered && !isNewLegacyPendingSnooze && !isLiveProgressOrStore(sbn)) continue
            val digest = contentDigest(sbn)
            if (isLegacyRecovered || isNewLegacyPendingSnooze) {
                if (isLegacyRecovered && legacySnoozedDigests[sbn.key] == digest) continue
                legacySnoozedDigests[sbn.key] = digest
                runCatching { snoozeNotification(sbn.key, 1L) }
                if (isStaleNonOngoingNotification(sbn) && !LiveUpdateNotifier.hasActiveMirrorForSourceKey(sbn.key)) {
                    continue
                }
                LiveUpdateNotifier.reviveSourceKeyOnFreshPost(applicationContext, sbn.key)
                runCatching {
                    LiveUpdateNotifier.maybeMirror(applicationContext, prefs, sbn)
                }.onFailure {
                    Log.w(TAG, "Failed to refresh legacy snoozed mirror ${sbn.key}", it)
                }
                continue
            }
            if (isTracked && snoozedMirroredDigests[sbn.key] == digest) continue
            snoozedMirroredDigests[sbn.key] = digest
            runCatching {
                val result = LiveUpdateNotifier.maybeMirror(applicationContext, prefs, sbn, suppressAlert = true)
                if (!result.mirrored && !isLiveProgressOrStore(sbn)) {
                    fastPollSnoozedKeys.remove(sbn.key)
                } else if (isLiveProgressOrStore(sbn)) {
                    fastPollSnoozedKeys.add(sbn.key)
                }
            }.onFailure {
                Log.w(TAG, "Failed to refresh snoozed mirror ${sbn.key}", it)
            }
        }

        val staleKeys = snoozedMirroredDigests.keys.filter { key ->
            key !in snoozedByKey && key !in activeKeys
        }
        for (key in staleKeys) {
            snoozedMirroredDigests.remove(key)
            fastPollSnoozedKeys.remove(key)
            LiveUpdateNotifier.cancelMirroredSourceKey(applicationContext, key)
        }
        val removedLegacyKeys = legacySnoozedDigests.keys.filter { key ->
            key !in snoozedByKey && key !in activeKeys
        }
        for (key in removedLegacyKeys) {
            legacySnoozedDigests.remove(key)
            LiveUpdateNotifier.cancelMirroredSourceKey(applicationContext, key)
        }
        legacySnoozedDigests.keys.retainAll(snoozedByKey.keys)
        fastPollSnoozedKeys.retainAll(snoozedMirroredDigests.keys)

        if (fastPollSnoozedKeys.isNotEmpty()) {
            mainHandler.post { scheduleSnoozedPoll() }
        }
    }

    private fun stopFastPollForSnoozedSourceInternal(sourceKey: String) {
        if (destroyed || sourceKey.isBlank()) return
        fastPollSnoozedKeys.remove(sourceKey)
    }

    private fun scheduleSnoozedPoll(forceReschedule: Boolean = false) {
        if (!listenerConnected || fastPollSnoozedKeys.isEmpty()) {
            return
        }
        if (snoozedPollScheduled) {
            if (!forceReschedule) return
            mainHandler.removeCallbacks(snoozedPollRunnable)
            snoozedPollScheduled = false
        }
        snoozedPollScheduled = true
        val intervalMs = prefs.getSnoozedPollIntervalMs()
        mainHandler.postDelayed(snoozedPollRunnable, intervalMs)
    }

    private fun rememberSelfDismissedSourceKey(sbnKey: String) {
        synchronized(selfDismissLock) {
            selfDismissedSourceKeys.add(sbnKey)
        }
    }

    private fun forgetSelfDismissedSourceKey(sbnKey: String) {
        synchronized(selfDismissLock) {
            selfDismissedSourceKeys.remove(sbnKey)
        }
    }

    private fun consumeSelfDismissedSourceKey(sbnKey: String): Boolean {
        return synchronized(selfDismissLock) {
            selfDismissedSourceKeys.remove(sbnKey)
        }
    }

    private fun scheduleRebind(reason: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return
        }
        if (listenerConnected || rebindScheduled || !isListenerEnabled(applicationContext)) {
            return
        }
        if (rebindAttempts >= MAX_REBIND_ATTEMPTS) {
            Log.w(TAG, "Listener rebind attempts exhausted ($reason)")
            return
        }

        val delayMs = min(MAX_REBIND_DELAY_MS, INITIAL_REBIND_DELAY_MS shl rebindAttempts)
        rebindScheduled = true
        mainHandler.postDelayed(rebindRunnable, delayMs)
    }

    private fun scheduleSnapshotSync() {
        if (!listenerConnected || snapshotSyncScheduled) {
            return
        }
        snapshotSyncScheduled = true
        mainHandler.postDelayed(snapshotSyncRunnable, SNAPSHOT_SYNC_INTERVAL_MS)
    }

    companion object {
        @Volatile
        private var activeInstance: LiveUpdateNotificationListenerService? = null

        fun isConnected(): Boolean = activeInstance?.listenerConnected == true

        internal fun invalidateSnapshotCache() {
            val listener = activeInstance ?: return
            listener.processingHandler.post { listener.refreshPolicy.invalidate() }
        }

        internal fun rescheduleSnoozedPoll() {
            val listener = activeInstance ?: return
            listener.mainHandler.post { listener.scheduleSnoozedPoll(forceReschedule = true) }
        }

        internal fun stopFastPollForSnoozedSource(sourceKey: String) {
            val listener = activeInstance ?: return
            listener.processingHandler.post { listener.stopFastPollForSnoozedSourceInternal(sourceKey) }
        }

        fun isSourceNotificationActive(key: String): Boolean? {
            val listener = activeInstance ?: return null
            return if (listener.listenerConnected) listener.isSourceNotificationActive(key) else null
        }
        private const val TAG = "LiveUpdateListener"
        private const val INITIAL_REBIND_DELAY_MS = 1_000L
        private const val MAX_REBIND_DELAY_MS = 30_000L
        private const val MAX_REBIND_ATTEMPTS = 6
        private const val SNAPSHOT_SYNC_INTERVAL_MS = 4_000L
        private const val ONGOING_SNOOZE_DURATION_MS = 86_400_000L

        fun requestRebindIfEnabled(context: Context, reason: String): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
                return false
            }
            if (!isListenerEnabled(context)) {
                Log.w(TAG, "Skip rebind ($reason): listener disabled")
                return false
            }

            return try {
                requestRebind(ComponentName(context, LiveUpdateNotificationListenerService::class.java))
                Log.i(TAG, "Requested listener rebind ($reason)")
                true
            } catch (error: Throwable) {
                Log.e(TAG, "Failed listener rebind ($reason)", error)
                false
            }
        }

        fun isListenerEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val service = ComponentName(context, LiveUpdateNotificationListenerService::class.java)
            return enabled.split(":")
                .mapNotNull(ComponentName::unflattenFromString)
                .any { it == service }
        }
    }
}
