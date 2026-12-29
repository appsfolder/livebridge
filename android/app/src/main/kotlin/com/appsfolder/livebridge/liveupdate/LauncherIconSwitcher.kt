package com.appsfolder.livebridge.liveupdate

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log

/**
 * Switches between the Samsung One UI launcher icon alias and the classic/normal LiveBridge
 * launcher icon alias without killing the running app process.
 */
object LauncherIconSwitcher {
    private const val TAG = "LauncherIconSwitcher"

    const val ALIAS_ONE_UI = "com.appsfolder.livebridge.MainActivityOneUi"
    const val ALIAS_NORMAL = "com.appsfolder.livebridge.MainActivityNormal"

    fun apply(context: Context, useOneUiIcons: Boolean) {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val oneUiComponent = ComponentName(appContext.packageName, ALIAS_ONE_UI)
        val normalComponent = ComponentName(appContext.packageName, ALIAS_NORMAL)

        val enableTarget = if (useOneUiIcons) oneUiComponent else normalComponent
        val disableTarget = if (useOneUiIcons) normalComponent else oneUiComponent

        runCatching {
            val enableState = pm.getComponentEnabledSetting(enableTarget)
            val disableState = pm.getComponentEnabledSetting(disableTarget)

            // Manifest defaults: MainActivityOneUi is enabled="true", MainActivityNormal is enabled="false".
            val targetAlreadyEnabled =
                enableState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                    (useOneUiIcons && enableState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            val otherAlreadyDisabled =
                disableState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                    (useOneUiIcons && disableState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)

            if (targetAlreadyEnabled && otherAlreadyDisabled) {
                return
            }

            // Enable the target alias first so there is always an active launcher entry.
            if (!targetAlreadyEnabled) {
                pm.setComponentEnabledSetting(
                    enableTarget,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            if (!otherAlreadyDisabled) {
                pm.setComponentEnabledSetting(
                    disableTarget,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to switch launcher icon alias (useOneUiIcons=$useOneUiIcons)", error)
        }
    }
}
