package com.appsfolder.livebridge.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.wear.WatchInstaller
import com.appsfolder.livebridge.data.ConversionLogItem
import com.appsfolder.livebridge.data.LiveBridgeConstants
import com.appsfolder.livebridge.data.LiveBridgeUiState
import com.appsfolder.livebridge.data.LiveBridgeViewModel
import com.appsfolder.livebridge.ui.oneui.LocalOneUiHapticsEnabled
import com.appsfolder.livebridge.ui.oneui.OneUi
import com.appsfolder.livebridge.ui.oneui.OneUiAppAvatar
import com.appsfolder.livebridge.ui.oneui.OneUiBottomSheet
import com.appsfolder.livebridge.ui.oneui.OneUiCapsuleButton
import com.appsfolder.livebridge.ui.oneui.OneUiCardGroup
import com.appsfolder.livebridge.ui.oneui.OneUiDuration
import com.appsfolder.livebridge.ui.oneui.OneUiEasing
import com.appsfolder.livebridge.ui.oneui.OneUiGray
import com.appsfolder.livebridge.ui.oneui.OneUiHaptics
import com.appsfolder.livebridge.ui.oneui.OneUiLoadingIndicator
import com.appsfolder.livebridge.ui.oneui.OneUiHeroScaffold
import com.appsfolder.livebridge.ui.oneui.OneUiListRow
import com.appsfolder.livebridge.ui.oneui.OneUiSectionLabel
import com.appsfolder.livebridge.ui.oneui.OneUiShapes
import com.appsfolder.livebridge.ui.oneui.OneUiStatTile
import com.appsfolder.livebridge.ui.oneui.OneUiSwitch
import com.appsfolder.livebridge.ui.oneui.OneUiTextButton
import com.appsfolder.livebridge.ui.oneui.RecoilKind
import com.appsfolder.livebridge.ui.oneui.appIcon
import com.appsfolder.livebridge.ui.oneui.appLauncherIconRes
import com.appsfolder.livebridge.ui.oneui.recoilClickable
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeTabScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    listState: LazyListState,
    hazeState: HazeState,
    reserveBottomBarSpace: Boolean,
    onOpenUrl: (String) -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenUpdater: () -> Unit,
) {
    val s = state.strings
    val c = OneUi.colors
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val hapticsEnabled = LocalOneUiHapticsEnabled.current
    val wobbleOffset = remember { Animatable(0f) }
    val logFadeAlpha = remember { Animatable(1f) }
    var isClearingLog by remember { mutableStateOf(false) }
    var selectedLogEntry by remember { mutableStateOf<ConversionLogItem?>(null) }

    val displayVersion = state.currentVersion.trim().let {
        if (it.isEmpty()) "v2.3.3" else if (it.startsWith("v", ignoreCase = true)) it else "v$it"
    }
    val displayLatestVersion = state.latestReleaseVersion.trim().let {
        if (it.isEmpty()) "" else if (it.startsWith("v", ignoreCase = true)) it else "v$it"
    }

    OneUiHeroScaffold(
        title = s.heroTitle,
        subtitle = if (state.displayMasterRunning) s.statusRunning else s.statusDisabled,
        hazeState = hazeState,
        listState = listState,
        reserveBottomBarSpace = reserveBottomBarSpace,
    ) {
        item(key = "home-master-card") {
            OneUiCardGroup {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (state.displayMasterRunning) c.accent.copy(alpha = 0.14f) else c.surfaceContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = appIcon(R.drawable.oui_nowbar_battery_fast_charging_icon),
                            contentDescription = null,
                            tint = if (state.displayMasterRunning) c.accent else c.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (state.displayMasterRunning) s.statusRunning else s.statusDisabled,
                            style = OneUi.type.sectionHeader,
                            color = c.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(
                            Modifier.recoilClickable(RecoilKind.Button, CircleShape, hapticOnTap = true) {
                                onOpenUrl(LiveBridgeConstants.PROJECT_GITHUB_URL)
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = s.statusByPrefix,
                                style = OneUi.type.listSecondary,
                                color = c.onSurfaceVariant
                            )
                            Text(
                                text = "Nessuno6",
                                style = OneUi.type.listSecondary.copy(fontWeight = FontWeight.SemiBold),
                                color = c.accent
                            )
                        }
                    }
                    Box(Modifier.offset { IntOffset(wobbleOffset.value.roundToInt(), 0) }) {
                        OneUiSwitch(
                            checked = state.displayMasterRunning,
                            onCheckedChange = { next ->
                                if (!viewModel.setConverterEnabled(next)) {
                                    OneUiHaptics.reject(view, hapticsEnabled)
                                    scope.launch {
                                        for (target in listOf(10f, -10f, 6f, -6f, 0f)) {
                                            wobbleOffset.animateTo(target, tween(OneUiDuration.Short / 2, easing = OneUiEasing.Default))
                                        }
                                    }
                                    viewModel.showToast(s.permissionCheckRequired)
                                }
                            }
                        )
                    }
                }
            }
        }

        item(key = "home-stat-tiles") {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OneUiStatTile(
                    caption = s.accessTitle,
                    valueText = s.accessTitle,
                    status = if (state.hasPermissionIssues) s.permissionCheckRequired else s.permissionsAllSet,
                    isWarning = state.hasPermissionIssues,
                    icon = appIcon(R.drawable.oui_pin_bouncer_confirm),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPermissions
                )
                OneUiStatTile(
                    caption = displayVersion,
                    valueText = if (state.updateAvailable && displayLatestVersion.isNotEmpty()) displayLatestVersion else displayVersion,
                    status = if (state.updateAvailable) s.versionTapToUpdate else s.versionLatestVersion,
                    isWarning = state.updateAvailable,
                    icon = appIcon(R.drawable.oui_custom_download),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenUpdater
                )
            }
        }

        if (state.conversionLogEnabled) {
            item(key = "home-log-header") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.recentConversions,
                        style = OneUi.type.sectionLabel,
                        color = c.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.conversionLogEntries.isNotEmpty()) {
                        OneUiTextButton(
                            text = s.clearLogAction,
                            onClick = {
                                if (!isClearingLog) {
                                    isClearingLog = true
                                    scope.launch {
                                        logFadeAlpha.animateTo(
                                            0f,
                                            tween(OneUiDuration.Dialog, easing = OneUiEasing.Exit)
                                        )
                                        viewModel.clearConversionLog()
                                        logFadeAlpha.snapTo(1f)
                                        isClearingLog = false
                                    }
                                }
                            }
                        )
                    }
                    OneUiTextButton(
                        text = s.stopLogAction,
                        onClick = { viewModel.setConversionLogEnabled(false) }
                    )
                }
            }
            if (state.conversionLogEntries.isEmpty() && state.isConversionLogLoading) {
                item(key = "home-log-loading") {
                    OneUiCardGroup {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            OneUiLoadingIndicator(size = 24.dp)
                        }
                    }
                }
            } else if (state.conversionLogEntries.isEmpty()) {
                item(key = "home-log-empty") {
                    OneUiCardGroup {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp, horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = s.noConversionsYet,
                                style = OneUi.type.body,
                                color = c.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                item(key = "home-log-card") {
                    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
                    OneUiCardGroup(
                        modifier = Modifier.graphicsLayer {
                            alpha = logFadeAlpha.value
                            val sScale = 0.96f + 0.04f * logFadeAlpha.value
                            scaleX = sScale
                            scaleY = sScale
                        }
                    ) {
                        state.conversionLogEntries.forEachIndexed { index, entry ->
                            val app = state.installedAppsByPackage[entry.packageName.lowercase()]
                            val isLast = index == state.conversionLogEntries.lastIndex
                            OneUiListRow(
                                title = entry.appLabel,
                                summary = entry.title.ifBlank { entry.text },
                                leadingSlot = {
                                    OneUiAppAvatar(
                                        app = app,
                                        fallbackLabel = entry.appLabel,
                                        size = 36.dp,
                                        packageName = entry.packageName
                                    )
                                },
                                trailing = {
                                    Text(
                                        text = timeFormat.format(Date(entry.postedAtMs)),
                                        style = OneUi.type.caption,
                                        color = c.onSurfaceVariant
                                    )
                                },
                                showDivider = !isLast,
                                onClick = { selectedLogEntry = entry }
                            )
                        }
                    }
                }
                if (state.conversionLogHasMore) {
                    item(key = "home-log-more") {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .graphicsLayer { alpha = logFadeAlpha.value },
                            contentAlignment = Alignment.Center
                        ) {
                            OneUiCapsuleButton(
                                text = s.loadMore,
                                enabled = !state.isConversionLogLoading,
                                onClick = { viewModel.loadMoreConversionLog() }
                            )
                        }
                    }
                }
            }
        } else {
            item(key = "home-log-disabled") {
                Spacer(Modifier.height(12.dp))
                OneUiCardGroup {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = s.conversionLogDisabled,
                            style = OneUi.type.body,
                            color = c.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        OneUiCapsuleButton(
                            text = s.enable,
                            onClick = { viewModel.setConversionLogEnabled(true) }
                        )
                    }
                }
            }
        }
    }

    selectedLogEntry?.let { entry ->
        val app = state.installedAppsByPackage[entry.packageName.lowercase()]
        val formattedTime = remember(entry.postedAtMs) {
            SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(entry.postedAtMs))
        }
        ConversionLogEntrySheet(
            entry = entry,
            app = app,
            formattedTime = formattedTime,
            strings = s,
            onCopyPayload = {
                viewModel.copyTextToClipboard("LiveBridge Payload", entry.payloadJson, s.payloadCopied)
            },
            onDismiss = { selectedLogEntry = null }
        )
    }
}

@Composable
private fun ConversionLogEntrySheet(
    entry: ConversionLogItem,
    app: com.appsfolder.livebridge.data.InstalledAppInfo?,
    formattedTime: String,
    strings: com.appsfolder.livebridge.data.AppStrings,
    onCopyPayload: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = OneUi.colors
    OneUiBottomSheet(onDismiss = onDismiss) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val sheetMax = (maxHeight * 0.6f).coerceAtLeast(240.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = sheetMax)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OneUiAppAvatar(
                        app = app,
                        fallbackLabel = entry.appLabel,
                        size = 42.dp,
                        packageName = entry.packageName
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(strings.conversionLogFrom(entry.appLabel), style = OneUi.type.sectionHeader, color = c.onSurface)
                        Text(strings.conversionLogAt(formattedTime), style = OneUi.type.listSecondary, color = c.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(16.dp))
                OneUiSectionLabel(strings.conversionLogEntryTitleLabel, Modifier.padding(top = 0.dp))
                OneUiCardGroup(containerColor = c.background) {
                    Text(
                        text = entry.title.ifBlank { "—" },
                        style = OneUi.type.listPrimary,
                        color = c.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                OneUiSectionLabel(strings.notificationTextOption, Modifier.padding(top = 0.dp))
                OneUiCardGroup(containerColor = c.background) {
                    Text(
                        text = entry.text.ifBlank { "—" },
                        style = OneUi.type.body,
                        color = c.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.payloadJsonTitle,
                        style = OneUi.type.sectionLabel,
                        color = c.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 14.dp)
                    )
                    OneUiCapsuleButton(
                        text = strings.copyAction,
                        onClick = onCopyPayload
                    )
                }
                Spacer(Modifier.height(8.dp))
                OneUiCardGroup(containerColor = c.background) {
                    SelectionContainer {
                        Text(
                            text = entry.payloadJson.ifBlank { "{}" },
                            style = OneUi.type.caption,
                            color = c.onSurface,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RulesTabScreen(
    state: LiveBridgeUiState,
    listState: LazyListState,
    hazeState: HazeState,
    reserveBottomBarSpace: Boolean,
    onNavigate: (String) -> Unit,
) {
    val s = state.strings
    val c = OneUi.colors

    OneUiHeroScaffold(
        title = s.redesignRulesTitle,
        hazeState = hazeState,
        listState = listState,
        reserveBottomBarSpace = reserveBottomBarSpace,
    ) {
        item(key = "rules-dictionary-card") {
            OneUiCardGroup {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .recoilClickable(RecoilKind.Card, OneUiShapes.Card, hapticOnTap = true) {
                            onNavigate(Routes.RULES_DICTIONARY)
                        }
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(c.accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = appIcon(R.drawable.oui_custom_translate),
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.dictionaryTitle, style = OneUi.type.sectionHeader, color = c.onSurface)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            s.dictionaryManageSubtitle,
                            style = OneUi.type.listSecondary,
                            color = c.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item(key = "rules-primary-group") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.progressTitle,
                    leadingIcon = appIcon(R.drawable.oui_custom_download),
                    onClick = { onNavigate(Routes.RULES_PROGRESS) }
                )
                OneUiListRow(
                    title = s.otpCodesTitle,
                    leadingIcon = appIcon(R.drawable.oui_stat_sys_branded_vpn),
                    onClick = { onNavigate(Routes.RULES_OTP) }
                )
                OneUiListRow(
                    title = s.smartConversionTitle,
                    leadingIcon = appIcon(R.drawable.oui_custom_galaxy_ai),
                    onClick = { onNavigate(Routes.RULES_SMART) }
                )
                OneUiListRow(
                    title = s.networkConnectionsTitle,
                    leadingIcon = appIcon(R.drawable.oui_sec_ic_wifi_signal_4),
                    onClick = { onNavigate(Routes.RULES_NETWORK) }
                )
                OneUiListRow(
                    title = s.miscellaneousTitle,
                    leadingIcon = appIcon(R.drawable.oui_ic_mw_divider_option_btn_rotate_3w_lr2_mtrl),
                    showDivider = false,
                    onClick = { onNavigate(Routes.RULES_MISC) }
                )
            }
        }

        item(key = "rules-secondary-group") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.appPresentationSettings,
                    leadingIcon = appIcon(R.drawable.oui_ic_split_view),
                    onClick = { onNavigate(Routes.RULES_PER_APP) }
                )
                OneUiListRow(
                    title = s.bypassTitle,
                    summary = s.bypassDescription,
                    leadingIcon = appIcon(R.drawable.oui_ic_quick_settings),
                    showDivider = false,
                    onClick = { onNavigate(Routes.RULES_BYPASS) }
                )
            }
        }
    }
}

@Composable
fun SettingsTabScreen(
    state: LiveBridgeUiState,
    listState: LazyListState,
    hazeState: HazeState,
    reserveBottomBarSpace: Boolean,
    onNavigate: (String) -> Unit,
) {
    val s = state.strings
    val c = OneUi.colors
    val displayVersion = state.currentVersion.trim().let {
        if (it.isEmpty()) "v2.3.3" else if (it.startsWith("v", ignoreCase = true)) it else "v$it"
    }
    val displayLatest = state.latestReleaseVersion.trim().let {
        if (it.isEmpty()) "" else if (it.startsWith("v", ignoreCase = true)) it else "v$it"
    }
    val localContext = LocalContext.current
    val watchInstallerAvailable = remember(localContext) { WatchInstaller.available(localContext) }
    var showWatchInstallerSheet by rememberSaveable { mutableStateOf(false) }

    OneUiHeroScaffold(
        title = s.settingsTitle,
        hazeState = hazeState,
        listState = listState,
        reserveBottomBarSpace = reserveBottomBarSpace,
    ) {
        item(key = "settings-updater-card") {
            OneUiCardGroup(containerColor = if (state.updateAvailable) c.warningSurface else c.surface) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .recoilClickable(RecoilKind.Card, OneUiShapes.Card, hapticOnTap = true) {
                            onNavigate(Routes.SETTINGS_UPDATE)
                        }
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AdaptiveAppIconBadge(size = 48.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (state.updateAvailable) s.updateProfileNewVersionTitle else "LiveBridge $displayVersion",
                            style = OneUi.type.sectionHeader,
                            color = c.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = when {
                                state.updateAvailable && displayLatest.isNotEmpty() ->
                                    s.updateProfileVersionSubtitle(displayVersion, displayLatest)
                                state.updateAvailable -> s.updateProfileAvailableSubtitle
                                else -> s.updateProfileOpenSubtitle
                            },
                            style = OneUi.type.listSecondary,
                            color = c.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "settings-main-list") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.experimentalTitle,
                    onClick = { onNavigate(Routes.SETTINGS_EXPERIMENTAL) }
                )
                OneUiListRow(
                    title = s.brandSpecificTitle,
                    onClick = { onNavigate(Routes.SETTINGS_BRAND) }
                )
                OneUiListRow(
                    title = s.accessTitle,
                    trailing = if (state.hasPermissionIssues) {
                        {
                            Icon(
                                painter = appIcon(R.drawable.oui_custom_alert),
                                contentDescription = s.permissionCheckRequired,
                                tint = c.warning,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = { onNavigate(Routes.SETTINGS_PERMISSIONS) }
                )
                OneUiListRow(
                    title = s.appConfigTitle,
                    onClick = { onNavigate(Routes.SETTINGS_APP_CONFIG) }
                )
                OneUiListRow(
                    title = s.backupRestoreTitle,
                    onClick = { onNavigate(Routes.SETTINGS_BACKUP) }
                )
                OneUiListRow(
                    title = s.liveNotificationsGuideRowTitle,
                    summary = s.liveNotificationsGuideRowSubtitle,
                    showDivider = false,
                    onClick = { onNavigate(Routes.WELCOME_GUIDE) }
                )
            }
        }

        if (state.wearOsAvailable && watchInstallerAvailable) {
            item(key = "settings-wear-companion") {
                Spacer(Modifier.height(12.dp))
                OneUiCardGroup {
                    OneUiListRow(
                        title = "Wear OS companion app",
                        summary = "Install or update LiveBridge on your Galaxy Watch for Now Bar support",
                        leadingIcon = appIcon(R.drawable.oui_list_ic_wearable),
                        leadingCircleColor = c.accent,
                        showDivider = false,
                        onClick = { showWatchInstallerSheet = true }
                    )
                }
            }
        }
    }

    if (showWatchInstallerSheet) {
        WearCompanionInstallerSheet(
            onDismiss = {
                WatchInstaller.resetPairing()
                showWatchInstallerSheet = false
            }
        )
    }
}

@Composable
fun AdaptiveAppIconBadge(size: Dp = 48.dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val launcherIconRes = appLauncherIconRes()
    val bitmap: ImageBitmap? = remember(context, launcherIconRes) {
        runCatching {
            val drawable = ContextCompat.getDrawable(context, launcherIconRes) ?: return@runCatching null
            val px = 144
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, px, px)
            drawable.draw(canvas)
            bmp.asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
        )
    } else {
        Box(
            modifier
                .size(size)
                .clip(CircleShape)
                .background(OneUi.colors.accent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = appIcon(R.drawable.oui_nowbar_battery_fast_charging_icon),
                contentDescription = null,
                tint = OneUiGray.G01,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}
