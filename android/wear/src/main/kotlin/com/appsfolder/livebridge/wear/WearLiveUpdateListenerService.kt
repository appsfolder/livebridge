package com.appsfolder.livebridge.wear

import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

/**
 * Wakes on demand when the phone sends Live Updates, version probes, or companion APK updates.
 */
class WearLiveUpdateListenerService : WearableListenerService() {

    override fun onMessageReceived(messageEvent: MessageEvent) {
        when (messageEvent.path) {
            WearProtocol.PATH_WATCH_INFO_REQUEST -> SelfUpdate.publishInfo(this)
            WearProtocol.PATH_LIVE_UPDATE -> {
                WearProtocol.LiveUpdatePayload.fromBytes(messageEvent.data)?.let { payload ->
                    WearLiveUpdateNotifier.post(this, payload)
                }
            }
            WearProtocol.PATH_LIVE_CANCEL -> {
                WearProtocol.decodeCancel(messageEvent.data)?.let { id ->
                    WearLiveUpdateNotifier.cancel(this, id)
                }
            }
            WearProtocol.PATH_LIVE_CLEAR -> {
                WearLiveUpdateNotifier.clearAll(this)
            }
        }
    }

    override fun onChannelOpened(channel: ChannelClient.Channel) {
        if (channel.path == WearProtocol.PATH_APK) {
            SelfUpdate.receive(this, channel)
        }
    }

    override fun onInputClosed(channel: ChannelClient.Channel, closeReason: Int, appSpecificErrorCode: Int) {
        if (channel.path == WearProtocol.PATH_APK) {
            SelfUpdate.onReceived(this, channel, closeReason)
        }
    }
}
