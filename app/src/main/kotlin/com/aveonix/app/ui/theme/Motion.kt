package com.aveonix.app.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The only three springs in the app. Starting values from the product design,
 * to be tuned on a real phone.
 */
object Motion {
    /** Taps and selection. */
    fun <T> quick(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 1400f)

    /** Opening and previews. */
    fun <T> smooth(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.9f, stiffness = 500f)

    /** Carry, drop and restore. */
    fun <T> playful(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.65f, stiffness = 350f)

    /** The short fade used instead of movement. */
    fun <T> fade(): FiniteAnimationSpec<T> = tween(durationMillis = 120)
}

val LocalReducedMotion = staticCompositionLocalOf { false }
