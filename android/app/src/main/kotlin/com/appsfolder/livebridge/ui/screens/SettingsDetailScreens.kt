package com.appsfolder.livebridge.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.wear.WatchAppStatus
import com.appsfolder.livebridge.wear.WatchEntry
import com.appsfolder.livebridge.wear.WatchInstaller
import com.appsfolder.livebridge.wear.WatchPairingState
import com.appsfolder.livebridge.wear.WatchUpdateState
import com.appsfolder.livebridge.data.AppThemeMode
import com.appsfolder.livebridge.data.LiveBridgeConstants
import com.appsfolder.livebridge.data.LiveBridgeUiState
import com.appsfolder.livebridge.data.LiveBridgeViewModel
import com.appsfolder.livebridge.data.TextFilterRuleState
import com.appsfolder.livebridge.data.parseWordListLines
import com.appsfolder.livebridge.ui.oneui.OneUi
import com.appsfolder.livebridge.ui.oneui.OneUiAction
import com.appsfolder.livebridge.ui.oneui.OneUiAppAvatar
import com.appsfolder.livebridge.ui.oneui.OneUiBottomSheet
import com.appsfolder.livebridge.ui.oneui.OneUiCapsuleButton
import com.appsfolder.livebridge.ui.oneui.OneUiCardGroup
import com.appsfolder.livebridge.ui.oneui.OneUiDetailScaffold
import com.appsfolder.livebridge.ui.oneui.OneUiExpandableSearchPill
import com.appsfolder.livebridge.ui.oneui.OneUiGray
import com.appsfolder.livebridge.ui.oneui.OneUiLinearProgressBar
import com.appsfolder.livebridge.ui.oneui.OneUiListRow
import com.appsfolder.livebridge.ui.oneui.OneUiLoadingIndicator
import com.appsfolder.livebridge.ui.oneui.OneUiRadioIndicator
import com.appsfolder.livebridge.ui.oneui.OneUiSectionLabel
import com.appsfolder.livebridge.ui.oneui.OneUiShapes
import com.appsfolder.livebridge.ui.oneui.OneUiSlider
import com.appsfolder.livebridge.ui.oneui.OneUiSwitch
import com.appsfolder.livebridge.ui.oneui.RecoilKind
import com.appsfolder.livebridge.ui.oneui.appIcon
import com.appsfolder.livebridge.ui.oneui.oneUiCardItems
import com.appsfolder.livebridge.ui.oneui.oneUiGlass
import com.appsfolder.livebridge.ui.oneui.recoilClickable
import com.appsfolder.livebridge.ui.oneui.rememberAfterPushTransition
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsUpdateScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenGuide: () -> Unit = {}
) {
    val s = state.strings
    val c = OneUi.colors

    LaunchedEffect(state.updateAvailable) {
        if (state.updateAvailable && (state.releaseNotes.isBlank() || state.latestReleaseApkUrl.isBlank())) {
            viewModel.checkForUpdates(showFailureToast = false)
        }
    }

    OneUiDetailScaffold(title = s.appUpdatesTitle, onBack = onBack) {
        item(key = "update-status-card") {
            OneUiCardGroup(containerColor = if (state.updateAvailable) c.warningSurface else c.surface) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .recoilClickable(RecoilKind.Card, OneUiShapes.Card, enabled = !state.isDownloadingUpdate, hapticOnTap = true) {
                            if (state.updateAvailable) {
                                viewModel.downloadAndInstallUpdate()
                            } else {
                                viewModel.checkForUpdates()
                            }
                        }
                        .padding(18.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    state.isDownloadingUpdate -> s.appUpdateDownloadingTitle
                                    state.updateAvailable -> s.appUpdateNewVersionTitle
                                    state.isCheckingUpdates -> s.appUpdateCheckingTitle
                                    else -> s.appUpdateAllSetTitle
                                },
                                style = OneUi.type.sectionHeader,
                                color = c.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = when {
                                    state.isDownloadingUpdate -> {
                                        if (state.updateDownloadDetail.isNotBlank()) {
                                            state.updateDownloadDetail
                                        } else {
                                            val pct = ((state.updateDownloadProgress ?: 0f) * 100f).roundToInt().coerceIn(0, 100)
                                            "$pct%"
                                        }
                                    }
                                    state.updateAvailable -> s.appUpdateDownloadsSubtitle
                                    state.isCheckingUpdates -> s.appUpdatePleaseWaitSubtitle
                                    else -> s.appUpdateLatestSubtitle
                                },
                                style = OneUi.type.body,
                                color = c.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        if (state.isCheckingUpdates) {
                            OneUiLoadingIndicator(size = 28.dp)
                        } else {
                            Icon(
                                painter = appIcon(
                                    if (state.updateAvailable) R.drawable.oui_custom_download
                                    else R.drawable.oui_custom_refresh
                                ),
                                contentDescription = null,
                                tint = c.onSurface,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    if (state.isDownloadingUpdate) {
                        Spacer(Modifier.height(14.dp))
                        OneUiLinearProgressBar(
                            progress = state.updateDownloadProgress,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (state.updateAvailable) {
                        Spacer(Modifier.height(14.dp))
                        OneUiCapsuleButton(
                            text = s.downloadAndInstallAction,
                            accentFilled = true,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { viewModel.downloadAndInstallUpdate() }
                        )
                    }
                }
            }
        }

        if (state.updateAvailable) {
            item(key = "update-release-notes") {
                Spacer(Modifier.height(12.dp))
                OneUiCardGroup {
                    Column(Modifier.padding(18.dp)) {
                        Text(s.appUpdateLogTitle, style = OneUi.type.sectionHeader, color = c.onSurface)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = state.releaseNotes.ifBlank {
                                if (state.isCheckingUpdates) s.appUpdateLogLoading else s.appUpdateLogUnavailable
                            },
                            style = OneUi.type.body,
                            color = c.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "update-links") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.updateChecksTitle,
                    summary = s.updateChecksDescription,
                    trailing = { OneUiSwitch(state.updateChecksEnabled, viewModel::setUpdateChecksEnabled) },
                    onClick = { viewModel.setUpdateChecksEnabled(!state.updateChecksEnabled) }
                )
                OneUiListRow(
                    title = s.visitProjectPageTitle,
                    trailing = {
                        Icon(
                            painter = appIcon(R.drawable.oui_subscreen_notification_icon_open_app),
                            contentDescription = null,
                            tint = c.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = { onOpenUrl(LiveBridgeConstants.PROJECT_RELEASES_URL) }
                )
                OneUiListRow(
                    title = s.visitGithubTitle,
                    trailing = {
                        Icon(
                            painter = appIcon(R.drawable.oui_subscreen_notification_icon_open_app),
                            contentDescription = null,
                            tint = c.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = { onOpenUrl(LiveBridgeConstants.PROJECT_GITHUB_URL) }
                )
                OneUiListRow(
                    title = s.liveNotificationsGuideRowTitle,
                    summary = s.liveNotificationsGuideRowSubtitle,
                    showDivider = false,
                    trailing = {
                        Icon(
                            painter = appIcon(R.drawable.oui_ic_info),
                            contentDescription = null,
                            tint = c.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = onOpenGuide
                )
            }
        }
    }
}

@Composable
fun LiveNotificationsSetupGuideSheet(
    strings: com.appsfolder.livebridge.data.AppStrings,
    onOpenDeveloperOptions: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = OneUi.colors
    OneUiBottomSheet(onDismiss = onDismiss) {
        Text(
            text = strings.liveNotificationsGuideTitle,
            style = OneUi.type.sectionHeader,
            color = c.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = strings.liveNotificationsGuideIntro,
            style = OneUi.type.body,
            color = c.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        OneUiCardGroup(containerColor = c.background) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = strings.liveNotificationsGuideStep1Title,
                    style = OneUi.type.listPrimary,
                    color = c.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.liveNotificationsGuideStep1Body,
                    style = OneUi.type.listSecondary,
                    color = c.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = strings.liveNotificationsGuideStep2Title,
                    style = OneUi.type.listPrimary,
                    color = c.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.liveNotificationsGuideStep2Body,
                    style = OneUi.type.listSecondary,
                    color = c.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OneUiCapsuleButton(
                text = strings.openDeveloperOptionsAction,
                accentFilled = false,
                modifier = Modifier.weight(1f),
                onClick = onOpenDeveloperOptions
            )
            OneUiCapsuleButton(
                text = strings.gotItAction,
                accentFilled = true,
                modifier = Modifier.weight(1f),
                onClick = onDismiss
            )
        }
    }
}

@Composable
fun SettingsExperimentalScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    val c = OneUi.colors
    var freqMs by remember(state.animatedIslandFrequencyMs) {
        mutableFloatStateOf(state.animatedIslandFrequencyMs.toFloat())
    }
    val snappedMs = ((freqMs / 10f).roundToInt() * 10).coerceIn(750, 3000)

    OneUiDetailScaffold(title = s.experimentalTitle, onBack = onBack) {
        item(key = "exp-toggles") {
            OneUiCardGroup {
                OneUiListRow(
                    title = s.otpDedupTitle,
                    summary = s.otpDedupDescription,
                    trailing = { OneUiSwitch(state.otpRemoveOriginalEnabled, viewModel::setOtpRemoveOriginalEnabled) },
                    onClick = { viewModel.setOtpRemoveOriginalEnabled(!state.otpRemoveOriginalEnabled) }
                )
                OneUiListRow(
                    title = s.smartConversionDedupTitle,
                    summary = s.smartConversionDedupDescription,
                    trailing = { OneUiSwitch(state.smartRemoveOriginalEnabled, viewModel::setSmartRemoveOriginalEnabled) },
                    onClick = { viewModel.setSmartRemoveOriginalEnabled(!state.smartRemoveOriginalEnabled) }
                )
                OneUiListRow(
                    title = s.ignoreDebuggingDevicesTitle,
                    summary = s.ignoreDebuggingDevicesDescription,
                    showDivider = false,
                    trailing = { OneUiSwitch(state.ignoreDebuggingDevices, viewModel::setIgnoreDebuggingDevices) },
                    onClick = { viewModel.setIgnoreDebuggingDevices(!state.ignoreDebuggingDevices) }
                )
            }
        }
        item(key = "exp-animated-island") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.animatedIslandTitle,
                    summary = s.animatedIslandDescription,
                    trailing = { OneUiSwitch(state.animatedIslandEnabled, viewModel::setAnimatedIslandEnabled) },
                    onClick = { viewModel.setAnimatedIslandEnabled(!state.animatedIslandEnabled) }
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.updateFrequencyTitle, style = OneUi.type.listPrimary, color = c.onSurface)
                            Text(s.updateFrequencyDescription, style = OneUi.type.listSecondary, color = c.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            String.format(Locale.getDefault(), "%.2fs", snappedMs / 1000.0),
                            style = OneUi.type.button,
                            color = c.accent
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OneUiSlider(
                        value = freqMs,
                        valueRange = 750f..3000f,
                        onValueChange = { freqMs = it },
                        onValueChangeFinished = { viewModel.setAnimatedIslandFrequencyMs(snappedMs) }
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsBrandSpecificScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    val c = OneUi.colors
    var cuttingLen by remember(state.aospCuttingLength) {
        mutableFloatStateOf(state.aospCuttingLength.toFloat())
    }
    val snappedLen = cuttingLen.roundToInt().coerceIn(7, 12)

    OneUiDetailScaffold(title = s.brandSpecificTitle, onBack = onBack) {
        item(key = "brand-oneui-icons") {
            OneUiCardGroup {
                OneUiListRow(
                    title = s.oneUiIconsTitle,
                    summary = s.oneUiIconsDescription,
                    showDivider = false,
                    trailing = { OneUiSwitch(state.oneUiIconsEnabled, viewModel::setOneUiIconsEnabled) },
                    onClick = { viewModel.setOneUiIconsEnabled(!state.oneUiIconsEnabled) }
                )
            }
        }
        item(key = "brand-hyperbridge") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.xiaomiHyperIslandTitle,
                    summary = s.xiaomiHyperIslandDescription,
                    showDivider = false,
                    trailing = { OneUiSwitch(state.hyperBridgeEnabled, viewModel::setHyperBridgeEnabled) },
                    onClick = { viewModel.setHyperBridgeEnabled(!state.hyperBridgeEnabled) }
                )
            }
        }
        item(key = "brand-aosp-cutting") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.aospCuttingTitle,
                    summary = s.aospCuttingDescription,
                    trailing = { OneUiSwitch(state.aospCuttingEnabled, viewModel::setAospCuttingEnabled) },
                    onClick = { viewModel.setAospCuttingEnabled(!state.aospCuttingEnabled) }
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.lengthTitle, style = OneUi.type.listPrimary, color = c.onSurface)
                            Text(s.aospCuttingLengthDescription, style = OneUi.type.listSecondary, color = c.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("$snappedLen", style = OneUi.type.button, color = c.accent)
                    }
                    Spacer(Modifier.height(6.dp))
                    OneUiSlider(
                        value = cuttingLen,
                        valueRange = 7f..12f,
                        onValueChange = { cuttingLen = it },
                        onValueChangeFinished = { viewModel.setAospCuttingLength(snappedLen) }
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsPermissionsScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    val c = OneUi.colors
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.showToast(if (granted) s.permissionGranted else s.permissionDenied)
        viewModel.refreshAllState()
    }

    OneUiDetailScaffold(title = s.accessTitle, onBack = onBack) {
        item(key = "permissions-card") {
            OneUiCardGroup {
                OneUiListRow(
                    title = s.listenerAccess,
                    value = if (state.listenerEnabled) s.permissionsAllSet else s.permissionCheckRequired,
                    trailing = if (!state.listenerEnabled) {
                        { Icon(appIcon(R.drawable.oui_custom_alert), null, tint = c.warning, modifier = Modifier.size(20.dp)) }
                    } else null,
                    showDivider = true,
                    onClick = { viewModel.openListenerSettings() }
                )
                OneUiListRow(
                    title = s.postNotifications,
                    value = if (state.notificationsGranted) s.permissionsAllSet else s.permissionCheckRequired,
                    trailing = if (!state.notificationsGranted) {
                        { Icon(appIcon(R.drawable.oui_custom_alert), null, tint = c.warning, modifier = Modifier.size(20.dp)) }
                    } else null,
                    showDivider = !state.hidePromotedAccess,
                    onClick = {
                        if (state.notificationsGranted) {
                            viewModel.openAppNotificationSettings()
                        } else {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
                if (!state.hidePromotedAccess) {
                    val p = state.promotedAccess
                    OneUiListRow(
                        title = s.liveUpdatesAccess,
                        value = when (p.status) {
                            "unavailable" -> s.promotionUnavailableStatus
                            "unknown" -> s.promotionUnknownStatus
                            "granted" -> s.permissionsAllSet
                            else -> s.permissionCheckRequired
                        },
                        summary = if (!p.granted && !p.needsPermission) s.promotionUnavailableHelp else null,
                        trailing = if (p.needsPermission) {
                            { Icon(appIcon(R.drawable.oui_custom_alert), null, tint = c.warning, modifier = Modifier.size(20.dp)) }
                        } else null,
                        showDivider = false,
                        enabled = p.settingsAvailable,
                        onClick = if (p.settingsAvailable) {
                            { viewModel.openPromotedNotificationSettings() }
                        } else null
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsAppConfigScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit,
    onOpenTextFilters: () -> Unit,
    onOpenSourceChannels: () -> Unit
) {
    val s = state.strings
    val c = OneUi.colors
    var showThemeSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }

    val initialMb = (state.conversionLogMaxBytes / (1024f * 1024f)).roundToInt().coerceIn(1, 25)
    var logMbFloat by remember(initialMb) { mutableFloatStateOf(initialMb.toFloat()) }
    val snappedMb = logMbFloat.roundToInt().coerceIn(1, 25)

    val initialPollSec = (state.snoozedPollIntervalMs / 1000f).coerceIn(0.1f, 5.0f)
    var pollSecFloat by remember(state.snoozedPollIntervalMs) { mutableFloatStateOf(initialPollSec) }
    val snappedPollMs = (pollSecFloat * 10f).roundToInt().coerceIn(1, 50) * 100L
    val pollLabel = String.format(java.util.Locale.US, "%.1fs", snappedPollMs / 1000f)

    val themeLabel = when (state.appThemeMode) {
        AppThemeMode.SYSTEM -> s.themeSystem
        AppThemeMode.LIGHT -> s.themeLight
        AppThemeMode.DARK -> s.themeDark
    }
    val languageLabel = remember(state.appLanguageTag, s) {
        val opt = LiveBridgeConstants.APP_LANGUAGE_OPTIONS.firstOrNull {
            it.id.equals(state.appLanguageTag, ignoreCase = true)
        }
        if (opt == null || opt.id == "system") s.appLanguageSystem else opt.label
    }

    OneUiDetailScaffold(title = s.appConfigTitle, onBack = onBack) {
        item(key = "app-config-appearance") {
            OneUiCardGroup {
                OneUiListRow(
                    title = s.themeTitle,
                    summary = s.themeDescription,
                    value = themeLabel,
                    onClick = { showThemeSheet = true }
                )
                OneUiListRow(
                    title = s.hapticsTitle,
                    summary = s.hapticsDescription,
                    trailing = { OneUiSwitch(state.hapticsEnabled, viewModel::setHapticsEnabled) },
                    onClick = { viewModel.setHapticsEnabled(!state.hapticsEnabled) }
                )
                OneUiListRow(
                    title = s.appLanguageTitle,
                    summary = s.appLanguageDescription,
                    value = languageLabel,
                    showDivider = false,
                    onClick = { showLanguageSheet = true }
                )
            }
        }

        item(key = "app-config-behavior") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.hideFromRecentsTitle,
                    summary = s.hideFromRecentsDescription,
                    trailing = { OneUiSwitch(state.hideFromRecents, viewModel::setHideFromRecents) },
                    onClick = { viewModel.setHideFromRecents(!state.hideFromRecents) }
                )
                OneUiListRow(
                    title = s.textFiltersTitle,
                    summary = s.textFiltersDescription,
                    onClick = onOpenTextFilters
                )
                OneUiListRow(
                    title = s.sourceChannelsTitle,
                    summary = s.sourceChannelsDescription,
                    onClick = onOpenSourceChannels
                )
                var showWatchInstallerSheet by rememberSaveable { mutableStateOf(false) }
                val localContext = LocalContext.current
                val watchInstallerAvailable = remember(localContext) { WatchInstaller.available(localContext) }
                OneUiListRow(
                    title = s.wearOsTitle,
                    summary = if (state.wearOsAvailable) s.wearOsDescription else s.wearOsUnavailable,
                    enabled = state.wearOsAvailable,
                    trailing = {
                        OneUiSwitch(
                            checked = state.wearOsEnabled,
                            enabled = state.wearOsAvailable,
                            onCheckedChange = viewModel::setWearOsEnabled
                        )
                    },
                    onClick = { viewModel.setWearOsEnabled(!state.wearOsEnabled) }
                )
                if (state.wearOsAvailable && watchInstallerAvailable) {
                    OneUiListRow(
                        title = "Wear OS companion app",
                        summary = "Install or update LiveBridge on your Galaxy Watch for Now Bar support",
                        onClick = { showWatchInstallerSheet = true }
                    )
                }
                if (showWatchInstallerSheet) {
                    WearCompanionInstallerSheet(
                        onDismiss = {
                            WatchInstaller.resetPairing()
                            showWatchInstallerSheet = false
                        }
                    )
                }
                OneUiListRow(
                    title = s.keepAliveForegroundTitle,
                    summary = s.keepAliveForegroundDescription,
                    trailing = { OneUiSwitch(state.keepAliveForeground, viewModel::setKeepAliveForeground) },
                    onClick = { viewModel.setKeepAliveForeground(!state.keepAliveForeground) }
                )
                OneUiListRow(
                    title = s.syncDndTitle,
                    summary = s.syncDndDescription,
                    trailing = { OneUiSwitch(state.syncDnd, viewModel::setSyncDnd) },
                    onClick = { viewModel.setSyncDnd(!state.syncDnd) }
                )
                OneUiListRow(
                    title = s.preventDismissingTitle,
                    summary = s.preventDismissingDescription,
                    trailing = { OneUiSwitch(state.preventMirrorDismiss, viewModel::setPreventMirrorDismiss) },
                    onClick = { viewModel.setPreventMirrorDismiss(!state.preventMirrorDismiss) }
                )
                OneUiListRow(
                    title = s.hideLockscreenContentTitle,
                    summary = s.hideLockscreenContentDescription,
                    trailing = { OneUiSwitch(state.hideLockscreenContent, viewModel::setHideLockscreenContent) },
                    onClick = { viewModel.setHideLockscreenContent(!state.hideLockscreenContent) }
                )
                OneUiListRow(
                    title = s.convertedSoundTitle,
                    summary = s.convertedSoundDescription,
                    trailing = { OneUiSwitch(state.convertedSound, viewModel::setConvertedSound) },
                    onClick = { viewModel.setConvertedSound(!state.convertedSound) }
                )
                OneUiListRow(
                    title = s.perAppSoundTitle,
                    summary = s.perAppSoundDescription,
                    trailing = { OneUiSwitch(state.perAppSound, viewModel::setPerAppSound) },
                    onClick = { viewModel.setPerAppSound(!state.perAppSound) }
                )
                OneUiListRow(
                    title = s.convertedVibrationTitle,
                    summary = s.convertedVibrationDescription,
                    trailing = { OneUiSwitch(state.convertedVibration, viewModel::setConvertedVibration) },
                    onClick = { viewModel.setConvertedVibration(!state.convertedVibration) }
                )
                OneUiListRow(
                    title = s.disableHintsTitle,
                    summary = s.disableHintsDescription,
                    trailing = { OneUiSwitch(state.hintsDisabled, viewModel::setHintsDisabled) },
                    onClick = { viewModel.setHintsDisabled(!state.hintsDisabled) }
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Live progress refresh interval",
                                style = OneUi.type.listPrimary,
                                color = c.onSurface
                            )
                            Text(
                                "How often hidden downloads and Play Store updates refresh (0.1s–5.0s)",
                                style = OneUi.type.listSecondary,
                                color = c.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(pollLabel, style = OneUi.type.button, color = c.accent)
                    }
                    Spacer(Modifier.height(6.dp))
                    OneUiSlider(
                        value = pollSecFloat,
                        valueRange = 0.1f..5.0f,
                        onValueChange = { pollSecFloat = it },
                        onValueChangeFinished = { viewModel.setSnoozedPollIntervalMs(snappedPollMs) }
                    )
                }
            }
        }

        item(key = "app-config-log") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.conversionLogTitle,
                    summary = s.conversionLogDescription,
                    trailing = { OneUiSwitch(state.conversionLogEnabled, viewModel::setConversionLogEnabled) },
                    onClick = { viewModel.setConversionLogEnabled(!state.conversionLogEnabled) }
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.logLengthTitle, style = OneUi.type.listPrimary, color = c.onSurface)
                            Text(s.logLengthDescription, style = OneUi.type.listSecondary, color = c.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("${snappedMb}MB", style = OneUi.type.button, color = c.accent)
                    }
                    Spacer(Modifier.height(6.dp))
                    OneUiSlider(
                        value = logMbFloat,
                        valueRange = 1f..25f,
                        onValueChange = { logMbFloat = it },
                        onValueChangeFinished = { viewModel.setConversionLogMaxMb(snappedMb) }
                    )
                }
                OneUiListRow(
                    title = s.clearConversionLogTitle,
                    summary = s.clearConversionLogDescription,
                    showDivider = false,
                    onClick = { viewModel.clearConversionLog() }
                )
            }
        }
    }

    if (showThemeSheet) {
        OneUiBottomSheet(onDismiss = { showThemeSheet = false }) {
            Text(s.themeTitle, style = OneUi.type.sectionHeader, color = c.onSurface)
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup(containerColor = c.background) {
                val options = listOf(
                    AppThemeMode.SYSTEM to s.themeSystem,
                    AppThemeMode.LIGHT to s.themeLight,
                    AppThemeMode.DARK to s.themeDark
                )
                options.forEachIndexed { idx, (mode, label) ->
                    OneUiListRow(
                        title = label,
                        trailing = { OneUiRadioIndicator(state.appThemeMode == mode) },
                        showDivider = idx != options.lastIndex,
                        onClick = {
                            viewModel.setAppThemeMode(mode)
                            showThemeSheet = false
                        }
                    )
                }
            }
        }
    }

    if (showLanguageSheet) {
        OneUiBottomSheet(onDismiss = { showLanguageSheet = false }) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val sheetMax = (maxHeight * 0.6f).coerceAtLeast(240.dp)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = sheetMax)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(s.appLanguageTitle, style = OneUi.type.sectionHeader, color = c.onSurface)
                    Spacer(Modifier.height(12.dp))
                    OneUiCardGroup(containerColor = c.background) {
                        LiveBridgeConstants.APP_LANGUAGE_OPTIONS.forEachIndexed { idx, opt ->
                            val selected = state.appLanguageTag.equals(opt.id, ignoreCase = true)
                            val title = if (opt.id == "system") s.appLanguageSystem else opt.label
                            OneUiListRow(
                                title = title,
                                trailing = { OneUiRadioIndicator(selected) },
                                showDivider = idx != LiveBridgeConstants.APP_LANGUAGE_OPTIONS.lastIndex,
                                onClick = {
                                    viewModel.setAppLanguageTag(opt.id)
                                    showLanguageSheet = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsTextFiltersScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    val c = OneUi.colors
    var scope by rememberSaveable { mutableStateOf("*") }
    var workingMap by remember(state.textFilters) { mutableStateOf(state.textFilters.toMutableMap()) }
    var allowText by remember(scope, state.textFilters) {
        mutableStateOf(workingMap[scope]?.allow.orEmpty().joinToString("\n"))
    }
    var denyText by remember(scope, state.textFilters) {
        mutableStateOf(workingMap[scope]?.deny.orEmpty().joinToString("\n"))
    }
    var matchAll by remember(scope, state.textFilters) {
        mutableStateOf(workingMap[scope]?.matchAll == true)
    }
    var templateText by remember(scope, state.textFilters) {
        mutableStateOf(workingMap[scope]?.template.orEmpty())
    }
    var showScopeSheet by remember { mutableStateOf(false) }
    val afterTransition = rememberAfterPushTransition()
    LaunchedEffect(afterTransition) {
        if (afterTransition) viewModel.ensureInstalledAppsLoaded()
    }

    fun stashCurrentScope(): MutableMap<String, TextFilterRuleState> {
        val next = workingMap.toMutableMap()
        val allow = parseWordListLines(allowText)
        val deny = parseWordListLines(denyText)
        val template = templateText.trim()
        if (allow.isEmpty() && deny.isEmpty() && template.isEmpty()) {
            next.remove(scope)
        } else {
            next[scope] = TextFilterRuleState(allow = allow, deny = deny, matchAll = matchAll, template = template)
        }
        workingMap = next
        return next
    }

    val scopeLabel = if (scope == "*") s.filterAllApps else {
        state.installedAppsByPackage[scope.lowercase()]?.label ?: scope
    }

    OneUiDetailScaffold(
        title = s.textFiltersTitle,
        onBack = onBack,
        avoidKeyboard = true,
        floatingBottomReservedHeight = 84.dp,
        floatingBottom = { haze ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                OneUiCapsuleButton(
                    text = s.save,
                    accentFilled = true,
                    modifier = Modifier.oneUiGlass(haze, CircleShape),
                    onClick = { viewModel.saveTextFilters(stashCurrentScope()) }
                )
            }
        }
    ) {
        item(key = "tf-scope") {
            OneUiCardGroup {
                OneUiListRow(
                    title = scopeLabel,
                    summary = s.filterHelp,
                    showDivider = false,
                    onClick = { showScopeSheet = true }
                )
            }
        }
        item(key = "tf-allow") {
            MultilineEditorCard(
                label = s.filterAllowWords,
                value = allowText,
                onValueChange = { allowText = it }
            )
            Spacer(Modifier.height(10.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.filterMatchAll,
                    showDivider = false,
                    trailing = { OneUiSwitch(matchAll, { matchAll = it }) },
                    onClick = { matchAll = !matchAll }
                )
            }
        }
        item(key = "tf-deny") {
            MultilineEditorCard(
                label = s.filterDenyWords,
                value = denyText,
                onValueChange = { denyText = it }
            )
        }
        item(key = "tf-template") {
            MultilineEditorCard(
                label = s.filterTemplateTitle,
                value = templateText,
                onValueChange = { templateText = it },
                minLines = 2,
                maxLength = 200
            )
            Text(
                text = s.filterTemplateHelp,
                style = OneUi.type.caption,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }

    if (showScopeSheet) {
        OneUiBottomSheet(onDismiss = { showScopeSheet = false }) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val sheetMax = (maxHeight * 0.6f).coerceAtLeast(240.dp)
                Column(Modifier.fillMaxWidth()) {
                    Text(s.selectedAppsTitle, style = OneUi.type.sectionHeader, color = c.onSurface)
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = sheetMax)
                    ) {
                        val scopeItems: List<com.appsfolder.livebridge.data.InstalledAppInfo?> =
                            listOf<com.appsfolder.livebridge.data.InstalledAppInfo?>(null) + state.installedApps
                        oneUiCardItems(
                            items = scopeItems,
                            key = { _, app -> app?.packageName ?: "__all_apps__" },
                            containerColor = c.background
                        ) { _, app, isLast ->
                            if (app == null) {
                                OneUiListRow(
                                    title = s.filterAllApps,
                                    trailing = { OneUiRadioIndicator(scope == "*") },
                                    showDivider = !isLast,
                                    onClick = {
                                        stashCurrentScope()
                                        scope = "*"
                                        showScopeSheet = false
                                    }
                                )
                            } else {
                                val selected = scope.equals(app.packageName, ignoreCase = true)
                                OneUiListRow(
                                    title = app.label,
                                    summary = app.packageName,
                                    leadingSlot = { OneUiAppAvatar(app, app.label, size = 32.dp) },
                                    trailing = { OneUiRadioIndicator(selected) },
                                    showDivider = !isLast,
                                    onClick = {
                                        stashCurrentScope()
                                        scope = app.packageName
                                        showScopeSheet = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsSourceChannelsScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    val c = OneUi.colors
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val afterTransition = rememberAfterPushTransition()
    var channelsRequested by remember { mutableStateOf(false) }

    LaunchedEffect(afterTransition) {
        if (afterTransition) {
            viewModel.loadSourceChannels()
            channelsRequested = true
        }
    }

    val channelsReady = afterTransition && channelsRequested && !state.isSourceChannelsLoading
    val filtered = remember(channelsReady, state.sourceChannels, query) {
        if (!channelsReady) {
            emptyList()
        } else {
            val q = query.trim().lowercase()
            if (q.isEmpty()) state.sourceChannels else {
                state.sourceChannels.filter {
                    "${it.appLabel} ${it.packageName} ${it.name} ${it.channelId}".lowercase().contains(q)
                }
            }
        }
    }

    OneUiDetailScaffold(
        title = s.sourceChannelsTitle,
        onBack = onBack,
        avoidKeyboard = true,
        actions = listOf(
            OneUiAction(
                icon = appIcon(R.drawable.oui_custom_refresh),
                label = "Refresh",
                enabled = channelsReady,
                onClick = { viewModel.loadSourceChannels() }
            )
        ),
        floatingBottomReservedHeight = if (!channelsReady) 0.dp else 74.dp,
        floatingBottom = if (!channelsReady) null else { haze ->
            OneUiExpandableSearchPill(
                query = query,
                onQueryChange = { query = it },
                expanded = searchExpanded,
                onOpen = { searchExpanded = true },
                onClose = {
                    query = ""
                    searchExpanded = false
                },
                placeholder = s.searchAppsPlaceholder,
                hazeState = haze
            )
        }
    ) {
        item(key = "sc-desc") {
            Text(
                text = s.sourceChannelsDescription,
                style = OneUi.type.body,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        when {
            !channelsReady -> {
                item(key = "sc-loading") {
                    Spacer(Modifier.height(8.dp))
                    OneUiCardGroup {
                        Row(
                            Modifier.fillMaxWidth().padding(24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OneUiLoadingIndicator(size = 24.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(s.loadingApps, style = OneUi.type.body, color = c.onSurfaceVariant)
                        }
                    }
                }
            }
            filtered.isEmpty() -> {
                item(key = "sc-empty") {
                    Spacer(Modifier.height(8.dp))
                    OneUiCardGroup {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (state.sourceChannels.isEmpty()) s.sourceChannelsEmpty else s.searchNoResults,
                                style = OneUi.type.body,
                                color = c.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            else -> {
                item(key = "sc-list-spacer") {
                    Spacer(Modifier.height(8.dp))
                }
                oneUiCardItems(
                    items = filtered,
                    key = { _, ch -> "sc-${ch.packageName}-${ch.channelId}" }
                ) { _, ch, isLast ->
                    val app = state.installedAppsByPackage[ch.packageName.lowercase()]
                    OneUiListRow(
                        title = ch.name,
                        value = ch.appLabel,
                        summary = "${ch.packageName} · ${ch.channelId}",
                        leadingSlot = {
                            OneUiAppAvatar(
                                app = app,
                                fallbackLabel = ch.appLabel,
                                size = 36.dp,
                                packageName = ch.packageName
                            )
                        },
                        trailing = {
                            OneUiSwitch(
                                checked = ch.enabled,
                                onCheckedChange = { viewModel.setSourceChannelEnabled(ch, it) }
                            )
                        },
                        showDivider = !isLast,
                        onClick = { viewModel.setSourceChannelEnabled(ch, !ch.enabled) }
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsBackupRestoreScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    val c = OneUi.colors
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importSettingsBackupFromUri(uri)
    }

    OneUiDetailScaffold(title = s.backupRestoreTitle, onBack = onBack) {
        item(key = "backup-list") {
            OneUiCardGroup {
                OneUiListRow(
                    title = s.exportLiveBridgeSettingsTitle,
                    enabled = !state.isBusyBackup,
                    trailing = {
                        Icon(appIcon(R.drawable.oui_custom_download), null, tint = c.onSurface, modifier = Modifier.size(22.dp))
                    },
                    onClick = { viewModel.exportSettingsBackup() }
                )
                OneUiListRow(
                    title = s.importLiveBridgeSettingsTitle,
                    enabled = !state.isBusyBackup,
                    trailing = {
                        Icon(appIcon(R.drawable.oui_custom_upload), null, tint = c.onSurface, modifier = Modifier.size(22.dp))
                    },
                    onClick = { importLauncher.launch(arrayOf("*/*")) }
                )
                OneUiListRow(
                    title = s.importFromDebugTitle,
                    enabled = !state.isBusyBackup,
                    showDivider = false,
                    trailing = {
                        Icon(appIcon(R.drawable.oui_custom_code), null, tint = c.onSurface, modifier = Modifier.size(22.dp))
                    },
                    onClick = { viewModel.importSettingsBackupFromClipboard() }
                )
            }
        }
    }
}

@Composable
internal fun WearCompanionInstallerSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = OneUi.colors
    val watches by WatchInstaller.watches.collectAsState()
    val updateState by WatchInstaller.update.collectAsState()
    val pairingState by WatchInstaller.pairing.collectAsState()
    var pairingNodeId by remember { mutableStateOf<String?>(null) }
    var pairingCode by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        WatchInstaller.refresh(context)
    }
    DisposableEffect(Unit) {
        onDispose { WatchInstaller.stopPairing() }
    }

    OneUiBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Wear OS Companion",
                style = OneUi.type.subpageTitle,
                color = c.onSurface
            )
            val activePairNode = pairingNodeId
            if (activePairNode != null) {
                Text(
                    text = "On your watch, open Settings → Developer options → Wireless debugging → Pair new device (same Wi-Fi).",
                    style = OneUi.type.body,
                    color = c.onSurfaceVariant
                )
                when (val ps = pairingState) {
                    WatchPairingState.Idle,
                    WatchPairingState.Searching -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OneUiLoadingIndicator(size = 22.dp)
                            Text("Searching for watch on Wi-Fi…", style = OneUi.type.body, color = c.onSurface)
                        }
                    }
                    is WatchPairingState.Found -> {
                        Text(
                            text = "Watch found (${ps.host}). Enter the 6-digit pairing code:",
                            style = OneUi.type.body,
                            color = c.onSurface
                        )
                        OutlinedTextField(
                            value = pairingCode,
                            onValueChange = { pairingCode = it.filter(Char::isDigit).take(6) },
                            label = { Text("6-digit pairing code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OneUiCapsuleButton(
                            text = "Pair & Install",
                            enabled = pairingCode.length == 6,
                            accentFilled = true,
                            onClick = { WatchInstaller.pairAndInstall(context, activePairNode, pairingCode) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    WatchPairingState.Pairing -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OneUiLoadingIndicator(size = 22.dp)
                            Text("Pairing with watch…", style = OneUi.type.body, color = c.onSurface)
                        }
                    }
                    WatchPairingState.Installing -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OneUiLoadingIndicator(size = 22.dp)
                            Text("Installing LiveBridge on watch…", style = OneUi.type.body, color = c.onSurface)
                        }
                    }
                    WatchPairingState.Installed -> {
                        Text(
                            text = "Installed on your watch! Live Updates will now appear in the Watch Now Bar.",
                            style = OneUi.type.body,
                            color = c.positive
                        )
                        OneUiCapsuleButton(
                            text = "Done",
                            accentFilled = true,
                            onClick = {
                                pairingNodeId = null
                                pairingCode = ""
                                WatchInstaller.resetPairing()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    is WatchPairingState.Failed -> {
                        Text(
                            text = "Install failed: ${ps.reason}",
                            style = OneUi.type.body,
                            color = c.negative
                        )
                        OneUiCapsuleButton(
                            text = "Try again",
                            accentFilled = true,
                            onClick = {
                                pairingCode = ""
                                WatchInstaller.startPairing(context)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                OneUiCapsuleButton(
                    text = "Back",
                    accentFilled = false,
                    onClick = {
                        WatchInstaller.resetPairing()
                        pairingNodeId = null
                        pairingCode = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                val list = watches
                when {
                    list == null -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OneUiLoadingIndicator(size = 22.dp)
                            Text("Looking for paired Wear OS watches…", style = OneUi.type.body, color = c.onSurfaceVariant)
                        }
                    }
                    list.isEmpty() -> {
                        Text(
                            text = "No connected Wear OS watches detected. Make sure your watch is connected via Galaxy Wearable.",
                            style = OneUi.type.body,
                            color = c.onSurfaceVariant
                        )
                    }
                    else -> {
                        list.forEach { watch ->
                            WatchInstallerRow(
                                watch = watch,
                                updateState = updateState,
                                onInstall = {
                                    pairingNodeId = watch.nodeId
                                    pairingCode = ""
                                    WatchInstaller.startPairing(context)
                                },
                                onUpdate = { WatchInstaller.sendUpdate(context, watch.nodeId) }
                            )
                        }
                    }
                }
                OneUiCapsuleButton(
                    text = "Refresh watches",
                    accentFilled = false,
                    onClick = { WatchInstaller.refresh(context) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun WatchInstallerRow(
    watch: WatchEntry,
    updateState: WatchUpdateState,
    onInstall: () -> Unit,
    onUpdate: () -> Unit
) {
    val c = OneUi.colors
    val statusText = when {
        updateState is WatchUpdateState.Sending && updateState.nodeId == watch.nodeId -> "Sending update to watch…"
        updateState is WatchUpdateState.Sent && updateState.nodeId == watch.nodeId -> "Update sent — confirm on watch if prompted"
        updateState is WatchUpdateState.Failed && updateState.nodeId == watch.nodeId -> "Update failed: ${updateState.reason}"
        watch.status == WatchAppStatus.CHECKING -> "Checking watch app…"
        watch.status == WatchAppStatus.NOT_INSTALLED -> "Companion app not installed"
        watch.status == WatchAppStatus.UP_TO_DATE -> "Up to date${watch.versionName?.let { " (v$it)" }.orEmpty()}"
        else -> "Update available${watch.versionName?.let { " (installed v$it)" }.orEmpty()}"
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = watch.name,
            style = OneUi.type.listPrimary,
            color = c.onSurface
        )
        Text(
            text = statusText,
            style = OneUi.type.body,
            color = if (watch.status == WatchAppStatus.UP_TO_DATE) c.positive else c.onSurfaceVariant
        )
        when (watch.status) {
            WatchAppStatus.NOT_INSTALLED -> {
                OneUiCapsuleButton(
                    text = "Install on Watch",
                    accentFilled = true,
                    onClick = onInstall,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            WatchAppStatus.UPDATE_AVAILABLE -> {
                OneUiCapsuleButton(
                    text = "Update Watch App",
                    enabled = updateState !is WatchUpdateState.Sending,
                    accentFilled = true,
                    onClick = onUpdate,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            else -> Unit
        }
    }
}
