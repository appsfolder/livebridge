package com.appsfolder.livebridge.liveupdate

import android.content.Context
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Prevents hours-old clearable notifications from popping up late after:
 * - 24h snooze expiration on old/leftover snoozed notifications,
 * - NotificationListenerService reconnect / process restart / app update,
 * - Do Not Disturb ending hours after notifications originally arrived.
 */
internal object StaleNotificationPolicy {
    const val STALE_NON_ONGOING_AGE_MS: Long = 10 * 60_000L // 10 minutes

    fun isStaleNonOngoing(
        nowMs: Long,
        postTimeMs: Long,
        isOngoing: Boolean,
        isClearable: Boolean,
        hasProgress: Boolean,
        maxAgeMs: Long = STALE_NON_ONGOING_AGE_MS
    ): Boolean {
        if (isOngoing || !isClearable || hasProgress) return false
        if (postTimeMs <= 0L || nowMs <= postTimeMs) return false
        return (nowMs - postTimeMs) >= maxAgeMs
    }
}

internal data class PersistedDismissedMirror(
    val sourceKey: String,
    val contentHashHex: String,
    val mirrorKeys: Set<String>,
    val dismissedAtMs: Long
)

/**
 * Pure Kotlin line codec + bounded retention policy for persisted dismissed mirror entries.
 * Format per line: `<encSourceKey>\t<hashHex>\t<dismissedAtMs>\t<encMirror1>,<encMirror2>`
 */
internal object PersistedDismissedMirrorsCodec {
    const val MAX_ENTRIES: Int = 256
    const val ENTRY_TTL_MS: Long = 7L * 86_400_000L // 7 days

    fun decode(raw: String?, nowMs: Long, ttlMs: Long = ENTRY_TTL_MS): Map<String, PersistedDismissedMirror> {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return emptyMap()
        val cutoff = nowMs - ttlMs
        val parsed = linkedMapOf<String, PersistedDismissedMirror>()
        for (line in trimmed.lineSequence()) {
            if (line.isBlank()) continue
            val parts = line.split('\t')
            if (parts.size < 3) continue
            val sourceKey = unescape(parts[0]).trim()
            if (sourceKey.isEmpty()) continue
            val hashHex = parts[1].trim()
            val dismissedAt = parts[2].trim().toLongOrNull() ?: continue
            if (dismissedAt <= 0L || dismissedAt < cutoff) continue
            val mirrors = linkedSetOf<String>()
            if (parts.size >= 4 && parts[3].isNotBlank()) {
                parts[3].split(',').forEach { token ->
                    val decoded = unescape(token).trim()
                    if (decoded.isNotEmpty()) mirrors.add(decoded)
                }
            }
            if (mirrors.isEmpty()) mirrors.add(sourceKey)
            parsed[sourceKey] = PersistedDismissedMirror(
                sourceKey = sourceKey,
                contentHashHex = hashHex,
                mirrorKeys = mirrors,
                dismissedAtMs = dismissedAt
            )
        }
        return trimToLimit(parsed, MAX_ENTRIES)
    }

    fun encode(
        entries: Map<String, PersistedDismissedMirror>,
        nowMs: Long,
        ttlMs: Long = ENTRY_TTL_MS,
        maxEntries: Int = MAX_ENTRIES
    ): String {
        val cutoff = nowMs - ttlMs
        val kept = entries.filterValues { it.dismissedAtMs > 0L && it.dismissedAtMs >= cutoff }
        val bounded = trimToLimit(kept, maxEntries)
        if (bounded.isEmpty()) return ""
        return bounded.values.joinToString("\n") { entry ->
            val mirrors = entry.mirrorKeys.ifEmpty { setOf(entry.sourceKey) }
                .joinToString(",") { escape(it) }
            "${escape(entry.sourceKey)}\t${entry.contentHashHex}\t${entry.dismissedAtMs}\t$mirrors"
        }
    }

    private fun escape(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun unescape(value: String): String = runCatching {
        URLDecoder.decode(value, "UTF-8")
    }.getOrDefault(value)

    private fun trimToLimit(
        entries: Map<String, PersistedDismissedMirror>,
        maxEntries: Int
    ): Map<String, PersistedDismissedMirror> {
        if (entries.size <= maxEntries) return entries
        return entries.entries
            .sortedByDescending { it.value.dismissedAtMs }
            .take(maxEntries)
            .associate { it.key to it.value }
    }
}

/**
 * Stores dismissed mirror keys + content hashes in a dedicated SharedPreferences file
 * (`livebridge_runtime_state`) so updating it never invalidates `ConverterPrefs.runtimeSettingsSnapshot()`
 * and never pollutes user settings backups.
 */
internal object DismissedMirrorStore {
    private const val PREFS_NAME = "livebridge_runtime_state"
    private const val KEY_DISMISSED = "persisted_dismissed_mirrors"

    fun load(context: Context, nowMs: Long = System.currentTimeMillis()): Map<String, PersistedDismissedMirror> {
        val raw = runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_DISMISSED, "")
        }.getOrNull()
        return PersistedDismissedMirrorsCodec.decode(raw, nowMs)
    }

    fun save(
        context: Context,
        entries: Map<String, PersistedDismissedMirror>,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val encoded = PersistedDismissedMirrorsCodec.encode(entries, nowMs)
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_DISMISSED, encoded)
                .apply()
        }
    }

    fun clear(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_DISMISSED)
                .apply()
        }
    }
}
