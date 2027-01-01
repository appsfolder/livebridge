package com.appsfolder.livebridge.wear

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Posts bridged phone Live Updates as native Wear OS Ongoing Activities / Promoted Ongoing
 * notifications so they appear directly in the Galaxy Watch Now Bar with the same icon as
 * the phone, and keeps an observable snapshot for WearActivity's live detail cards.
 */
object WearLiveUpdateNotifier {

    private const val TAG = "LiveBridgeWear"
    private const val CHANNEL_ID = "livebridge_wear_live_updates"
    private const val NOTIF_ID_OFFSET = 10_000

    private val activePayloads = ConcurrentHashMap<Int, WearProtocol.LiveUpdatePayload>()
    private val _activeUpdates = MutableStateFlow<List<WearProtocol.LiveUpdatePayload>>(emptyList())
    val activeUpdates: StateFlow<List<WearProtocol.LiveUpdatePayload>> = _activeUpdates.asStateFlow()
    private val sendExecutor = Executors.newSingleThreadExecutor()

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.live_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun post(context: Context, payload: WearProtocol.LiveUpdatePayload) {
        val app = context.applicationContext
        ensureChannel(app)

        val notifId = mapNotificationId(payload.id)
        val touchIntent = PendingIntent.getActivity(
            app,
            notifId,
            Intent(app, WearActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dismissIntent = PendingIntent.getBroadcast(
            app,
            notifId,
            Intent(app, WearDismissReceiver::class.java).apply {
                action = WearDismissReceiver.ACTION_DISMISS
                putExtra(WearDismissReceiver.EXTRA_SOURCE_ID, payload.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val decodedBitmap = payload.iconPng?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
        }
        val smallIconCompat = if (decodedBitmap != null) {
            IconCompat.createWithBitmap(decodedBitmap)
        } else {
            IconCompat.createWithResource(app, R.drawable.ic_stat_liveupdate)
        }
        val ongoingIcon = if (decodedBitmap != null) {
            toAdaptiveWatchIcon(decodedBitmap, payload.accentColor)
        } else {
            Icon.createWithResource(app, R.drawable.ic_stat_liveupdate)
        }

        val title = payload.title.ifBlank { app.getString(R.string.app_name) }
        val chipText = payload.chipText.ifBlank { title }.take(24)

        val builder = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(smallIconCompat)
            .setContentTitle(title)
            .setContentText(payload.text)
            .setSubText(payload.subText.takeIf { it.isNotBlank() })
            .setContentIntent(touchIntent)
            .setDeleteIntent(dismissIntent)
            .addAction(0, "Dismiss", dismissIntent)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setColor(payload.accentColor)
            .setShortCriticalText(chipText)
            .setRequestPromotedOngoing(true)

        if (payload.indeterminate) {
            builder.setProgress(0, 0, true)
            builder.setStyle(
                NotificationCompat.ProgressStyle()
                    .setProgressIndeterminate(true)
                    .setStyledByProgress(true)
            )
        } else if (payload.progress >= 0 && payload.progressMax > 0) {
            val pct = ((payload.progress.toFloat() / payload.progressMax.toFloat()) * 100f)
                .toInt()
                .coerceIn(0, 100)
            builder.setProgress(100, pct, false)
            builder.setStyle(
                NotificationCompat.ProgressStyle()
                    .setProgress(pct)
                    .setStyledByProgress(true)
                    .addProgressSegment(
                        NotificationCompat.ProgressStyle.Segment(100).setColor(payload.accentColor)
                    )
            )
        }

        // Attach Wear OS OngoingActivity metadata with the exact phone icon + title so the
        // Galaxy Watch Now Bar shows the matching icon (e.g. wireless charging, weather sun, buds).
        runCatching {
            val status = Status.Builder()
                .addTemplate("#text#")
                .addPart("text", Status.TextPart(chipText))
                .build()
            OngoingActivity.Builder(app, notifId, builder)
                .setStaticIcon(ongoingIcon)
                .setAnimatedIcon(ongoingIcon)
                .setTitle(title)
                .setTouchIntent(touchIntent)
                .setStatus(status)
                .build()
                .apply(app)
        }.onFailure {
            Log.w(TAG, "OngoingActivity.apply failed: ${it.message}")
        }

        runCatching {
            NotificationManagerCompat.from(app).notify(notifId, builder.build())
            activePayloads[notifId] = payload
            publishSnapshot()
        }.onFailure {
            Log.w(TAG, "Failed to post watch live update $notifId", it)
        }
    }

    fun cancel(context: Context, sourceId: Int) {
        val notifId = mapNotificationId(sourceId)
        runCatching { NotificationManagerCompat.from(context.applicationContext).cancel(notifId) }
        activePayloads.remove(notifId)
        publishSnapshot()
    }

    /**
     * Dismisses a Live Update from the watch UI or notification action and notifies the phone
     * so it is also dismissed there.
     */
    fun dismissFromWatch(context: Context, sourceId: Int) {
        val app = context.applicationContext
        cancel(app, sourceId)
        val data = WearProtocol.encodeCancel(sourceId)
        sendExecutor.execute {
            val nodes = runCatching {
                Tasks.await(Wearable.getNodeClient(app).connectedNodes, 5, TimeUnit.SECONDS)
            }.getOrNull().orEmpty()
            val client = Wearable.getMessageClient(app)
            for (node in nodes) {
                runCatching {
                    Tasks.await(
                        client.sendMessage(node.id, WearProtocol.PATH_LIVE_DISMISS_FROM_WATCH, data),
                        5,
                        TimeUnit.SECONDS
                    )
                }.onFailure {
                    Log.w(TAG, "Failed to send watch dismiss for $sourceId to ${node.displayName}", it)
                }
            }
        }
    }

    fun dismissAllFromWatch(context: Context) {
        val ids = activePayloads.values.map { it.id }.toList()
        ids.forEach { dismissFromWatch(context, it) }
    }

    fun clearAll(context: Context) {
        val manager = NotificationManagerCompat.from(context.applicationContext)
        val ids = activePayloads.keys.toList()
        activePayloads.clear()
        ids.forEach { id -> runCatching { manager.cancel(id) } }
        publishSnapshot()
    }

    private fun publishSnapshot() {
        _activeUpdates.value = activePayloads.entries
            .sortedBy { it.key }
            .map { it.value }
    }

    /**
     * Wraps a bridged phone icon into a 108x108 full-bleed AdaptiveIcon bitmap so Wear OS /
     * Samsung Watch Now Bar masks it cleanly edge-to-edge with no gray border ring.
     */
    private fun toAdaptiveWatchIcon(source: Bitmap, accentColor: Int): Icon {
        return runCatching {
            val size = 108
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(accentColor)
            // Center 72x72 is the adaptive safe zone; draw slightly larger (80x80) so any
            // rounded squircle corners from the phone badge extend past the circular mask.
            val inset = 14
            val dst = Rect(inset, inset, size - inset, size - inset)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(source, null, dst, paint)
            Icon.createWithAdaptiveBitmap(out)
        }.getOrElse {
            Icon.createWithBitmap(source)
        }
    }

    private fun mapNotificationId(sourceId: Int): Int {
        return NOTIF_ID_OFFSET + (sourceId and 0x00FFFFFF)
    }
}
