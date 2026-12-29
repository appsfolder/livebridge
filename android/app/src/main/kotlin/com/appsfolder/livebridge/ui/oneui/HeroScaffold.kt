package com.appsfolder.livebridge.ui.oneui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.appsfolder.livebridge.R
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

@Composable
fun OneUiHeroScaffold(
    title: String,
    subtitle: String? = null,
    actions: List<OneUiAction> = emptyList(),
    upIcon: Painter = appIcon(R.drawable.oui_custom_chevron_up),
    hazeState: HazeState = remember { HazeState() },
    listState: LazyListState = rememberLazyListState(),
    bottomBar: (@Composable (Modifier) -> Unit)? = null,
    reserveBottomBarSpace: Boolean = bottomBar != null,
    content: LazyListScope.() -> Unit,
) {
    val c = OneUi.colors
    val scope = rememberCoroutineScope()
    val blurActive = LocalOneUiScreenPhase.current == OneUiScreenPhase.SETTLED
    SideEffect { hazeState.blurEnabled = blurActive }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(c.background)
    ) {
        val isShortWindow = maxHeight < 480.dp
        val heroHeight = if (isShortWindow) 76.dp else (maxHeight * OneUiDimens.HeroFraction).coerceIn(180.dp, 300.dp)
        val heroPx = with(LocalDensity.current) { heroHeight.toPx() }
        val collapse by remember(heroPx) {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) {
                    1f
                } else {
                    (listState.firstVisibleItemScrollOffset / (heroPx - 64f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                }
            }
        }
        val showGoTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 5 } }
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val hasBottomBar = bottomBar != null || reserveBottomBarSpace
        val bottomClear = if (hasBottomBar) {
            OneUiDimens.BottomNavHeight + OneUiDimens.BottomNavOffset + 20.dp
        } else {
            28.dp
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
            contentPadding = PaddingValues(
                start = OneUiDimens.PageMargin,
                end = OneUiDimens.PageMargin,
                bottom = navBottom + bottomClear
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "oneui-hero") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(heroHeight),
                    contentAlignment = Alignment.Center
                ) {
                    if (isShortWindow) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                title,
                                style = OneUi.type.toolbarTitle,
                                color = c.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            actions.forEach { a ->
                                Box(
                                    Modifier
                                        .size(OneUiDimens.ActionSlot)
                                        .recoilClickable(RecoilKind.Button, CircleShape, enabled = a.enabled, hapticOnTap = true, onClick = a.onClick),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(a.icon, a.label, tint = c.onSurface, modifier = Modifier.size(OneUiDimens.IconSize))
                                }
                            }
                        }
                    } else {
                        Column(
                            Modifier
                                .align(Alignment.Center)
                                .graphicsLayer {
                                    val s = 1f - 0.4f * collapse
                                    scaleX = s
                                    scaleY = s
                                    alpha = (1f - collapse * 1.6f).coerceIn(0f, 1f)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(title, style = OneUi.type.hero, color = c.onSurface, textAlign = TextAlign.Center)
                            if (subtitle != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(subtitle, style = OneUi.type.heroSubtitle, color = c.onSurfaceVariant)
                            }
                        }
                        if (actions.isNotEmpty()) {
                            Row(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .height(OneUiDimens.ToolbarHeight)
                                    .padding(end = 2.dp)
                                    .graphicsLayer { alpha = 1f - collapse },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                actions.forEach { a ->
                                    Box(
                                        Modifier
                                            .size(OneUiDimens.ActionSlot)
                                            .recoilClickable(RecoilKind.Button, CircleShape, enabled = a.enabled, hapticOnTap = true, onClick = a.onClick),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(a.icon, a.label, tint = c.onSurface, modifier = Modifier.size(OneUiDimens.IconSize))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item(key = "oneui-body-wrapper") {
                // Keep readable column width on tablets while staying full-width on phones.
            }
            content()
        }

        OneUiTopEdgeVeil(hazeState, Modifier.align(Alignment.TopCenter))
        if (hasBottomBar) {
            OneUiBottomEdgeVeil(hazeState, Modifier.align(Alignment.BottomCenter))
        }

        val pillAlpha = ((collapse - 0.7f) / 0.3f).coerceIn(0f, 1f)
        if (actions.isNotEmpty() && pillAlpha > 0f) {
            OneUiTopActionPill(
                actions = actions,
                hazeState = hazeState,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = OneUiDimens.TopPillTopOffset, end = OneUiDimens.TopPillEndMargin)
                    .graphicsLayer { alpha = pillAlpha },
            )
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OneUiGoToTop(showGoTop, upIcon, hazeState) {
                scope.launch { listState.animateScrollToItem(0) }
            }
            Spacer(Modifier.height(8.dp))
            if (bottomBar != null) {
                bottomBar(Modifier.padding(bottom = OneUiDimens.BottomNavOffset))
            } else if (reserveBottomBarSpace) {
                Spacer(Modifier.height(OneUiDimens.BottomNavHeight + OneUiDimens.BottomNavOffset))
            }
        }
    }
}

@Composable
fun OneUiDetailScaffold(
    title: String,
    onBack: () -> Unit,
    actions: List<OneUiAction> = emptyList(),
    avoidKeyboard: Boolean = false,
    floatingBottomReservedHeight: Dp = 0.dp,
    floatingBottom: (@Composable (HazeState) -> Unit)? = null,
    hazeState: HazeState = remember { HazeState(initialBlurEnabled = false) },
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val c = OneUi.colors
    val scope = rememberCoroutineScope()
    val blurActive = LocalOneUiScreenPhase.current == OneUiScreenPhase.SETTLED
    SideEffect { hazeState.blurEnabled = blurActive }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val showGoTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 6 } }
    val headerTopPadding = statusTop + OneUiDimens.ToolbarHeight + 8.dp
    val bottomClear = (if (floatingBottom != null) floatingBottomReservedHeight.coerceAtLeast(68.dp) else 24.dp) + navBottom

    val containerModifier = if (avoidKeyboard) {
        Modifier
            .fillMaxSize()
            .background(c.background)
            .imePadding()
    } else {
        Modifier
            .fillMaxSize()
            .background(c.background)
    }

    BoxWithConstraints(containerModifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
            contentPadding = PaddingValues(
                start = OneUiDimens.PageMargin,
                end = OneUiDimens.PageMargin,
                top = headerTopPadding,
                bottom = bottomClear
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            content()
        }

        OneUiTopEdgeVeil(hazeState, Modifier.align(Alignment.TopCenter))
        if (floatingBottom != null) {
            OneUiBottomEdgeVeil(
                hazeState = hazeState,
                modifier = Modifier.align(Alignment.BottomCenter),
                height = 96.dp
            )
        }

        Row(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .height(OneUiDimens.ToolbarHeight)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .recoilClickable(RecoilKind.Button, CircleShape, hapticOnTap = true, onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = appIcon(R.drawable.oui_custom_back),
                    contentDescription = "Back",
                    tint = c.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.size(4.dp))
            Text(
                text = title,
                style = OneUi.type.subpageTitle,
                color = c.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
            )
            if (actions.isNotEmpty()) {
                Spacer(Modifier.size(8.dp))
                OneUiTopActionPill(actions = actions, hazeState = hazeState)
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 640.dp)
                .navigationBarsPadding()
                .padding(bottom = OneUiDimens.BottomNavOffset),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OneUiGoToTop(
                visible = showGoTop,
                icon = appIcon(R.drawable.oui_custom_chevron_up),
                hazeState = hazeState
            ) {
                scope.launch { listState.animateScrollToItem(0) }
            }
            if (floatingBottom != null) {
                Spacer(Modifier.height(8.dp))
                floatingBottom(hazeState)
            }
        }
    }
}
