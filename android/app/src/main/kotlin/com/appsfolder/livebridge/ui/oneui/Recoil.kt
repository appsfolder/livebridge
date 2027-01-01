package com.appsfolder.livebridge.ui.oneui

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.launch

enum class RecoilKind(val scale: Float) {
    Button(0.96f),
    Card(0.98f),
    List(0.99f)
}

object OneUiHaptics {
    fun selection(view: View, enabled: Boolean) {
        if (enabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun toggle(view: View, enabled: Boolean, on: Boolean) {
        if (!enabled) return
        val constant = if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
        view.performHapticFeedback(constant)
    }

    fun confirm(view: View, enabled: Boolean) {
        if (enabled) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    fun reject(view: View, enabled: Boolean) {
        if (enabled) view.performHapticFeedback(HapticFeedbackConstants.REJECT)
    }
}

fun Modifier.recoilClickable(
    kind: RecoilKind = RecoilKind.Button,
    shape: Shape,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    hapticOnTap: Boolean = false,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val scale = remember { Animatable(1f) }
    val overlay = remember { Animatable(0f) }
    val pressedColor = OneUi.colors.pressed
    val view = LocalView.current
    val hapticsEnabled = LocalOneUiHapticsEnabled.current

    LaunchedEffect(interaction) {
        interaction.interactions.collect { i ->
            when (i) {
                is PressInteraction.Press -> {
                    launch { scale.animateTo(kind.scale, tween(OneUiDuration.RecoilPress, easing = LinearEasing)) }
                    launch { overlay.animateTo(1f, tween(OneUiDuration.RecoilPress, easing = LinearEasing)) }
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    launch { scale.animateTo(1f, tween(OneUiDuration.RecoilRelease, easing = OneUiEasing.Default)) }
                    launch { overlay.animateTo(0f, tween(OneUiDuration.RecoilRelease, easing = OneUiEasing.Default)) }
                }
            }
        }
    }

    this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .drawWithContent {
            drawContent()
            if (overlay.value > 0f) {
                val outline = shape.createOutline(size, layoutDirection, this)
                drawOutline(outline, pressedColor.copy(alpha = pressedColor.alpha * overlay.value))
            }
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = {
                if (hapticOnTap) {
                    OneUiHaptics.selection(view, hapticsEnabled)
                }
                onClick()
            }
        )
}
