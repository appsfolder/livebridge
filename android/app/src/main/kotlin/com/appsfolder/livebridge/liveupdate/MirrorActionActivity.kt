package com.appsfolder.livebridge.liveupdate

import android.app.Activity
import android.os.Build
import android.os.Bundle

/**
 * Transparent zero-animation trampoline Activity used only when a mirrored notification action
 * itself targets an Activity PendingIntent (e.g. a Reminder custom snooze picker). Launching from
 * a foreground Activity complies with Android 12+/16+ Notification Trampoline & BAL rules while
 * allowing LiveBridge to dismiss the mirrored card cleanly.
 */
class MirrorActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
        intent?.let { MirrorActionHelper.executeMirroredAction(this, it) }
        finish()
    }
}
