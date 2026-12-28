package com.appsfolder.livebridge.ui.oneui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.data.InstalledAppInfo
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun OneUiCardGroup(
    modifier: Modifier = Modifier,
    containerColor: Color = OneUi.colors.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(OneUiShapes.Card)
            .background(containerColor),
        content = content
    )
}

/**
 * Virtualized equivalent of [OneUiCardGroup] for long lists inside a [LazyColumn].
 * Only composes visible rows while keeping the exact 26dp One UI grouped-card corners.
 */
inline fun <T> LazyListScope.oneUiCardItems(
    items: List<T>,
    noinline key: ((index: Int, item: T) -> Any)? = null,
    containerColor: Color? = null,
    alpha: Float = 1f,
    crossinline itemContent: @Composable (index: Int, item: T, isLast: Boolean) -> Unit
) {
    val count = items.size
    itemsIndexed(items = items, key = key) { index, item ->
        val bg = containerColor ?: OneUi.colors.surface
        val shape = when {
            count == 1 -> OneUiShapes.Card
            index == 0 -> OneUiShapes.CardTop
            index == count - 1 -> OneUiShapes.CardBottom
            else -> RectangleShape
        }
        Box(
            Modifier
                .fillMaxWidth()
                .then(if (alpha < 1f) Modifier.alpha(alpha) else Modifier)
                .clip(shape)
                .background(bg)
        ) {
            itemContent(index, item, index == count - 1)
        }
    }
}

@Composable
fun OneUiSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = OneUi.type.sectionLabel,
        color = OneUi.colors.onSurfaceVariant,
        modifier = modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp)
    )
}

@Composable
fun OneUiListRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    value: String? = null,
    leadingIcon: Painter? = null,
    leadingCircleColor: Color? = null,
    leadingIconUntinted: Boolean = false,
    leadingSlot: (@Composable () -> Unit)? = null,
    showDivider: Boolean = true,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = OneUi.colors
    val alpha = if (enabled) 1f else 0.4f
    val hasLeading = leadingSlot != null || leadingIcon != null
    val dividerStart = if (hasLeading) 64.dp else 20.dp

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = if (summary != null || value != null) OneUiDimens.ListRowDouble else OneUiDimens.ListRowSingle)
                .then(
                    if (onClick != null) {
                        Modifier.recoilClickable(
                            kind = RecoilKind.List,
                            shape = RectangleShape,
                            enabled = enabled,
                            hapticOnTap = true,
                            onClick = onClick
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingSlot != null) {
                leadingSlot()
                Spacer(Modifier.width(16.dp))
            } else if (leadingIcon != null) {
                when {
                    leadingIconUntinted -> {
                        Icon(
                            painter = leadingIcon,
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    leadingCircleColor != null -> {
                        Box(
                            Modifier
                                .size(28.dp)
                                .background(leadingCircleColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(leadingIcon, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    else -> {
                        Icon(
                            leadingIcon,
                            null,
                            tint = c.onSurface.copy(alpha = alpha),
                            modifier = Modifier.size(OneUiDimens.IconSize)
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = OneUi.type.listPrimary,
                    color = c.onSurface.copy(alpha = alpha)
                )
                if (value != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        value,
                        style = OneUi.type.listSecondary,
                        color = c.accent.copy(alpha = alpha)
                    )
                }
                if (summary != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        summary,
                        style = OneUi.type.listSecondary,
                        color = c.onSurfaceVariant.copy(alpha = alpha)
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }
        if (showDivider) {
            HorizontalDivider(
                Modifier.padding(start = dividerStart, end = 20.dp),
                thickness = 0.5.dp,
                color = c.divider
            )
        }
    }
}

@Composable
fun OneUiSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = OneUi.colors
    val view = LocalView.current
    val hapticsEnabled = LocalOneUiHapticsEnabled.current
    val offTrackColor = if (c.isDark) OneUiGray.G70 else OneUiGray.G40
    val trackColor by animateColorAsState(
        targetValue = if (checked) c.accent else offTrackColor,
        animationSpec = tween(OneUiDuration.Switch, easing = OneUiEasing.Default),
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = tween(OneUiDuration.Switch, easing = OneUiEasing.Default),
        label = "switchThumb"
    )

    Box(
        modifier
            .size(width = 44.dp, height = 24.dp)
            .clip(CircleShape)
            .background(trackColor.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(
                interactionSource = null,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onClick = {
                    val next = !checked
                    OneUiHaptics.toggle(view, hapticsEnabled, next)
                    onCheckedChange(next)
                }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(OneUiGray.G01.copy(alpha = if (enabled) 1f else 0.85f))
        )
    }
}

@Composable
fun OneUiRadioIndicator(selected: Boolean, modifier: Modifier = Modifier) {
    val c = OneUi.colors
    Box(
        modifier
            .size(22.dp)
            .clip(CircleShape)
            .border(
                width = if (selected) 6.dp else 1.8.dp,
                color = if (selected) c.accent else c.onSurfaceTertiary,
                shape = CircleShape
            )
    )
}

@Composable
fun OneUiCheckIndicator(checked: Boolean, modifier: Modifier = Modifier) {
    val c = OneUi.colors
    Box(
        modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (checked) c.accent else Color.Transparent)
            .border(1.8.dp, if (checked) c.accent else c.onSurfaceTertiary, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                painter = painterResource(R.drawable.oui_custom_check),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
fun OneUiSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = OneUi.colors
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        enabled = enabled,
        modifier = modifier,
        colors = SliderDefaults.colors(
            thumbColor = c.accent,
            activeTrackColor = c.accent,
            inactiveTrackColor = c.surfaceContainerHigh,
            disabledThumbColor = c.onSurfaceTertiary,
            disabledActiveTrackColor = c.onSurfaceTertiary,
            disabledInactiveTrackColor = c.surfaceContainer
        )
    )
}

@Composable
fun OneUiCapsuleButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentFilled: Boolean = false,
    onClick: () -> Unit
) {
    val c = OneUi.colors
    val bg = if (accentFilled) c.accent else c.surfaceContainer
    val fg = if (accentFilled) OneUiGray.G01 else c.onSurface
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(bg.copy(alpha = if (enabled) 1f else 0.4f))
            .recoilClickable(RecoilKind.Button, CircleShape, enabled = enabled, hapticOnTap = true, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = OneUi.type.button,
            color = fg.copy(alpha = if (enabled) 1f else 0.5f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OneUiTextButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(CircleShape)
            .recoilClickable(RecoilKind.Button, CircleShape, hapticOnTap = true, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(text, style = OneUi.type.button, color = OneUi.colors.accent)
    }
}

@Composable
fun OneUiStatTile(
    caption: String,
    valueText: String,
    icon: Painter,
    status: String? = null,
    isWarning: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = OneUi.colors
    val bg = if (isWarning) c.warningSurface else c.surface
    val statusColor = if (isWarning) c.warning else c.onSurfaceVariant
    Column(
        modifier
            .clip(OneUiShapes.Card)
            .background(bg)
            .recoilClickable(RecoilKind.Card, OneUiShapes.Card, hapticOnTap = true, onClick = onClick)
            .padding(14.dp),
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = if (isWarning) c.warning else c.onSurface,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = valueText,
            style = OneUi.type.button,
            color = c.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = status ?: caption,
            style = OneUi.type.caption,
            color = statusColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OneUiExpandableSearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    expanded: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    placeholder: String,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val c = OneUi.colors
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(expanded) {
        if (expanded) {
            delay(150)
            runCatching { focusRequester.requestFocus() }
        }
    }

    if (!expanded) {
        Row(
            modifier
                .fillMaxWidth(OneUiDimens.InputPillWidthFraction)
                .height(OneUiDimens.InputPillHeight)
                .oneUiGlass(hazeState, CircleShape)
                .recoilClickable(RecoilKind.Button, CircleShape, hapticOnTap = true, onClick = onOpen)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.oui_custom_search),
                contentDescription = null,
                tint = c.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                placeholder,
                style = OneUi.type.body,
                color = c.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        Row(
            modifier
                .fillMaxWidth()
                .padding(horizontal = OneUiDimens.PageMargin)
                .height(OneUiDimens.InputPillHeight)
                .oneUiGlass(hazeState, CircleShape)
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.oui_custom_search),
                contentDescription = null,
                tint = c.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(placeholder, style = OneUi.type.body, color = c.onSurfaceVariant)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = OneUi.type.body.copy(color = c.onSurface),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }
            Box(
                Modifier
                    .size(36.dp)
                    .recoilClickable(RecoilKind.Button, CircleShape, hapticOnTap = true, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.oui_fab_sys_close),
                    contentDescription = "Clear search",
                    tint = c.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private object AppIconCache {
    private val cache = LruCache<String, ImageBitmap>(256)

    fun get(packageName: String): ImageBitmap? = synchronized(cache) {
        cache.get(packageName)
    }

    suspend fun load(context: Context, packageName: String): ImageBitmap? {
        get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            get(packageName)?.let { return@withContext it }
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                com.appsfolder.livebridge.liveupdate.AppIconCropPolicy
                    .renderFullSizeIcon(drawable, targetSize = 96)
                    .asImageBitmap()
            }.getOrNull()?.also { decoded ->
                synchronized(cache) {
                    cache.put(packageName, decoded)
                }
            }
        }
    }
}

@Composable
fun OneUiAppAvatar(
    app: InstalledAppInfo?,
    fallbackLabel: String,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
    packageName: String? = app?.packageName
) {
    val c = OneUi.colors
    val resolvedPkg = packageName?.takeIf { it.isNotBlank() }
    val preloaded = app?.iconBitmap ?: resolvedPkg?.let { AppIconCache.get(it) }
    val bitmap: ImageBitmap? = if (preloaded != null || resolvedPkg == null) {
        preloaded
    } else {
        val context = LocalContext.current
        val loaded by produceState<ImageBitmap?>(initialValue = null, key1 = resolvedPkg) {
            value = AppIconCache.load(context.applicationContext, resolvedPkg)
        }
        loaded
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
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
                .background(c.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = fallbackLabel.trim().take(1).uppercase().ifEmpty { "?" },
                style = OneUi.type.button,
                color = c.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OneUiBottomSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = OneUi.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = c.surface,
        contentColor = c.onSurface,
        scrimColor = Color.Black.copy(alpha = 0.42f),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(c.onSurfaceTertiary.copy(alpha = 0.5f))
            )
        }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 22.dp),
            content = content
        )
    }
}

@Composable
fun OneUiToastHost(
    message: String?,
    modifier: Modifier = Modifier
) {
    val c = OneUi.colors
    AnimatedVisibility(
        visible = message != null,
        modifier = modifier,
        enter = fadeIn(tween(OneUiDuration.Short, easing = OneUiEasing.Default)) +
            scaleIn(tween(OneUiDuration.Default, easing = OneUiEasing.Default), initialScale = 0.9f),
        exit = fadeOut(tween(OneUiDuration.Short, easing = OneUiEasing.Exit)) +
            scaleOut(tween(OneUiDuration.Short, easing = OneUiEasing.Exit), targetScale = 0.9f),
    ) {
        Box(
            Modifier
                .padding(horizontal = 24.dp)
                .clip(CircleShape)
                .background(c.toast)
                .padding(horizontal = 18.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = message.orEmpty(),
                style = OneUi.type.body,
                color = c.onToast,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Samsung One UI 4-dot circular indeterminate loading indicator (`sesl_progress_circle`).
 * Four alternating blue & green dots rotate smoothly clockwise while breathing inward and outward
 * using Samsung's symmetric `SineInOut33` progress easing. Reads animation phase inside `Canvas`
 * so frames only invalidate draw without triggering recomposition.
 */
@Composable
fun OneUiLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    primaryColor: Color = OneUi.colors.accent,
    secondaryColor: Color = OneUiLightColors.positive
) {
    val infinite = rememberInfiniteTransition(label = "oneUiLoading")
    val phase = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = OneUiDuration.ProgressCycle,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "oneUiLoadingPhase"
    )

    Canvas(modifier = modifier.size(size)) {
        val t = phase.value
        val minDim = this.size.minDimension
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f

        // Opposite dots share colour, so a 180-degree half-turn loops seamlessly with continuous velocity.
        val eased = OneUiEasing.SineInOut33.transform(t)
        val rotationDeg = 45f + (0.22f * t + 0.78f * eased) * 180f

        // Smooth C-infinity inward tuck peaking at mid-turn (t = 0.5) where angular velocity peaks.
        val tuck = 0.5f * (1f - cos(t * 2.0 * PI).toFloat())
        val outerOrbit = minDim * 0.34f
        val innerOrbit = minDim * 0.215f
        val orbitRadius = outerOrbit - (outerOrbit - innerOrbit) * tuck
        val dotRadius = minDim * 0.138f * (1f - 0.06f * tuck)

        for (i in 0 until 4) {
            val angleRad = (rotationDeg + i * 90f) * (PI / 180.0)
            val dx = cx + orbitRadius * cos(angleRad).toFloat()
            val dy = cy + orbitRadius * sin(angleRad).toFloat()
            drawCircle(
                color = if (i % 2 == 0) primaryColor else secondaryColor,
                radius = dotRadius,
                center = Offset(dx, dy)
            )
        }
    }
}

/**
 * Samsung One UI 6dp rounded linear progress bar (determinate or indeterminate).
 * Matches One UI usage/download bars without Material 3's stop-indicator dot or track gap.
 */
@Composable
fun OneUiLinearProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
    color: Color = OneUi.colors.accent,
    trackColor: Color = OneUi.colors.surfaceContainer
) {
    val isDeterminate = progress != null && progress > 0f
    if (isDeterminate) {
        val animatedProgress by animateFloatAsState(
            targetValue = progress!!.coerceIn(0f, 1f),
            animationSpec = tween(OneUiDuration.Short, easing = OneUiEasing.Default),
            label = "oneUiLinearProgress"
        )
        Canvas(
            modifier = modifier
                .height(6.dp)
                .clip(CircleShape)
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(color = trackColor, cornerRadius = radius)
            val fillWidth = (size.width * animatedProgress).coerceAtLeast(size.height)
            drawRoundRect(
                color = color,
                size = Size(fillWidth.coerceAtMost(size.width), size.height),
                cornerRadius = radius
            )
        }
    } else {
        val infinite = rememberInfiniteTransition(label = "oneUiLinearIndeterminate")
        val phase = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = OneUiDuration.ProgressCycle,
                    easing = OneUiEasing.SineInOut33
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "oneUiLinearPhase"
        )
        Canvas(
            modifier = modifier
                .height(6.dp)
                .clip(CircleShape)
        ) {
            val t = phase.value
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(color = trackColor, cornerRadius = radius)
            val barWidth = size.width * 0.38f
            val startX = -barWidth + (size.width + barWidth) * t
            drawRoundRect(
                color = color,
                topLeft = Offset(startX, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = radius
            )
        }
    }
}
