package com.appsfolder.livebridge.wear

import android.util.Base64
import org.json.JSONObject

/**
 * Shared phone <-> watch protocol for LiveBridge Wear OS bridging and companion self-updates.
 * Included in both `:app` and `:wear` source sets.
 */
object WearProtocol {
    const val CAPABILITY_WATCH = "livebridge_wear_receiver"
    const val PATH_WATCH_INFO_REQUEST = "/livebridge/watch_info_request"
    const val PATH_WATCH_INFO = "/livebridge/watch_info"
    const val PATH_APK = "/livebridge/apk"
    const val PATH_LIVE_UPDATE = "/livebridge/live_update"
    const val PATH_LIVE_CANCEL = "/livebridge/live_cancel"
    const val PATH_LIVE_CLEAR = "/livebridge/live_clear"
    const val PATH_LIVE_DISMISS_FROM_WATCH = "/livebridge/live_dismiss_from_watch"

    const val KEY_VERSION_CODE = "version_code"
    const val KEY_VERSION_NAME = "version_name"
    const val KEY_APK_SHA256 = "apk_sha256"
    const val KEY_TIMESTAMP = "timestamp"

    data class LiveUpdatePayload(
        val id: Int,
        val title: String,
        val text: String,
        val subText: String,
        val chipText: String,
        val accentColor: Int,
        val progress: Int,
        val progressMax: Int,
        val indeterminate: Boolean,
        val iconPng: ByteArray?
    ) {
        fun toBytes(): ByteArray {
            val json = JSONObject().apply {
                put("id", id)
                put("title", title)
                put("text", text)
                put("subText", subText)
                put("chipText", chipText)
                put("accentColor", accentColor)
                put("progress", progress)
                put("progressMax", progressMax)
                put("indeterminate", indeterminate)
                if (iconPng != null && iconPng.isNotEmpty()) {
                    put("icon", Base64.encodeToString(iconPng, Base64.NO_WRAP))
                }
            }
            return json.toString().toByteArray(Charsets.UTF_8)
        }

        companion object {
            fun fromBytes(bytes: ByteArray): LiveUpdatePayload? = runCatching {
                val json = JSONObject(String(bytes, Charsets.UTF_8))
                val iconB64 = json.optString("icon", "")
                val iconBytes = if (iconB64.isNotEmpty()) {
                    runCatching { Base64.decode(iconB64, Base64.NO_WRAP) }.getOrNull()
                } else {
                    null
                }
                LiveUpdatePayload(
                    id = json.getInt("id"),
                    title = json.optString("title", ""),
                    text = json.optString("text", ""),
                    subText = json.optString("subText", ""),
                    chipText = json.optString("chipText", ""),
                    accentColor = json.optInt("accentColor", 0xFF387AFF.toInt()),
                    progress = json.optInt("progress", -1),
                    progressMax = json.optInt("progressMax", 0),
                    indeterminate = json.optBoolean("indeterminate", false),
                    iconPng = iconBytes
                )
            }.getOrNull()
        }
    }

    fun encodeCancel(id: Int): ByteArray =
        JSONObject().put("id", id).toString().toByteArray(Charsets.UTF_8)

    fun decodeCancel(bytes: ByteArray): Int? = runCatching {
        JSONObject(String(bytes, Charsets.UTF_8)).getInt("id")
    }.getOrNull()
}
