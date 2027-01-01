package com.appsfolder.livebridge.ui.oneui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.TransformOrigin

object OneUiEasing {
    /** sesl_interpolator_22_25_0_1 — the One UI default. */
    val Default: Easing = CubicBezierEasing(0.22f, 0.25f, 0f, 1f)

    /** interpolator_022_05_0_1 — forward page push. */
    val Push: Easing = CubicBezierEasing(0.22f, 0.5f, 0f, 1f)
    val Decelerate2: Easing = CubicBezierEasing(0.4f, 0.6f, 0f, 1f)

    /** sesl_list_popup_interpolator / dialog exit. */
    val Exit: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
    val SineOut80: Easing = CubicBezierEasing(0.17f, 0.17f, 0.2f, 1f)

    /** sesl_interpolator_33_0_67_1 — symmetric morphs (looping, progress). */
    val SineInOut33: Easing = CubicBezierEasing(0.33f, 0f, 0.67f, 1f)
    val Overshoot: Easing = CubicBezierEasing(0.365f, 0.483f, 0f, 1.215f)
}

object OneUiDuration {
    const val PushEnter = 450
    const val PushExitFade = 150
    const val PopEnter = 400
    const val PopExit = 400
    const val PopupEnter = 350
    const val PopupAlpha = 200
    const val PopupExit = 200
    const val Dialog = 300
    const val DialogAlphaIn = 150
    const val DialogAlphaOut = 100
    const val RecoilPress = 100
    const val RecoilRelease = 350
    const val Short = 150
    const val Default = 220
    const val Switch = 250
    const val GoToTop = 200
    const val ProgressCycle = 720
}

object OneUiNavTransitions {
    val enter: AnimatedContentTransitionScope<*>.() -> EnterTransition = {
        slideInHorizontally(tween(OneUiDuration.PushEnter, easing = OneUiEasing.Push)) { full -> full }
    }
    val exit: AnimatedContentTransitionScope<*>.() -> ExitTransition = {
        slideOutHorizontally(tween(OneUiDuration.PushEnter, easing = OneUiEasing.Push)) { full -> -full / 3 } +
            fadeOut(tween(OneUiDuration.PushExitFade, easing = LinearEasing))
    }
    val popEnter: AnimatedContentTransitionScope<*>.() -> EnterTransition = {
        slideInHorizontally(tween(OneUiDuration.PopEnter, easing = OneUiEasing.Default)) { full -> -full / 3 } +
            fadeIn(tween(OneUiDuration.PushExitFade, easing = LinearEasing))
    }
    val popExit: AnimatedContentTransitionScope<*>.() -> ExitTransition = {
        slideOutHorizontally(tween(OneUiDuration.PopExit, easing = OneUiEasing.Default)) { full -> full }
    }
}

fun oneUiPopupEnter(origin: TransformOrigin = TransformOrigin(1f, 0f)): EnterTransition =
    scaleIn(tween(OneUiDuration.PopupEnter, easing = OneUiEasing.Default), initialScale = 0.8f, transformOrigin = origin) +
        fadeIn(tween(OneUiDuration.PopupAlpha, easing = LinearEasing))

fun oneUiPopupExit(origin: TransformOrigin = TransformOrigin(1f, 0f)): ExitTransition =
    scaleOut(tween(OneUiDuration.PopupExit, easing = OneUiEasing.Exit), targetScale = 0.8f, transformOrigin = origin) +
        fadeOut(tween(OneUiDuration.PopupExit, easing = OneUiEasing.Exit))

enum class OneUiScreenPhase {
    ENTERING,
    SETTLED,
    EXITING
}

/**
 * Tracks whether the enclosing navigation destination is currently sliding in/out or settled.
 * Used to pause expensive real-time glass blur during transitions and defer heavy list work
 * until the enter animation completes.
 */
val LocalOneUiScreenPhase = staticCompositionLocalOf { OneUiScreenPhase.SETTLED }

/**
 * Returns `false` while the One UI push navigation animation is running, latching to `true`
 * once the destination settles so heavy app lists start loading after the slide-in finishes
 * without disappearing during pop-exit.
 */
@Composable
fun rememberAfterPushTransition(): Boolean {
    val phase = LocalOneUiScreenPhase.current
    var settledOnce by remember { mutableStateOf(phase == OneUiScreenPhase.SETTLED) }
    if (!settledOnce && phase == OneUiScreenPhase.SETTLED) {
        settledOnce = true
    }
    return settledOnce
}
