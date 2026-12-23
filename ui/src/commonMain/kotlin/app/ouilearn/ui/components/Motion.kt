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

package app.ouilearn.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import app.ouilearn.ui.theme.screenSpring
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Material's emphasized decelerate curve: quick to start, gentle to land. */
val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/**
 * How far a block on a screen has come in, from 0 to 1. Blocks with a higher [index] start a little
 * later, so a screen settles from top to bottom. It plays once per screen: coming back to a tab
 * or turning the phone shows the blocks in place. With animations off it is always 1.
 */
@Composable
fun rememberEntrance(index: Int): State<Float> {
    val animate = LocalAnimations.current
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (animate && !played) 0f else 1f) }
    val settle = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val stagger = animMs(45)
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(stagger.toLong() * index)
            progress.animateTo(1f, settle)
        }
        played = true
    }
    return progress.asState()
}

/**
 * Whether the page has slid in, so that what is further down on a long one can wait until then. On
 * coming back it is true from the start. A window without the focus never says so, hence the limit.
 */
@Composable
fun slidIn(): Boolean {
    var done by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        withTimeoutOrNull(SLIDE_LIMIT_MS) { lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) } }
        done = true
    }
    return done
}

private const val SLIDE_LIMIT_MS = 2_000L

/**
 * Something new arriving in place, such as the next question or the feedback on an answer: from 0
 * to 1 on Material's default spring, once for each [key]. With animations off it is always 1.
 */
@Composable
fun rememberArrival(key: Any? = Unit): State<Float> {
    val animate = LocalAnimations.current
    val progress = remember(key) { Animatable(if (animate) 0f else 1f) }
    val settle = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(key) { if (progress.value < 1f) progress.animateTo(1f, settle) }
    return progress.asState()
}

/**
 * Fades a block in and lifts it into place as [progress] goes from 0 to 1. On a spring it rises a
 * hair past its place and settles back.
 */
fun Modifier.entrance(progress: State<Float>, rise: Dp = 20.dp): Modifier = graphicsLayer {
    val p = progress.value
    alpha = p.coerceIn(0f, 1f)
    translationY = (1f - p) * rise.toPx()
}

/**
 * Goes from 0 to 1 once per screen, for charts that grow into place. Read it while drawing so only
 * the drawing repeats.
 */
@Composable
fun rememberGrowth(durationMs: Int = 600): State<Float> {
    val animate = LocalAnimations.current
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (animate && !played) 0f else 1f) }
    val duration = animMs(durationMs)
    LaunchedEffect(Unit) {
        if (progress.value < 1f) progress.animateTo(1f, tween(duration, easing = EmphasizedDecelerateEasing))
        played = true
    }
    return progress.asState()
}

/** A progress bar's value, moving to [target] on the theme's spring rather than jumping a step. */
@Composable
fun springProgress(target: Float): () -> Float {
    val state = animateFloatAsState(target.coerceIn(0f, 1f), MaterialTheme.motionScheme.defaultSpatialSpec(), label = "progress")
    return { state.value.coerceIn(0f, 1f) }
}

/**
 * A section that opens downwards and folds back up: its height on a critically damped spring, so
 * the rows below never bounce, and its content fading in on the theme's effects spring.
 */
@Composable
fun ColumnScope.Unfold(visible: Boolean, content: @Composable () -> Unit) {
    val animate = LocalAnimations.current
    val speed = LocalAnimationSpeed.current
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        enter = if (animate) fadeIn(motion.defaultEffectsSpec()) + expandVertically(screenSpring(speed, IntSize.VisibilityThreshold)) else EnterTransition.None,
        exit = if (animate) fadeOut(motion.fastEffectsSpec()) + shrinkVertically(screenSpring(speed, IntSize.VisibilityThreshold)) else ExitTransition.None,
    ) { content() }
}
