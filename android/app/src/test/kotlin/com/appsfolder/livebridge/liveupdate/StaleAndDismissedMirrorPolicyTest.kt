package com.appsfolder.livebridge.liveupdate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaleAndDismissedMirrorPolicyTest {

    @Test
    fun `flags hours-old clearable notifications as stale while keeping fresh and ongoing ones`() {
        val now = 1_800_000_000_000L
        val twoHoursAgo = now - 2L * 3_600_000L
        val thirtySecondsAgo = now - 30_000L

        assertTrue(
            StaleNotificationPolicy.isStaleNonOngoing(
                nowMs = now,
                postTimeMs = twoHoursAgo,
                isOngoing = false,
                isClearable = true,
                hasProgress = false
            )
        )
        assertFalse(
            StaleNotificationPolicy.isStaleNonOngoing(
                nowMs = now,
                postTimeMs = thirtySecondsAgo,
                isOngoing = false,
                isClearable = true,
                hasProgress = false
            )
        )
        assertFalse(
            StaleNotificationPolicy.isStaleNonOngoing(
                nowMs = now,
                postTimeMs = twoHoursAgo,
                isOngoing = true,
                isClearable = true,
                hasProgress = false
            )
        )
        assertFalse(
            StaleNotificationPolicy.isStaleNonOngoing(
                nowMs = now,
                postTimeMs = twoHoursAgo,
                isOngoing = false,
                isClearable = false,
                hasProgress = false
            )
        )
        assertFalse(
            StaleNotificationPolicy.isStaleNonOngoing(
                nowMs = now,
                postTimeMs = twoHoursAgo,
                isOngoing = false,
                isClearable = true,
                hasProgress = true
            )
        )
        // Clock skew / invalid postTime never triggers false stale suppression.
        assertFalse(
            StaleNotificationPolicy.isStaleNonOngoing(
                nowMs = now,
                postTimeMs = now + 60_000L,
                isOngoing = false,
                isClearable = true,
                hasProgress = false
            )
        )
    }

    @Test
    fun `persisted dismissed mirrors codec round-trips prunes expired and enforces cap`() {
        val now = 1_800_000_000_000L
        val entries = mapOf(
            "0|com.whatsapp|1|chatA|10363" to PersistedDismissedMirror(
                sourceKey = "0|com.whatsapp|1|chatA|10363",
                contentHashHex = "abcd1234",
                mirrorKeys = setOf("0|com.whatsapp|1|chatA|10363"),
                dismissedAtMs = now - 3_600_000L
            ),
            "0|com.old.app|9|null|10001" to PersistedDismissedMirror(
                sourceKey = "0|com.old.app|9|null|10001",
                contentHashHex = "deadbeef",
                mirrorKeys = setOf("0|com.old.app|9|null|10001"),
                dismissedAtMs = now - 8L * 86_400_000L // expired (> 7d)
            )
        )

        val encoded = PersistedDismissedMirrorsCodec.encode(entries, nowMs = now)
        val decoded = PersistedDismissedMirrorsCodec.decode(encoded, nowMs = now)

        assertEquals(1, decoded.size)
        val kept = decoded["0|com.whatsapp|1|chatA|10363"]!!
        assertEquals("abcd1234", kept.contentHashHex)
        assertEquals(setOf("0|com.whatsapp|1|chatA|10363"), kept.mirrorKeys)

        val capped = (1..10).associate { i ->
            "k$i" to PersistedDismissedMirror("k$i", "aa", setOf("k$i"), now - i * 1_000L)
        }
        val encodedCap = PersistedDismissedMirrorsCodec.encode(capped, nowMs = now, maxEntries = 3)
        val decodedCap = PersistedDismissedMirrorsCodec.decode(encodedCap, nowMs = now)
        assertEquals(setOf("k1", "k2", "k3"), decodedCap.keys)
    }

    @Test
    fun `restored dismissed revision stays dismissed on same content and revives on new content`() {
        val originalPolicy = NotificationRevisionPolicy()
        originalPolicy.observe("0|com.google.android.gm|5|null|10303", "Subject: Hello")
        originalPolicy.dismissed("0|com.google.android.gm|5|null|10303", setOf("0|com.google.android.gm|5|null|10303"))
        val savedHex = originalPolicy.fingerprintHex("0|com.google.android.gm|5|null|10303")
        assertTrue(savedHex.isNotEmpty())

        // Simulate process restart with a fresh NotificationRevisionPolicy hydrated from disk.
        val restartedPolicy = NotificationRevisionPolicy()
        restartedPolicy.restoreDismissed(
            key = "0|com.google.android.gm|5|null|10303",
            contentHashHex = savedHex,
            mirrorKeys = setOf("0|com.google.android.gm|5|null|10303")
        )

        // Same content after restart -> must NOT revive.
        assertTrue(restartedPolicy.observe("0|com.google.android.gm|5|null|10303", "Subject: Hello").isEmpty())
        // New content -> MUST revive.
        assertEquals(
            setOf("0|com.google.android.gm|5|null|10303"),
            restartedPolicy.observe("0|com.google.android.gm|5|null|10303", "Subject: New reply!")
        )
    }
}
