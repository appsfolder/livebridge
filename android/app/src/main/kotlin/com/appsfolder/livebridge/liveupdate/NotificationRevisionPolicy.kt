package com.appsfolder.livebridge.liveupdate

import java.security.MessageDigest

/** A dismissed snapshot stays dismissed; new content is a new notification, even with the same key. */
internal class NotificationRevisionPolicy {
    private val revisions = mutableMapOf<String, ByteArray>()
    private val aliases = mutableMapOf<String, Set<String>>()

    fun observe(key: String, content: String): Set<String> {
        val fingerprint = MessageDigest.getInstance("SHA-256").digest(content.toByteArray(Charsets.UTF_8))
        val previous = revisions.put(key, fingerprint)
        return if (previous != null && !previous.contentEquals(fingerprint)) aliases.remove(key).orEmpty() + key else emptySet()
    }

    fun dismissed(key: String, mirrorKeys: Set<String>) { aliases[key] = aliases[key].orEmpty() + mirrorKeys }
    fun remove(key: String): Set<String> { revisions.remove(key); return aliases.remove(key).orEmpty() }
    fun clear() { revisions.clear(); aliases.clear() }

    fun fingerprintHex(key: String): String {
        val bytes = revisions[key] ?: return ""
        return bytesToHex(bytes)
    }

    fun restoreDismissed(key: String, contentHashHex: String, mirrorKeys: Set<String>) {
        val bytes = hexToBytes(contentHashHex)
        if (bytes != null) {
            revisions[key] = bytes
        }
        aliases[key] = aliases[key].orEmpty() + mirrorKeys
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val chars = CharArray(bytes.size * 2)
        val hex = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }

    private fun hexToBytes(raw: String): ByteArray? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || cleaned.length % 2 != 0) return null
        val out = ByteArray(cleaned.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(cleaned[i * 2], 16)
            val lo = Character.digit(cleaned[i * 2 + 1], 16)
            if (hi < 0 || lo < 0) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
