/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import kotlin.math.roundToInt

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
    val duration = animMs(380)
    val stagger = animMs(45)
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            progress.animateTo(1f, tween(duration, delayMillis = stagger * index, easing = EmphasizedDecelerateEasing))
        }
        played = true
    }
    return progress.asState()
}

/** Fades a block in and lifts it into place as [progress] goes from 0 to 1. */
fun Modifier.entrance(progress: State<Float>, rise: Dp = 20.dp): Modifier = graphicsLayer {
    val p = progress.value
    alpha = p
    translationY = (1f - p) * rise.toPx()
}

/**
 * A number that counts up to [target] the first time it shows, and from the value shown last time
 * after that: coming back from a study session, the counts glide to their new values.
 */
@Composable
fun countUp(target: Int): Int {
    val animate = LocalAnimations.current
    var shown by rememberSaveable { mutableIntStateOf(0) }
    val value = remember { Animatable(if (animate) shown.toFloat() else target.toFloat()) }
    val duration = animMs(600)
    LaunchedEffect(target, animate) {
        if (animate) value.animateTo(target.toFloat(), tween(duration, easing = FastOutSlowInEasing))
        else value.snapTo(target.toFloat())
        shown = target
    }
    return value.value.roundToInt()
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

/** An icon on a tinted disc, used to mark the cards on the Today screen. */
@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    size: Dp = 40.dp,
) {
    Box(modifier.size(size).background(container, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(size * 0.55f))
    }
}
