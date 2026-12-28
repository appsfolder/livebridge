package com.appsfolder.livebridge.liveupdate

import android.app.ActivityOptions
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import java.util.concurrent.ConcurrentHashMap

internal object MirrorActionHelper {
    private const val TAG = "MirrorActionHelper"

    const val EXTRA_ACTION_TOKEN = "livebridge_action_token"
    const val EXTRA_SOURCE_KEY = "livebridge_source_key"
    const val EXTRA_MIRROR_KEY = "livebridge_mirror_key"
    const val EXTRA_NOTIFICATION_ID = "livebridge_notification_id"
    const val EXTRA_SOURCE_ACTION_INTENT = "livebridge_source_action_intent"
    const val EXTRA_DISMISS_MIRROR = "livebridge_dismiss_mirror"
    const val EXTRA_REMOTE_INPUT_KEYS = "livebridge_remote_input_keys"

    private data class StoredAction(
        val notificationId: Int,
        val sourceKey: String,
        val mirrorKey: String,
        val pendingIntent: PendingIntent,
        val remoteInputs: Array<RemoteInput>?,
        val shouldDismissMirror: Boolean
    )

    private val storedActions = ConcurrentHashMap<String, StoredAction>()

    fun clearActionsForNotification(notificationId: Int) {
        val prefix = "$notificationId:"
        storedActions.keys.removeIf { it.startsWith(prefix) }
    }

    fun clearAll() {
        storedActions.clear()
    }

    fun wrapActionPendingIntent(
        context: Context,
        notificationId: Int,
        actionIndex: Int,
        sourceKey: String,
        mirrorKey: String,
        sourcePendingIntent: PendingIntent,
        remoteInputs: Array<RemoteInput>?,
        shouldDismissMirror: Boolean
    ): PendingIntent {
        val hasRemoteInput = !remoteInputs.isNullOrEmpty()
        val isActivity = sourcePendingIntent.isActivity
        // Keep non-dismissing, non-reply actions direct for lowest latency (e.g. media play/pause).
        if (!hasRemoteInput && !shouldDismissMirror) {
            return sourcePendingIntent
        }

        val token = "$notificationId:$actionIndex"
        storedActions[token] = StoredAction(
            notificationId = notificationId,
            sourceKey = sourceKey,
            mirrorKey = mirrorKey,
            pendingIntent = sourcePendingIntent,
            remoteInputs = remoteInputs,
            shouldDismissMirror = shouldDismissMirror
        )

        val targetClass: Class<*> = if (isActivity) {
            MirrorActionActivity::class.java
        } else {
            MirrorActionReceiver::class.java
        }

        val remoteInputKeys = remoteInputs
            ?.mapNotNull { it.resultKey?.takeIf(String::isNotBlank) }
            ?.distinct()
            ?.toTypedArray()

        val proxyIntent = Intent(context, targetClass).apply {
            action = "com.appsfolder.livebridge.MIRROR_ACTION"
            data = Uri.parse("livebridge://mirror_action/$notificationId/$actionIndex")
            putExtra(EXTRA_ACTION_TOKEN, token)
            putExtra(EXTRA_SOURCE_KEY, sourceKey)
            putExtra(EXTRA_MIRROR_KEY, mirrorKey)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_SOURCE_ACTION_INTENT, sourcePendingIntent)
            putExtra(EXTRA_DISMISS_MIRROR, shouldDismissMirror)
            if (!remoteInputKeys.isNullOrEmpty()) {
                putExtra(EXTRA_REMOTE_INPUT_KEYS, remoteInputKeys)
            }
            if (isActivity) {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
            }
        }

        val mutabilityFlag = if (hasRemoteInput) {
            PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_IMMUTABLE
        }
        val requestCode = (notificationId * 31 + actionIndex) and 0x7FFFFFFF

        return if (isActivity) {
            PendingIntent.getActivity(
                context,
                requestCode,
                proxyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or mutabilityFlag
            )
        } else {
            PendingIntent.getBroadcast(
                context,
                requestCode,
                proxyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or mutabilityFlag
            )
        }
    }

    fun executeMirroredAction(context: Context, intent: Intent) {
        val token = intent.getStringExtra(EXTRA_ACTION_TOKEN)
        val stored = token?.let(storedActions::get)

        val sourcePendingIntent = stored?.pendingIntent ?: getParcelablePendingIntent(intent)
        val sourceKey = stored?.sourceKey ?: intent.getStringExtra(EXTRA_SOURCE_KEY).orEmpty()
        val mirrorKey = stored?.mirrorKey ?: intent.getStringExtra(EXTRA_MIRROR_KEY).orEmpty()
        val notificationId = stored?.notificationId ?: intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val shouldDismissMirror = stored?.shouldDismissMirror ?: intent.getBooleanExtra(EXTRA_DISMISS_MIRROR, false)

        if (sourcePendingIntent == null) {
            Log.w(TAG, "Missing source PendingIntent for mirrored action token=$token")
            if (shouldDismissMirror && notificationId >= 0) {
                LiveUpdateNotifier.handleMirroredActionDismiss(context, sourceKey, mirrorKey, notificationId)
            }
            return
        }

        val fillInIntent = buildRemoteInputFillInIntent(intent, stored?.remoteInputs)
        val options: Bundle? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
                .toBundle()
        } else {
            null
        }

        try {
            if (options != null) {
                sourcePendingIntent.send(context, 0, fillInIntent, null, null, null, options)
            } else if (fillInIntent != null) {
                sourcePendingIntent.send(context, 0, fillInIntent)
            } else {
                sourcePendingIntent.send()
            }
        } catch (error: PendingIntent.CanceledException) {
            Log.w(TAG, "Source action PendingIntent was cancelled for key=$sourceKey", error)
        } catch (error: Throwable) {
            Log.e(TAG, "Failed to invoke source action PendingIntent for key=$sourceKey", error)
        }

        if (shouldDismissMirror && notificationId >= 0) {
            LiveUpdateNotifier.handleMirroredActionDismiss(context, sourceKey, mirrorKey, notificationId)
        } else {
            LiveUpdateNotificationListenerService.invalidateSnapshotCache()
        }
    }

    private fun buildRemoteInputFillInIntent(
        incomingIntent: Intent,
        storedRemoteInputs: Array<RemoteInput>?
    ): Intent? {
        val textResults = RemoteInput.getResultsFromIntent(incomingIntent)
        val keys = linkedSetOf<String>()
        storedRemoteInputs?.mapNotNullTo(keys) { it.resultKey?.takeIf(String::isNotBlank) }
        incomingIntent.getStringArrayExtra(EXTRA_REMOTE_INPUT_KEYS)
            ?.filterTo(keys) { it.isNotBlank() }
        textResults?.keySet()?.filterTo(keys) { it.isNotBlank() }

        val dataResultsByKey = linkedMapOf<String, Map<String, Uri>>()
        for (key in keys) {
            val dataMap = runCatching {
                RemoteInput.getDataResultsFromIntent(incomingIntent, key)
            }.getOrNull()
            if (!dataMap.isNullOrEmpty()) {
                dataResultsByKey[key] = dataMap
            }
        }

        if (textResults == null && dataResultsByKey.isEmpty()) {
            return null
        }

        val resolvedRemoteInputs = storedRemoteInputs?.takeIf { it.isNotEmpty() }
            ?: keys.map { key -> RemoteInput.Builder(key).build() }.toTypedArray()

        val fillIn = Intent()
        if (textResults != null && resolvedRemoteInputs.isNotEmpty()) {
            RemoteInput.addResultsToIntent(resolvedRemoteInputs, fillIn, textResults)
        }
        val source = runCatching { RemoteInput.getResultsSource(incomingIntent) }.getOrDefault(RemoteInput.SOURCE_FREE_FORM_INPUT)
        runCatching { RemoteInput.setResultsSource(fillIn, source) }

        for ((key, mimeUriMap) in dataResultsByKey) {
            val ri = resolvedRemoteInputs.firstOrNull { it.resultKey == key }
                ?: RemoteInput.Builder(key).build()
            runCatching { RemoteInput.addDataResultToIntent(ri, fillIn, mimeUriMap) }
        }
        return fillIn
    }

    private fun getParcelablePendingIntent(intent: Intent): PendingIntent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_SOURCE_ACTION_INTENT, PendingIntent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_SOURCE_ACTION_INTENT)
        }
    }
}
