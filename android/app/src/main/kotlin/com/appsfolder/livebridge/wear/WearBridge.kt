package com.appsfolder.livebridge.wear

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import com.appsfolder.livebridge.liveupdate.ConverterPrefs
import com.appsfolder.livebridge.liveupdate.WearOsLiveUpdatesPolicy
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.Wearable
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Streams active LiveBridge Live Updates to connected Wear OS watches running the LiveBridge
 * companion receiver so they appear natively in the Galaxy Watch Now Bar.
 */
object WearBridge {

    private const val TAG = "LiveBridgeWear"
    private const val ICON_MAX_PX = 64

    private val executor = Executors.newSingleThreadExecutor()
    private val lastSentDigest = ConcurrentHashMap<Int, Int>()

    fun publishLiveUpdate(
        context: Context,
        id: Int,
        title: String,
        text: String,
        subText: String = "",
        chipText: String = "",
        accentColor: Int = 0xFF387AFF.toInt(),
        progress: Int = -1,
        progressMax: Int = 0,
        indeterminate: Boolean = false,
        iconBitmap: Bitmap? = null
    ) {
        val app = context.applicationContext
        val prefs = ConverterPrefs(app)
        if (!prefs.getConverterEnabled() ||
            WearOsLiveUpdatesPolicy.isLocalOnly(Build.VERSION.SDK_INT, prefs.getWearOsLiveUpdatesEnabled())
        ) {
            return
        }

        val digest = listOf(title, text, subText, chipText, accentColor, progress, progressMax, indeterminate).hashCode()
        if (lastSentDigest[id] == digest) return
        lastSentDigest[id] = digest

        val iconPng = iconBitmap?.let(::compressIcon)
        val payload = WearProtocol.LiveUpdatePayload(
            id = id,
            title = title,
            text = text,
            subText = subText,
            chipText = chipText,
            accentColor = accentColor,
            progress = progress,
            progressMax = progressMax,
            indeterminate = indeterminate,
            iconPng = iconPng
        )
        val bytes = payload.toBytes()
        executor.execute {
            sendToConnectedNodes(app, WearProtocol.PATH_LIVE_UPDATE, bytes)
        }
    }

    fun cancelLiveUpdate(context: Context, id: Int, force: Boolean = false) {
        val app = context.applicationContext
        val wasTracked = lastSentDigest.remove(id) != null
        if (!wasTracked) {
            if (!force || WearOsLiveUpdatesPolicy.isLocalOnly(
                    Build.VERSION.SDK_INT,
                    ConverterPrefs(app).getWearOsLiveUpdatesEnabled()
                )
            ) {
                return
            }
        }
        val bytes = WearProtocol.encodeCancel(id)
        executor.execute {
            sendToConnectedNodes(app, WearProtocol.PATH_LIVE_CANCEL, bytes)
        }
    }

    fun clearAll(context: Context) {
        lastSentDigest.clear()
        val app = context.applicationContext
        executor.execute {
            sendToConnectedNodes(app, WearProtocol.PATH_LIVE_CLEAR, ByteArray(0))
        }
    }

    private fun sendToConnectedNodes(app: Context, path: String, data: ByteArray) {
        val nodes = runCatching {
            Tasks.await(Wearable.getNodeClient(app).connectedNodes, 5, TimeUnit.SECONDS)
        }.getOrNull().orEmpty()
        if (nodes.isEmpty()) return
        val client = Wearable.getMessageClient(app)
        for (node in nodes) {
            runCatching {
                Tasks.await(client.sendMessage(node.id, path, data), 5, TimeUnit.SECONDS)
            }.onFailure {
                Log.w(TAG, "sendMessage($path) to ${node.displayName} failed: ${it.message}")
            }
        }
    }

    private fun compressIcon(source: Bitmap): ByteArray? = runCatching {
        val scaled = if (source.width > ICON_MAX_PX || source.height > ICON_MAX_PX) {
            Bitmap.createScaledBitmap(source, ICON_MAX_PX, ICON_MAX_PX, true)
        } else {
            source
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
        if (scaled !== source) scaled.recycle()
        out.toByteArray()
    }.getOrNull()
}
