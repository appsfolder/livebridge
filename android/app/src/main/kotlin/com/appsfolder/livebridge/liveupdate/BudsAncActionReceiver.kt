package com.appsfolder.livebridge.liveupdate

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Handles `Off` and `ANC` taps from the expanded Galaxy Buds Now Bar card (and AOSP action buttons),
 * updating the card immediately and dispatching the RFCOMM SPP noise-control command.
 */
class BudsAncActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SET_BUDS_NOISE_CONTROL) return
        val address = intent.getStringExtra(EXTRA_DEVICE_ADDRESS)?.trim().orEmpty()
        if (address.isEmpty()) return
        val targetMode = GalaxyBudsNoiseMode.fromId(intent.getStringExtra(EXTRA_NOISE_MODE))
        val appContext = context.applicationContext
        GalaxyBudsAncController.setModeAsync(appContext, address, targetMode) {
            AccessoryBatteryLiveMonitor.syncNow(appContext)
        }
    }

    companion object {
        const val ACTION_SET_BUDS_NOISE_CONTROL = "com.appsfolder.livebridge.action.SET_BUDS_NOISE_CONTROL"
        const val EXTRA_DEVICE_ADDRESS = "device_address"
        const val EXTRA_NOISE_MODE = "noise_mode"
    }
}
