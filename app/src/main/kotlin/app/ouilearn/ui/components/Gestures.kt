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

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.LocalSwipeGestures
import kotlin.math.abs

/**
 * A sideways swipe, named by where it leads. [Next] is a swipe towards the start of the line
 * (right to left in English and French), like turning a page; [Previous] goes the other way.
 */
enum class Swipe { Next, Previous }

/** How far a swipe has to travel, or how far and how fast for a flick. */
private val SWIPE_DISTANCE = 72.dp
private val FLICK_DISTANCE = 24.dp
private val FLICK_SPEED = 500.dp // per second

/**
 * Calls [onSwipe] after a sideways swipe, when the finger lifts. Anything inside that moves
 * sideways itself, such as a row of chips or a slider, keeps its own swipes, and a mostly
 * up-and-down movement is always left to scrolling. [accepts] says which swipes this level
 * handles: an inner set of tabs takes swipes until its last tab and leaves the next one to the
 * screen around it. Nothing happens when swipe gestures are off in Settings, and TalkBack's own
 * gestures are never affected.
 */
fun Modifier.sideSwipe(accepts: (Swipe) -> Boolean = { true }, onSwipe: (Swipe) -> Unit): Modifier = composed {
    val enabled = LocalSwipeGestures.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val accept by rememberUpdatedState(accepts)
    val swipe by rememberUpdatedState(onSwipe)
    if (!enabled) Modifier else Modifier.pointerInput(rtl) { detectSideSwipe(rtl, { accept(it) }, { swipe(it) }) }
}

private val EDGE_EXCLUSION = 24.dp

private suspend fun PointerInputScope.detectSideSwipe(rtl: Boolean, accepts: (Swipe) -> Boolean, onSwipe: (Swipe) -> Unit) {
    val slop = viewConfiguration.touchSlop
    val edge = EDGE_EXCLUSION.toPx()
    val distance = SWIPE_DISTANCE.toPx()
    val flickDistance = FLICK_DISTANCE.toPx()
    val flickSpeed = FLICK_SPEED.toPx()
    awaitEachGesture {
        // A button or a word underneath takes the touch first; it lets go once this becomes a swipe.
        val down = awaitFirstDown(requireUnconsumed = false)
        // Leave the screen edges to Android's system back gesture so sideSwipe never fights it.
        if (down.position.x < edge || down.position.x > size.width - edge) return@awaitEachGesture
        val tracker = VelocityTracker()
        tracker.addPointerInputChange(down)
        var dx = 0f
        var dy = 0f
        var way: Swipe? = null
        var horizontal = false
        while (true) {
            // Before locking, listen on Main so horizontal children (LazyRow, Slider) win first.
            // Once locked as a horizontal swipe, consume on Initial so buttons and verticalScroll stand down.
            val pass = if (horizontal) androidx.compose.ui.input.pointer.PointerEventPass.Initial else androidx.compose.ui.input.pointer.PointerEventPass.Main
            val event = awaitPointerEvent(pass)
            // A second finger means a pinch or a zoom, not a swipe.
            if (event.changes.size > 1) return@awaitEachGesture
            val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            // Something inside, such as a sideways list, a slider or text selection, took it.
            if (!horizontal && change.isConsumed) return@awaitEachGesture
            if (!change.pressed) {
                if (!horizontal) return@awaitEachGesture
                change.consume()
                val decided = way ?: return@awaitEachGesture
                tracker.addPointerInputChange(change)
                val speed = tracker.calculateVelocity().x
                val towards = if ((decided == Swipe.Next) != rtl) -1f else 1f
                val travelled = dx * towards
                val flicked = travelled >= flickDistance && speed * towards >= flickSpeed
                if (travelled >= distance || flicked) {
                    onSwipe(decided)
                }
                return@awaitEachGesture
            }
            val delta = change.positionChange()
            dx += delta.x
            dy += delta.y
            tracker.addPointerInputChange(change)
            if (!horizontal) {
                val moved = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                if (moved > slop) {
                    // Up and down, or too slanted: leave it to vertical scrolling.
                    if (abs(dx) < abs(dy) * 1.4f) return@awaitEachGesture
                    val leftwards = dx < 0
                    val candidate = if (leftwards != rtl) Swipe.Next else Swipe.Previous
                    if (!accepts(candidate)) return@awaitEachGesture
                    horizontal = true
                    way = candidate
                }
            }
            // Once locked horizontally for an accepted swipe, consume so buttons and verticalScroll stand down.
            if (horizontal) change.consume()
        }
    }
}

/**
 * Material's shared-axis motion along the line, for moving between pages that sit side by side,
 * such as tabs, setup steps or the pages of the tour. The new page comes in from the side it lies
 * on while the old one fades out the other way.
 */
fun sideStepIn(forward: Boolean, ms: Int): EnterTransition =
    slideInHorizontally(tween(ms, easing = EmphasizedDecelerateEasing)) { (if (forward) it else -it) / 10 } +
        fadeIn(tween(ms - ms / 3, delayMillis = ms / 3))

fun sideStepOut(forward: Boolean, ms: Int): ExitTransition =
    slideOutHorizontally(tween(ms, easing = EmphasizedDecelerateEasing)) { (if (forward) -it else it) / 10 } +
        fadeOut(tween(ms / 3))

fun sideStep(forward: Boolean, ms: Int): ContentTransform = sideStepIn(forward, ms) togetherWith sideStepOut(forward, ms)
