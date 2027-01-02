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

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.ouilearn.ui.theme.effectsSpring
import app.ouilearn.ui.theme.screenSpring
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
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
 * up-and-down movement is always left to scrolling. A mouse never swipes. [accepts] says which swipes this level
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
        // A mouse drags to select text. Windows' touchscreens reach the app as a mouse too.
        if (down.type == PointerType.Mouse) return@awaitEachGesture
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
 * on, on the same critically damped spring as a screen, while the old one fades out the other way.
 * Springs pick up from wherever a page is, so a quick second swipe never jolts.
 */
fun sideStepIn(forward: Boolean, speed: Float): EnterTransition =
    slideInHorizontally(screenSpring(speed, IntOffset.VisibilityThreshold)) { (if (forward) it else -it) / 10 } +
        fadeIn(effectsSpring(speed))

fun sideStepOut(forward: Boolean, speed: Float): ExitTransition =
    slideOutHorizontally(screenSpring(speed, IntOffset.VisibilityThreshold)) { (if (forward) -it else it) / 10 } +
        fadeOut(effectsSpring(speed, fast = true))

/** Where the two differ in size, as the cards of the tour do, that changes along with them. */
fun sideStep(forward: Boolean, speed: Float): ContentTransform =
    ContentTransform(sideStepIn(forward, speed), sideStepOut(forward, speed), sizeTransform = SizeTransform { _, _ -> screenSpring(speed, IntSize.VisibilityThreshold) })

/** Each time two fingers are this much further apart, or closer, the text is one size bigger or smaller. */
private const val PINCH_RATIO = 1.1f

/**
 * On a touch screen, two fingers moving apart or together change the app's text size: [onSteps]
 * is called with the sizes to go up, or down below zero, while they move. Two fingers that scroll
 * together stay the same distance apart and scroll as before. Once it is a pinch, nothing under
 * the fingers scrolls or takes a tap until they lift.
 */
fun Modifier.pinchTextSize(enabled: Boolean, onSteps: (Int) -> Unit): Modifier = composed {
    val steps by rememberUpdatedState(onSteps)
    if (!enabled) Modifier else Modifier.pointerInput(Unit) { detectPinch { steps(it) } }
}

private suspend fun PointerInputScope.detectPinch(onSteps: (Int) -> Unit) {
    // Twice the slop of a drag, since each of the two fingers has its own.
    val pinch = PinchSteps(viewConfiguration.touchSlop * 2)
    awaitEachGesture {
        // Before the page, which would start to scroll or select with the same fingers.
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        pinch.rest()
        var pinching = false
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val down = event.changes.filter { it.pressed }
            if (down.size == 2 && down.all { it.type == PointerType.Touch }) {
                val steps = pinch.steps((down[0].position - down[1].position).getDistance())
                if (steps != 0) {
                    pinching = true
                    onSteps(steps)
                }
            } else {
                pinch.rest()
            }
            if (pinching) event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
    }
}

/**
 * Turns the distance between two fingers into steps of text size: one for each [PINCH_RATIO] it
 * grows or shrinks by, and never for less than [slop] pixels, so fingers that only tremble or
 * scroll side by side change nothing. A Mac's trackpad, which reports a pinch as a change of
 * scale, counts with the same ratio, so a pinch takes as many sizes on a Mac as on a tablet.
 */
class PinchSteps(private val slop: Float) {
    private var from = 0f

    /** The fingers lifted, or their number changed: the next distance is where a pinch starts. */
    fun rest() {
        from = 0f
    }

    /** The steps to take now that the fingers are [span] pixels apart. */
    fun steps(span: Float): Int {
        if (from <= 0f) {
            from = span
            return 0
        }
        var steps = 0
        while (span >= from * PINCH_RATIO && span - from >= slop) {
            from *= PINCH_RATIO
            steps++
        }
        while (span <= from / PINCH_RATIO && from - span >= slop) {
            from /= PINCH_RATIO
            steps--
        }
        return steps
    }
}

/**
 * With a mouse or a trackpad on an Android device, Ctrl and scrolling changes the text's size, as in a
 * browser, and so does a pinch on the trackpad, which Android 14 tells apart from two fingers on the
 * screen. The page under the pointer stays where it is.
 */
internal fun Modifier.wheelTextSize(enabled: Boolean, onSteps: (Int) -> Unit): Modifier = composed {
    val steps by rememberUpdatedState(onSteps)
    if (!enabled) Modifier else Modifier.pointerInput(Unit) { detectWheelZoom { steps(it) } }
}

private suspend fun PointerInputScope.detectWheelZoom(onSteps: (Int) -> Unit) {
    val wheel = ScrollZoom()
    val pinch = PinchSteps(slop = 0f)
    var scale = 1f
    awaitPointerEventScope {
        while (true) {
            // Before the page under the pointer scrolls with it.
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull() ?: continue
            val steps = when (event.type) {
                PointerEventType.Scroll -> {
                    if (!event.keyboardModifiers.isCtrlPressed) continue
                    wheel.steps(change.scrollDelta.y, change.uptimeMillis)
                }
                PointerEventType.ScaleStart, PointerEventType.ScaleChange, PointerEventType.ScaleEnd -> {
                    if (event.type == PointerEventType.ScaleStart) {
                        pinch.rest()
                        scale = 1f
                        pinch.steps(scale)
                    }
                    change.historical.forEach { scale *= it.scaleFactor }
                    scale *= change.scaleFactor
                    pinch.steps(scale)
                }
                else -> continue
            }
            event.changes.forEach { it.consume() }
            if (steps != 0) onSteps(steps)
        }
    }
}

/**
 * Turns scrolling into steps of text size: one for each notch of a wheel. A touchpad sends many
 * small moves, which add up to a notch; a pause or a turn the other way starts the count again, so
 * what was left of one gesture doesn't tip the next.
 */
class ScrollZoom {
    private var sum = 0f
    private var last = 0L

    /** The steps to take for a scroll of [delta] notches at [time] in milliseconds: scrolling up makes the text bigger. */
    fun steps(delta: Float, time: Long): Int {
        if (time - last > PAUSE_MS || delta * sum < 0f) sum = 0f
        last = time
        sum += delta
        val whole = sum.toInt()
        sum -= whole
        return -whole
    }

    private companion object {
        const val PAUSE_MS = 400L
    }
}
