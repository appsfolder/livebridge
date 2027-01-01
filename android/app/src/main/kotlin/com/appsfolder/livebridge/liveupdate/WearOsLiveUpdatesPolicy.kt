package com.appsfolder.livebridge.liveupdate

internal object WearOsLiveUpdatesPolicy {
    // Android 16 (API 36) / One UI 8+ and Wear OS 6+ support bridging Live Updates to paired watches.
    const val MIN_SDK_INT = 36

    fun isAvailable(sdkInt: Int): Boolean = sdkInt >= MIN_SDK_INT

    fun isLocalOnly(sdkInt: Int, enabled: Boolean): Boolean =
        !isAvailable(sdkInt) || !enabled
}
