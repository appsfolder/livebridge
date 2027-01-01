package com.appsfolder.livebridge.wear

import com.appsfolder.livebridge.liveupdate.LiveUpdateNotifier
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

/**
 * Receives dismissal requests from the LiveBridge Wear OS companion app so dismissing a
 * Live Update on the watch also dismisses it on the phone.
 */
class PhoneWearDismissListenerService : WearableListenerService() {

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != WearProtocol.PATH_LIVE_DISMISS_FROM_WATCH) return
        val id = WearProtocol.decodeCancel(messageEvent.data) ?: return
        LiveUpdateNotifier.dismissFromWatch(applicationContext, id)
    }
}
