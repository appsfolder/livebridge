package com.appsfolder.livebridge

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.appsfolder.livebridge.data.AppThemeMode
import com.appsfolder.livebridge.data.LiveBridgeViewModel
import com.appsfolder.livebridge.liveupdate.ConverterPrefs
import com.appsfolder.livebridge.liveupdate.LauncherIconSwitcher
import com.appsfolder.livebridge.ui.oneui.LocalUseOneUiIcons
import com.appsfolder.livebridge.ui.oneui.OneUiTheme
import com.appsfolder.livebridge.ui.screens.LiveBridgeApp

class MainActivity : ComponentActivity() {
    private val viewModel: LiveBridgeViewModel by viewModels()
    private val openUpdatesSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        applyPreferredHighRefreshRate()
        val prefs = ConverterPrefs(applicationContext)
        syncRecentsVisibility(prefs.getHideFromRecentsEnabled())
        LauncherIconSwitcher.apply(applicationContext, prefs.getOneUiIconsEnabled())
        handleNavigationIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (state.appThemeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            LaunchedEffect(darkTheme) {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            LaunchedEffect(Unit) {
                viewModel.recentsChanged.collect { hidden ->
                    syncRecentsVisibility(hidden)
                }
            }

            OneUiTheme(darkTheme = darkTheme, hapticsEnabled = state.hapticsEnabled) {
                CompositionLocalProvider(LocalUseOneUiIcons provides state.oneUiIconsEnabled) {
                    LiveBridgeApp(
                        state = state,
                        viewModel = viewModel,
                        openUpdatesSignal = openUpdatesSignal.intValue
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavigationIntent(intent)
    }

    private fun handleNavigationIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_UPDATES, false) == true) {
            intent.removeExtra(EXTRA_OPEN_UPDATES)
            openUpdatesSignal.intValue += 1
        }
    }

    override fun onResume() {
        super.onResume()
        applyPreferredHighRefreshRate()
        window.decorView.post { applyPreferredHighRefreshRate() }
        val prefs = ConverterPrefs(applicationContext)
        syncRecentsVisibility(prefs.getHideFromRecentsEnabled())
        LauncherIconSwitcher.apply(applicationContext, prefs.getOneUiIconsEnabled())
        viewModel.onResume()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        applyPreferredHighRefreshRate()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyPreferredHighRefreshRate()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyPreferredHighRefreshRate()
    }

    private fun applyPreferredHighRefreshRate() {
        val currentDisplay = display ?: return
        val currentMode = currentDisplay.mode ?: return
        val bestMode = currentDisplay.supportedModes
            .filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }
            .maxByOrNull { it.refreshRate }
            ?: return

        val attrs: WindowManager.LayoutParams = window.attributes
        if (attrs.preferredDisplayModeId != bestMode.modeId ||
            attrs.preferredRefreshRate != bestMode.refreshRate
        ) {
            attrs.preferredDisplayModeId = bestMode.modeId
            attrs.preferredRefreshRate = bestMode.refreshRate
            window.attributes = attrs
        }
        window.frameRateBoostOnTouchEnabled = true
        window.decorView.requestedFrameRate = bestMode.refreshRate
        findViewById<View>(android.R.id.content)?.requestedFrameRate = bestMode.refreshRate
    }

    private fun syncRecentsVisibility(hidden: Boolean) {
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        manager.appTasks.firstOrNull { it.taskInfo.taskId == taskId }?.setExcludeFromRecents(hidden)
    }

    companion object {
        const val EXTRA_OPEN_UPDATES = "extra_open_updates"
    }
}
