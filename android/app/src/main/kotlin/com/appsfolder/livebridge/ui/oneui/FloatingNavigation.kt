package com.appsfolder.livebridge.ui.oneui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

enum class OneUiNavIconAnimation {
    NONE,
    HOME_POP,
    RULES_WRITE,
    SETTINGS_ROTATE,
}

data class OneUiNavItem(
    val label: String,
    val icon: Painter,
    val selectedIcon: Painter = icon,
    val animation: OneUiNavIconAnimation = OneUiNavIconAnimation.NONE,
)

data class OneUiAction(
    val icon: Painter,
    val label: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

private const val ONE_UI_PEN_PATH_DATA =
    "M23.41,6L22,4.59C21.63,4.21 21.12,4 20.59,4C20.06,4 19.55,4.21 19.18,4.59" +
        "L11.39,12.38L9.09,14.68L8.04,18.9C8.01,18.96 8,19.04 8,19.11" +
        "C8,19.6 8.4,20 8.89,20C8.96,20 9.04,19.99 9.11,19.97" +
        "L13.33,18.92L15.63,16.62L23.42,8.83C23.79,8.45 24,7.94 24,7.41" +
        "C24,6.88 23.79,6.37 23.41,6Z" +
        "M14.21,15.21L13.21,16.21L11.8,14.8L12.8,13.8L20.59,6L22,7.41L14.21,15.21Z"

@Composable
private fun OneUiWritingPenIcon(
    contentDescription: String?,
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val strokeProgress = remember { Animatable(1f) }
    val penWriteBlend = remember { Animatable(0f) }
    var wasSelected by remember { mutableStateOf(selected) }

    val penPath = remember {
        PathParser().parsePathString(ONE_UI_PEN_PATH_DATA).toPath().apply {
            fillType = PathFillType.EvenOdd
        }
    }
    val squigglePath = remember {
        Path().apply {
            moveTo(3.83f, 8.67f)
            cubicTo(6.15f, 8.67f, 8.34f, 9.45f, 8.34f, 10.98f)
            cubicTo(8.34f, 12.25f, 7.10f, 12.80f, 5.71f, 12.94f)
            cubicTo(3.25f, 13.20f, 1.33f, 14.15f, 1.33f, 16.00f)
            cubicTo(1.33f, 17.85f, 3.35f, 19.00f, 7.00f, 19.00f)
        }
    }
    val squiggleMeasure = remember(squigglePath) {
        PathMeasure().apply { setPath(squigglePath, false) }
    }
    val drawnPath = remember { Path() }

    LaunchedEffect(selected) {
        val newlySelected = selected && !wasSelected
        wasSelected = selected
        if (!newlySelected) {
            if (!selected) {
                strokeProgress.snapTo(1f)
                penWriteBlend.snapTo(0f)
            }
            return@LaunchedEffect
        }
        strokeProgress.snapTo(0f)
        penWriteBlend.snapTo(1f)
        strokeProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(OneUiDuration.PushEnter, easing = OneUiEasing.SineOut80)
        )
        penWriteBlend.animateTo(
            targetValue = 0f,
            animationSpec = tween(OneUiDuration.Short, easing = OneUiEasing.Default)
        )
    }

    val semanticsMod = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .size(OneUiDimens.IconSize)
            .then(semanticsMod)
    ) {
        val unitScale = size.minDimension / 24f
        val progress = strokeProgress.value.coerceIn(0f, 1f)
        val blend = penWriteBlend.value.coerceIn(0f, 1f)
        val totalLen = squiggleMeasure.length
        val dist = progress * totalLen

        scale(scaleX = unitScale, scaleY = unitScale, pivot = Offset.Zero) {
            if (progress > 0.001f && totalLen > 0f) {
                drawnPath.reset()
                squiggleMeasure.getSegment(0f, dist, drawnPath, startWithMoveTo = true)
                drawPath(
                    path = drawnPath,
                    color = tint,
                    style = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            val rawTip = if (totalLen > 0f) squiggleMeasure.getPosition(dist) else Offset(8.4f, 19.3f)
            val tip = if (rawTip == Offset.Unspecified) Offset(8.4f, 19.3f) else rawTip
            val rawTangent = if (totalLen > 0f) squiggleMeasure.getTangent(dist) else Offset.Zero
            val tangentX = if (rawTangent == Offset.Unspecified) 0f else rawTangent.x

            val nibX = 8.4f
            val nibY = 19.3f
            val dx = (tip.x - nibX) * blend
            val dy = (tip.y - nibY) * blend
            val tilt = (14f + tangentX * 8f) * blend

            translate(left = dx, top = dy) {
                rotate(degrees = tilt, pivot = Offset(nibX, nibY)) {
                    drawPath(path = penPath, color = tint)
                }
            }
        }
    }
}

@Composable
private fun OneUiAnimatedNavIcon(
    painter: Painter,
    contentDescription: String?,
    selected: Boolean,
    animation: OneUiNavIconAnimation,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    if (animation == OneUiNavIconAnimation.RULES_WRITE && LocalUseOneUiIcons.current) {
        OneUiWritingPenIcon(
            contentDescription = contentDescription,
            selected = selected,
            tint = tint,
            modifier = modifier
        )
        return
    }

    val density = LocalDensity.current
    val scale = remember { Animatable(1f) }
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    val rotation = remember { Animatable(0f) }
    var wasSelected by remember { mutableStateOf(selected) }

    LaunchedEffect(selected, animation) {
        val newlySelected = selected && !wasSelected
        wasSelected = selected
        if (!newlySelected || animation == OneUiNavIconAnimation.NONE) {
            if (!selected) {
                scale.snapTo(1f)
                offsetX.snapTo(0f)
                offsetY.snapTo(0f)
                rotation.snapTo(0f)
            }
            return@LaunchedEffect
        }

        val dpPx = density.density
        when (animation) {
            OneUiNavIconAnimation.HOME_POP -> {
                coroutineScope {
                    launch {
                        scale.animateTo(1.26f, tween(OneUiDuration.Short, easing = OneUiEasing.Overshoot))
                        scale.animateTo(0.93f, tween(OneUiDuration.RecoilPress, easing = OneUiEasing.Default))
                        scale.animateTo(1f, tween(OneUiDuration.Short, easing = OneUiEasing.Default))
                    }
                    launch {
                        offsetY.animateTo(-3.5f * dpPx, tween(OneUiDuration.Short, easing = OneUiEasing.Overshoot))
                        offsetY.animateTo(0.8f * dpPx, tween(OneUiDuration.RecoilPress, easing = OneUiEasing.Default))
                        offsetY.animateTo(0f, tween(OneUiDuration.Short, easing = OneUiEasing.Default))
                    }
                }
            }
            OneUiNavIconAnimation.SETTINGS_ROTATE -> {
                rotation.snapTo(0f)
                coroutineScope {
                    launch {
                        rotation.animateTo(180f, tween(OneUiDuration.PushEnter, easing = OneUiEasing.Overshoot))
                        rotation.snapTo(0f)
                    }
                    launch {
                        scale.animateTo(1.14f, tween(OneUiDuration.Short, easing = OneUiEasing.Default))
                        scale.animateTo(1f, tween(OneUiDuration.Dialog, easing = OneUiEasing.Default))
                    }
                }
            }
            OneUiNavIconAnimation.RULES_WRITE -> {
                coroutineScope {
                    launch {
                        rotation.animateTo(-14f, tween(OneUiDuration.RecoilPress, easing = OneUiEasing.Default))
                        rotation.animateTo(10f, tween(OneUiDuration.Short, easing = OneUiEasing.Default))
                        rotation.animateTo(-5f, tween(OneUiDuration.RecoilPress, easing = OneUiEasing.Default))
                        rotation.animateTo(0f, tween(OneUiDuration.Short, easing = OneUiEasing.Default))
                    }
                    launch {
                        scale.animateTo(1.14f, tween(OneUiDuration.Short, easing = OneUiEasing.Overshoot))
                        scale.animateTo(1f, tween(OneUiDuration.Dialog, easing = OneUiEasing.Default))
                    }
                }
            }
            OneUiNavIconAnimation.NONE -> Unit
        }
    }

    Icon(
        painter = painter,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(OneUiDimens.IconSize)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                translationX = offsetX.value
                translationY = offsetY.value
                rotationZ = rotation.value
            }
    )
}

@Composable
fun OneUiFloatingBottomBar(
    items: List<OneUiNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    iconOnly: Boolean = false,
    itemWidth: Dp = if (iconOnly) OneUiDimens.BottomNavItemIconOnly else OneUiDimens.BottomNavItemTypical,
) {
    val c = OneUi.colors
    val pad = if (items.size >= 5) 2.dp else OneUiDimens.BottomNavPadding
    val clampedItemWidth = itemWidth.coerceIn(OneUiDimens.BottomNavItemMin, OneUiDimens.BottomNavItemMax)
    val safeIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val capsuleOffsetX by animateDpAsState(
        targetValue = clampedItemWidth * safeIndex,
        animationSpec = tween(OneUiDuration.RecoilRelease, easing = OneUiEasing.Default),
        label = "bottom-nav-capsule-x"
    )
    val pulse = remember { Animatable(0f) }
    var lastSelectedIndex by remember { mutableStateOf(safeIndex) }
    LaunchedEffect(safeIndex) {
        if (safeIndex != lastSelectedIndex) {
            lastSelectedIndex = safeIndex
            pulse.snapTo(1f)
            pulse.animateTo(0f, tween(OneUiDuration.RecoilRelease, easing = OneUiEasing.Default))
        }
    }

    Box(
        modifier
            .widthIn(max = OneUiDimens.BottomNavMaxWidth)
            .height(OneUiDimens.BottomNavHeight)
            .oneUiGlass(hazeState, CircleShape)
            .padding(horizontal = pad),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (items.isNotEmpty()) {
            Box(
                Modifier
                    .offset(x = capsuleOffsetX)
                    .width(clampedItemWidth)
                    .fillMaxHeight()
                    .padding(vertical = OneUiDimens.SelectedInset)
                    .graphicsLayer {
                        val s = 1f - 0.04f * pulse.value
                        scaleX = s
                        scaleY = s
                    }
                    .background(
                        c.selectedCapsule.copy(alpha = c.selectedCapsule.alpha * (1f + 1.2f * pulse.value)),
                        CircleShape
                    )
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            items.forEachIndexed { i, item ->
                val selected = i == safeIndex
                Box(
                    Modifier
                        .width(clampedItemWidth)
                        .height(OneUiDimens.BottomNavHeight)
                        .padding(vertical = OneUiDimens.SelectedInset)
                        .recoilClickable(RecoilKind.Button, CircleShape, role = Role.Tab, hapticOnTap = true) {
                            onSelect(i)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        OneUiAnimatedNavIcon(
                            painter = if (selected) item.selectedIcon else item.icon,
                            contentDescription = if (iconOnly) item.label else null,
                            selected = selected,
                            animation = item.animation,
                            tint = c.onSurface,
                        )
                        if (!iconOnly) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                item.label,
                                style = OneUi.type.navLabel.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = c.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OneUiAdaptiveNavRail(
    items: List<OneUiNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    compactRail: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = OneUi.colors
    val railWidth = if (compactRail) 80.dp else 220.dp
    Column(
        modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            val bg = if (selected) c.selectedCapsule else Color.Transparent
            if (compactRail) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(OneUiShapes.TileSmall)
                        .background(bg)
                        .recoilClickable(RecoilKind.Button, OneUiShapes.TileSmall, role = Role.Tab, hapticOnTap = true) {
                            onSelect(index)
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        OneUiAnimatedNavIcon(
                            painter = if (selected) item.selectedIcon else item.icon,
                            contentDescription = item.label,
                            selected = selected,
                            animation = item.animation,
                            tint = c.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            item.label,
                            style = OneUi.type.navLabel.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = c.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(vertical = 2.dp)
                        .clip(OneUiShapes.TileSmall)
                        .background(bg)
                        .recoilClickable(RecoilKind.Button, OneUiShapes.TileSmall, role = Role.Tab, hapticOnTap = true) {
                            onSelect(index)
                        }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OneUiAnimatedNavIcon(
                        painter = if (selected) item.selectedIcon else item.icon,
                        contentDescription = null,
                        selected = selected,
                        animation = item.animation,
                        tint = c.onSurface,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        item.label,
                        style = OneUi.type.body.copy(
                            fontSize = OneUi.type.listPrimary.fontSize * 0.94f,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = c.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun OneUiTopActionPill(
    actions: List<OneUiAction>,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .height(OneUiDimens.TopPillHeight)
            .oneUiGlass(hazeState, CircleShape)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEach { a ->
            Box(
                Modifier
                    .size(OneUiDimens.ActionSlot)
                    .recoilClickable(
                        RecoilKind.Button,
                        CircleShape,
                        enabled = a.enabled,
                        hapticOnTap = true,
                        onClick = a.onClick
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    a.icon,
                    a.label,
                    tint = OneUi.colors.onSurface.copy(alpha = if (a.enabled) 1f else 0.4f),
                    modifier = Modifier.size(OneUiDimens.IconSize)
                )
            }
        }
    }
}

@Composable
fun OneUiTopBackPill(
    backIcon: Painter,
    contentDescription: String,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    Box(
        modifier
            .size(OneUiDimens.TopPillHeight)
            .oneUiGlass(hazeState, CircleShape)
            .recoilClickable(RecoilKind.Button, CircleShape, hapticOnTap = true, onClick = onBack),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = backIcon,
            contentDescription = contentDescription,
            tint = OneUi.colors.onSurface,
            modifier = Modifier.size(OneUiDimens.IconSize)
        )
    }
}

@Composable
fun OneUiGoToTop(
    visible: Boolean,
    icon: Painter,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        visible,
        modifier,
        enter = fadeIn(tween(OneUiDuration.GoToTop, easing = OneUiEasing.Default)) +
            scaleIn(tween(OneUiDuration.GoToTop, easing = OneUiEasing.Default), 0.8f),
        exit = fadeOut(tween(OneUiDuration.Short)) +
            scaleOut(tween(OneUiDuration.Short), 0.8f),
    ) {
        Box(
            Modifier
                .size(OneUiDimens.GoToTop)
                .oneUiGlass(hazeState, CircleShape)
                .recoilClickable(RecoilKind.Button, CircleShape, hapticOnTap = true, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, "Scroll to top", tint = OneUi.colors.onSurface, modifier = Modifier.size(20.dp))
        }
    }
}
