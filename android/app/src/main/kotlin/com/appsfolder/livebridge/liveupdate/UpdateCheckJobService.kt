package com.appsfolder.livebridge.liveupdate

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.appsfolder.livebridge.data.LiveBridgeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

object UpdateCheckScheduler {
    private const val TAG = "UpdateCheckScheduler"
    private const val JOB_ID = 32042

    /** Minimum elapsed time between automatic silent checks on app launch / resume (6 hours). */
    const val AUTO_CHECK_FOREGROUND_INTERVAL_MS = 6L * 60L * 60L * 1000L

    /** Periodic background check interval via JobScheduler (12 hours, 2 hour flex). */
    const val BACKGROUND_INTERVAL_MS = 12L * 60L * 60L * 1000L
    const val BACKGROUND_FLEX_MS = 2L * 60L * 60L * 1000L

    /** Maximum age for a downloaded update APK left in cacheDir/updates (24 hours). */
    const val CACHED_UPDATE_APK_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    fun shouldRunForegroundCheck(
        enabled: Boolean,
        lastCheckAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!enabled) return false
        if (lastCheckAtMs <= 0L) return true
        val elapsed = nowMs - lastCheckAtMs
        return elapsed < 0L || elapsed >= AUTO_CHECK_FOREGROUND_INTERVAL_MS
    }

    /**
     * Returns true when a cached update APK can safely be deleted:
     * - [archiveVersionCode] is null (corrupt/unreadable APK or mismatched package),
     * - the APK version is already installed or older than [installedVersionCode], or
     * - the cached APK is at least [CACHED_UPDATE_APK_MAX_AGE_MS] old.
     */
    fun shouldDeleteCachedUpdateApk(
        archiveVersionCode: Long?,
        installedVersionCode: Long,
        fileAgeMs: Long
    ): Boolean {
        if (archiveVersionCode == null) return true
        if (archiveVersionCode <= installedVersionCode) return true
        return fileAgeMs >= CACHED_UPDATE_APK_MAX_AGE_MS
    }

    fun sync(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        val scheduler = appContext.getSystemService(JobScheduler::class.java) ?: return
        if (!enabled) {
            scheduler.cancel(JOB_ID)
            return
        }
        if (scheduler.getPendingJob(JOB_ID) != null) {
            return
        }
        val component = ComponentName(appContext, UpdateCheckJobService::class.java)
        val info = JobInfo.Builder(JOB_ID, component)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(BACKGROUND_INTERVAL_MS, BACKGROUND_FLEX_MS)
            .setPersisted(true)
            .build()
        val result = runCatching { scheduler.schedule(info) }.getOrDefault(JobScheduler.RESULT_FAILURE)
        if (result != JobScheduler.RESULT_SUCCESS) {
            Log.w(TAG, "Failed to schedule periodic update check job (result=$result)")
        }
    }
}

class UpdateCheckJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val repo = LiveBridgeRepository(applicationContext)
        if (!repo.prefs.getUpdateChecksEnabled()) {
            UpdateCheckScheduler.sync(applicationContext, false)
            return false
        }
        activeJob?.cancel()
        activeJob = serviceScope.launch {
            try {
                repo.cleanupStaleUpdateApks()
                repo.checkAndCacheLatestRelease()
            } catch (error: Throwable) {
                Log.w(TAG, "Background update check failed", error)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        activeJob?.cancel()
        activeJob = null
        return true
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "UpdateCheckJobService"
    }
}
