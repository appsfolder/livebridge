package com.appsfolder.livebridge.wear

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Handles tapping the "Dismiss" action or swiping away a LiveBridge notification on the watch,
 * clearing it locally and forwarding the dismissal back to the phone.
 */
class WearDismissReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DISMISS) return
        val sourceId = intent.getIntExtra(EXTRA_SOURCE_ID, Int.MIN_VALUE)
        if (sourceId == Int.MIN_VALUE) return
        WearLiveUpdateNotifier.dismissFromWatch(context, sourceId)
    }

    companion object {
        const val ACTION_DISMISS = "com.appsfolder.livebridge.wear.ACTION_DISMISS_LIVE_UPDATE"
        const val EXTRA_SOURCE_ID = "source_id"
    }
}
