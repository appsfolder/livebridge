package com.appsfolder.livebridge.liveupdate

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckSchedulerTest {

    @Test
    fun foregroundCheckSkippedWhenDisabled() {
        assertFalse(
            UpdateCheckScheduler.shouldRunForegroundCheck(
                enabled = false,
                lastCheckAtMs = 0L,
                nowMs = 10_000_000L
            )
        )
    }

    @Test
    fun foregroundCheckRunsWhenNeverChecked() {
        assertTrue(
            UpdateCheckScheduler.shouldRunForegroundCheck(
                enabled = true,
                lastCheckAtMs = 0L,
                nowMs = 10_000_000L
            )
        )
    }

    @Test
    fun foregroundCheckThrottledWithinSixHours() {
        val now = 1_000_000_000L
        val fiveHoursAgo = now - (5L * 60L * 60L * 1000L)
        assertFalse(
            UpdateCheckScheduler.shouldRunForegroundCheck(
                enabled = true,
                lastCheckAtMs = fiveHoursAgo,
                nowMs = now
            )
        )
    }

    @Test
    fun foregroundCheckRunsAtOrAfterSixHours() {
        val now = 1_000_000_000L
        val sixHoursAgo = now - UpdateCheckScheduler.AUTO_CHECK_FOREGROUND_INTERVAL_MS
        assertTrue(
            UpdateCheckScheduler.shouldRunForegroundCheck(
                enabled = true,
                lastCheckAtMs = sixHoursAgo,
                nowMs = now
            )
        )
    }

    @Test
    fun cachedApkDeletedWhenAlreadyInstalledOrOlder() {
        assertTrue(
            UpdateCheckScheduler.shouldDeleteCachedUpdateApk(
                archiveVersionCode = 2105L,
                installedVersionCode = 2105L,
                fileAgeMs = 60_000L
            )
        )
        assertTrue(
            UpdateCheckScheduler.shouldDeleteCachedUpdateApk(
                archiveVersionCode = 2104L,
                installedVersionCode = 2105L,
                fileAgeMs = 60_000L
            )
        )
    }

    @Test
    fun cachedApkDeletedWhenCorruptOrUnreadable() {
        assertTrue(
            UpdateCheckScheduler.shouldDeleteCachedUpdateApk(
                archiveVersionCode = null,
                installedVersionCode = 2105L,
                fileAgeMs = 1_000L
            )
        )
    }

    @Test
    fun cachedApkDeletedWhenStaleEvenIfNewer() {
        assertTrue(
            UpdateCheckScheduler.shouldDeleteCachedUpdateApk(
                archiveVersionCode = 2106L,
                installedVersionCode = 2105L,
                fileAgeMs = UpdateCheckScheduler.CACHED_UPDATE_APK_MAX_AGE_MS
            )
        )
    }

    @Test
    fun cachedApkKeptWhenFreshAndNewerThanInstalled() {
        assertFalse(
            UpdateCheckScheduler.shouldDeleteCachedUpdateApk(
                archiveVersionCode = 2106L,
                installedVersionCode = 2105L,
                fileAgeMs = 5L * 60L * 1000L
            )
        )
    }
}
