package com.appsfolder.livebridge.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.data.LiveBridgeUiState
import com.appsfolder.livebridge.data.LiveBridgeViewModel
import com.appsfolder.livebridge.ui.oneui.OneUi
import com.appsfolder.livebridge.ui.oneui.OneUiCapsuleButton
import com.appsfolder.livebridge.ui.oneui.OneUiCardGroup
import com.appsfolder.livebridge.ui.oneui.OneUiDimens
import com.appsfolder.livebridge.ui.oneui.OneUiDuration
import com.appsfolder.livebridge.ui.oneui.OneUiEasing
import com.appsfolder.livebridge.ui.oneui.OneUiListRow
import com.appsfolder.livebridge.ui.oneui.OneUiShapes
import com.appsfolder.livebridge.ui.oneui.RecoilKind
import com.appsfolder.livebridge.ui.oneui.recoilClickable
import kotlinx.coroutines.launch

private const val GUIDE_PAGE_COUNT = 5

@Composable
fun WelcomeGuideScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    isFirstRun: Boolean,
    onFinish: () -> Unit,
) {
    val s = state.strings
    val c = OneUi.colors
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { GUIDE_PAGE_COUNT })
    val isLastPage = pagerState.currentPage == GUIDE_PAGE_COUNT - 1

    BackHandler {
        if (pagerState.currentPage > 0) {
            scope.launch {
                pagerState.animateScrollToPage(
                    page = pagerState.currentPage - 1,
                    animationSpec = tween(OneUiDuration.Default, easing = OneUiEasing.Default)
                )
            }
        } else {
            onFinish()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
        ) {
            // Top bar: step indicator + Skip/Close capsule
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = s.guideStepIndicator(pagerState.currentPage + 1, GUIDE_PAGE_COUNT),
                    style = OneUi.type.sectionLabel,
                    color = c.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .clip(OneUiShapes.Capsule)
                        .background(c.surface)
                        .recoilClickable(RecoilKind.Button, OneUiShapes.Capsule, hapticOnTap = true) {
                            onFinish()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isFirstRun) s.guideSkipAction else s.guideDoneAction,
                        style = OneUi.type.chip,
                        color = c.onSurface
                    )
                }
            }

            // Pager body
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> GuideWelcomePage(state = state)
                    1 -> GuidePermissionsSetupPage(state = state, viewModel = viewModel)
                    2 -> GuideRulesAndAppsPage(state = state)
                    3 -> GuideActionsAndMonitorsPage(state = state)
                    else -> GuideTipsAndReliabilityPage(state = state)
                }
            }

            // Bottom page indicator dots + Back / Next / Get Started controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(GUIDE_PAGE_COUNT) { index ->
                        val selected = index == pagerState.currentPage
                        val dotWidth by animateDpAsState(
                            targetValue = if (selected) 22.dp else 8.dp,
                            animationSpec = tween(OneUiDuration.Default, easing = OneUiEasing.Default),
                            label = "guideDotWidth"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (selected) c.accent else c.onSurfaceVariant.copy(alpha = 0.28f),
                            animationSpec = tween(OneUiDuration.Default, easing = OneUiEasing.Default),
                            label = "guideDotColor"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (pagerState.currentPage > 0) {
                        OneUiCapsuleButton(
                            text = s.guideBackAction,
                            accentFilled = false,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = pagerState.currentPage - 1,
                                        animationSpec = tween(OneUiDuration.Default, easing = OneUiEasing.Default)
                                    )
                                }
                            }
                        )
                    }
                    OneUiCapsuleButton(
                        text = when {
                            isLastPage && isFirstRun -> s.guideGetStartedAction
                            isLastPage -> s.guideDoneAction
                            else -> s.guideNextAction
                        },
                        accentFilled = true,
                        modifier = Modifier.weight(if (pagerState.currentPage > 0) 1.5f else 1f),
                        onClick = {
                            if (isLastPage) {
                                onFinish()
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = pagerState.currentPage + 1,
                                        animationSpec = tween(OneUiDuration.Default, easing = OneUiEasing.Default)
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GuidePageShell(
    title: String,
    subtitle: String,
    heroSlot: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val c = OneUi.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = OneUiDimens.PageMargin, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))
        heroSlot()
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = OneUi.type.hero,
            color = c.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = OneUi.type.body,
            color = c.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(22.dp))
        content()
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun GuideHeroIcon(
    drawableRes: Int,
    tintBackground: Color,
) {
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(tintBackground),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(drawableRes),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(34.dp)
        )
    }
}

@Composable
private fun GuideWelcomePage(state: LiveBridgeUiState) {
    val s = state.strings
    val c = OneUi.colors
    GuidePageShell(
        title = s.guidePage1Title,
        subtitle = s.guidePage1Subtitle,
        heroSlot = { AdaptiveAppIconBadge(size = 72.dp) }
    ) {
        OneUiCardGroup {
            OneUiListRow(
                title = s.guideFeature1Title,
                summary = s.guideFeature1Body,
                leadingIcon = painterResource(R.drawable.oui_ic_summarize_notification),
                leadingCircleColor = c.accent
            )
            OneUiListRow(
                title = s.guideFeature2Title,
                summary = s.guideFeature2Body,
                leadingIcon = painterResource(R.drawable.oui_custom_check),
                leadingCircleColor = c.positive
            )
            OneUiListRow(
                title = s.guideFeature3Title,
                summary = s.guideFeature3Body,
                leadingIcon = painterResource(R.drawable.oui_list_ic_wearable),
                leadingCircleColor = c.warning,
                showDivider = false
            )
        }
    }
}

@Composable
private fun GuidePermissionsSetupPage(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
) {
    val s = state.strings
    val c = OneUi.colors
    GuidePageShell(
        title = s.guidePage2Title,
        subtitle = s.guidePage2Subtitle,
        heroSlot = {
            GuideHeroIcon(
                drawableRes = R.drawable.oui_ic_category_security_privacy,
                tintBackground = c.accent
            )
        }
    ) {
        OneUiCardGroup {
            OneUiListRow(
                title = s.listenerAccess,
                summary = s.guidePermListenerBody,
                trailing = {
                    GuideStatusPill(
                        granted = state.listenerEnabled,
                        readyText = s.guideStatusReady,
                        neededText = s.guideStatusNeeded
                    )
                },
                onClick = { viewModel.openListenerSettings() }
            )
            OneUiListRow(
                title = s.postNotifications,
                summary = s.guidePermPostBody,
                trailing = {
                    GuideStatusPill(
                        granted = state.notificationsGranted,
                        readyText = s.guideStatusReady,
                        neededText = s.guideStatusNeeded
                    )
                },
                showDivider = !state.hidePromotedAccess,
                onClick = { viewModel.openAppNotificationSettings() }
            )
            if (!state.hidePromotedAccess) {
                OneUiListRow(
                    title = s.liveUpdatesAccess,
                    summary = s.guidePermPromotedBody,
                    trailing = {
                        GuideStatusPill(
                            granted = state.promotedAccess.granted,
                            readyText = s.guideStatusReady,
                            neededText = s.guideStatusNeeded
                        )
                    },
                    showDivider = false,
                    onClick = { viewModel.openPromotedNotificationSettings() }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        OneUiCardGroup {
            Column(Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = s.guideDevOptionsCardTitle,
                        style = OneUi.type.listPrimary,
                        fontWeight = FontWeight.SemiBold,
                        color = c.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(OneUiShapes.Capsule)
                            .background(c.accent.copy(alpha = 0.14f))
                            .recoilClickable(RecoilKind.Button, OneUiShapes.Capsule, hapticOnTap = true) {
                                viewModel.openDeveloperOptionsSettings()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = s.guideOpenAction,
                            style = OneUi.type.chip,
                            color = c.accent
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = s.liveNotificationsGuideStep1Title,
                    style = OneUi.type.listPrimary,
                    color = c.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = s.liveNotificationsGuideStep1Body,
                    style = OneUi.type.listSecondary,
                    color = c.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = s.liveNotificationsGuideStep2Title,
                    style = OneUi.type.listPrimary,
                    color = c.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = s.liveNotificationsGuideStep2Body,
                    style = OneUi.type.listSecondary,
                    color = c.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GuideStatusPill(
    granted: Boolean,
    readyText: String,
    neededText: String,
) {
    val c = OneUi.colors
    val bg = if (granted) c.positive.copy(alpha = 0.16f) else c.warningSurface
    val fg = if (granted) c.positive else c.warning
    Box(
        modifier = Modifier
            .clip(OneUiShapes.Capsule)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (granted) readyText else neededText,
            style = OneUi.type.caption,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

@Composable
private fun GuideRulesAndAppsPage(state: LiveBridgeUiState) {
    val s = state.strings
    val c = OneUi.colors
    GuidePageShell(
        title = s.guidePage3Title,
        subtitle = s.guidePage3Subtitle,
        heroSlot = {
            GuideHeroIcon(
                drawableRes = R.drawable.oui_ic_note_task_shortcut_keyguard,
                tintBackground = c.accent
            )
        }
    ) {
        OneUiCardGroup {
            OneUiListRow(
                title = s.guideRuleSmartTitle,
                summary = s.guideRuleSmartBody,
                leadingIcon = painterResource(R.drawable.oui_custom_galaxy_ai),
                leadingCircleColor = c.accent
            )
            OneUiListRow(
                title = s.guideRuleBypassTitle,
                summary = s.guideRuleBypassBody,
                leadingIcon = painterResource(R.drawable.oui_ic_summarize_notification),
                leadingCircleColor = c.positive
            )
            OneUiListRow(
                title = s.guideRulePerAppTitle,
                summary = s.guideRulePerAppBody,
                leadingIcon = painterResource(R.drawable.oui_tw_ic_ab_edit_mtrl),
                leadingCircleColor = c.warning,
                showDivider = false
            )
        }
    }
}

@Composable
private fun GuideActionsAndMonitorsPage(state: LiveBridgeUiState) {
    val s = state.strings
    val c = OneUi.colors
    GuidePageShell(
        title = s.guidePage4Title,
        subtitle = s.guidePage4Subtitle,
        heroSlot = {
            GuideHeroIcon(
                drawableRes = R.drawable.oui_ic_charging_noti,
                tintBackground = c.positive
            )
        }
    ) {
        OneUiCardGroup {
            OneUiListRow(
                title = s.guideActionsTitle,
                summary = s.guideActionsBody,
                leadingIcon = painterResource(R.drawable.oui_list_ic_accessmsg),
                leadingCircleColor = c.accent
            )
            OneUiListRow(
                title = s.guideSoundsTitle,
                summary = s.guideSoundsBody,
                leadingIcon = painterResource(R.drawable.oui_ic_notifications_sound),
                leadingCircleColor = c.warning
            )
            OneUiListRow(
                title = s.guideMonitorsTitle,
                summary = s.guideMonitorsBody,
                leadingIcon = painterResource(R.drawable.oui_systemui_ic_buds4_pair_solid),
                leadingCircleColor = c.positive,
                showDivider = false
            )
        }
    }
}

@Composable
private fun GuideTipsAndReliabilityPage(state: LiveBridgeUiState) {
    val s = state.strings
    val c = OneUi.colors
    GuidePageShell(
        title = s.guidePage5Title,
        subtitle = s.guidePage5Subtitle,
        heroSlot = {
            GuideHeroIcon(
                drawableRes = R.drawable.oui_ic_category_battery_performance,
                tintBackground = c.accent
            )
        }
    ) {
        OneUiCardGroup {
            OneUiListRow(
                title = s.guideTipBatteryTitle,
                summary = s.guideTipBatteryBody,
                leadingIcon = painterResource(R.drawable.oui_ic_category_battery_performance),
                leadingCircleColor = c.positive
            )
            OneUiListRow(
                title = s.guideTipFiltersTitle,
                summary = s.guideTipFiltersBody,
                leadingIcon = painterResource(R.drawable.oui_ic_quick_settings),
                leadingCircleColor = c.accent
            )
            OneUiListRow(
                title = s.guideTipBackupTitle,
                summary = s.guideTipBackupBody,
                leadingIcon = painterResource(R.drawable.oui_ic_info),
                leadingCircleColor = c.warning,
                showDivider = false
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = s.guideReopenHint,
            style = OneUi.type.caption,
            color = c.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}
