package com.appsfolder.livebridge.liveupdate

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class MirrorActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        MirrorActionHelper.executeMirroredAction(context.applicationContext, intent)
    }
}
