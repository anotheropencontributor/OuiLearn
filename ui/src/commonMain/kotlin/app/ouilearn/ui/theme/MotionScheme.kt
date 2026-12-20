/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
 *
 * Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
 * the GPL allows.
 */

package app.ouilearn.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme

/**
 * Material's expressive springs, following the app's Animations switch and Animation speed. Off,
 * every spec is a snap, so Material's own switches, sheets and indicators stop moving too. At another
 * speed, stiffness is divided by the speed squared, as in [animSpring].
 */
fun ouiLearnMotionScheme(animations: Boolean, speed: Float, base: MotionScheme = MotionScheme.expressive()): MotionScheme = when {
    !animations -> NoMotion
    speed == 1f -> base
    else -> SlowedMotion(base, speed)
}

/** [this] spec played [speed] times as long: a spring's stiffness or a tween's timings. */
fun <T> FiniteAnimationSpec<T>.slowedBy(speed: Float): FiniteAnimationSpec<T> {
    val f = speed.coerceAtLeast(0.1f)
    return when (this) {
        is SpringSpec -> spring(dampingRatio, stiffness / (f * f), visibilityThreshold)
        is TweenSpec -> tween((durationMillis * f).toInt(), (delay * f).toInt(), easing)
        else -> this
    }
}

/** Stiffness of Material's expressive default spatial spring, shared by every screen-level move. */
private const val SCREEN_STIFFNESS = 380f

/**
 * The spring for a whole screen or panel moving: as quick as Material's default spatial spring but
 * critically damped, since a page that overshoots shows a gap at its edge.
 */
fun <T> screenSpring(speed: Float, visibilityThreshold: T? = null): SpringSpec<T> {
    val f = speed.coerceAtLeast(0.1f)
    return spring(dampingRatio = 1f, stiffness = SCREEN_STIFFNESS / (f * f), visibilityThreshold = visibilityThreshold)
}

/**
 * Material's expressive spring for fading, [fast] for something leaving, played at [speed] like
 * [screenSpring]. Usable where no composition is at hand, such as a navigation transition.
 */
fun <T> effectsSpring(speed: Float, fast: Boolean = false): SpringSpec<T> {
    val f = speed.coerceAtLeast(0.1f)
    return spring(dampingRatio = 1f, stiffness = (if (fast) FAST_EFFECTS_STIFFNESS else EFFECTS_STIFFNESS) / (f * f))
}

/** Stiffness of Material's expressive default and fast effects springs, which fade without overshoot. */
private const val EFFECTS_STIFFNESS = 1600f
private const val FAST_EFFECTS_STIFFNESS = 3800f

private object NoMotion : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = snap()
}

private class SlowedMotion(private val base: MotionScheme, private val speed: Float) : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = base.defaultSpatialSpec<T>().slowedBy(speed)
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = base.fastSpatialSpec<T>().slowedBy(speed)
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = base.slowSpatialSpec<T>().slowedBy(speed)
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = base.defaultEffectsSpec<T>().slowedBy(speed)
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = base.fastEffectsSpec<T>().slowedBy(speed)
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = base.slowEffectsSpec<T>().slowedBy(speed)
}
