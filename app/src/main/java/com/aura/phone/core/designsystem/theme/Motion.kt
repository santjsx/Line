package com.aura.phone.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Restrained motion timings and easing specs aligned with Vice City — Signature Edition.
 * No bouncy overshoot or distracting ambient loops.
 */
object AuraMotion {
    const val PRESS_MS = 85
    const val MICRO_STATE_MS = 150
    const val NAVIGATION_MS = 210
    const val SHEET_MS = 280
    const val SCREEN_MS = 280
    const val EXPAND_MS = 250
    const val COLLAPSE_MS = 200
    const val FADE_IN_MS = 160
    const val FADE_OUT_MS = 130

    val DecelerateEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    fun <T> expandTween(reducedMotion: Boolean): TweenSpec<T> = tween(
        durationMillis = if (reducedMotion) 1 else EXPAND_MS,
        easing = DecelerateEasing
    )

    fun <T> collapseTween(reducedMotion: Boolean): TweenSpec<T> = tween(
        durationMillis = if (reducedMotion) 1 else COLLAPSE_MS,
        easing = FastOutSlowInEasing
    )

    fun <T> pressTween(reducedMotion: Boolean): TweenSpec<T> = tween(
        durationMillis = if (reducedMotion) 1 else PRESS_MS,
        easing = FastOutSlowInEasing
    )

    fun <T> microTween(reducedMotion: Boolean): TweenSpec<T> = tween(
        durationMillis = if (reducedMotion) 1 else MICRO_STATE_MS,
        easing = FastOutSlowInEasing
    )

    fun <T> navTween(reducedMotion: Boolean): TweenSpec<T> = tween(
        durationMillis = if (reducedMotion) 1 else NAVIGATION_MS,
        easing = FastOutSlowInEasing
    )

    fun <T> crispSpring() = spring<T>(
        dampingRatio = 0.88f,
        stiffness = Spring.StiffnessMedium
    )
}
