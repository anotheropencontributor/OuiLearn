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

import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.screenSpring

/** Whether this is the part of [SideSteps] on its way out. What it tells the window or the system's bar is over. */
internal val LocalStepLeaves = compositionLocalOf { false }

/**
 * The [step] a page is at, such as its list and what is chosen from it. A later one comes in from the end
 * and an earlier one from the start, as between tabs. [content] draws a step from [now], and the one
 * that leaves keeps what it had: it takes no more presses, and Back is the new one's at once.
 * With a keyboard, Back from a later step finds the button that opened it.
 */
@Composable
internal fun <T> SideSteps(step: Int, now: T, label: String, modifier: Modifier = Modifier, content: @Composable (step: Int, now: T) -> Unit) {
    val speed = LocalAnimationSpeed.current
    val keys = LocalPageKeys.current
    val manager = LocalFocusManager.current
    val focus = remember(manager) { mutableMapOf<Int, KeptFocus>() }
    ChangingContent(step, label, change = { sideStep(targetState > initialState, speed) using windowHeight(speed) }, modifier.fillPage()) { shown ->
        val leaves = shown != step
        val lifecycle = rememberLifecycleOwner(if (leaves) Lifecycle.State.STARTED else Lifecycle.State.RESUMED)
        CompositionLocalProvider(LocalStepLeaves provides leaves, LocalLifecycleOwner provides lifecycle) {
            val kept = focus.getOrPut(shown) { KeptFocus(mutableStateOf(null)) { manager.clearFocus() } }
            Box((if (leaves) NoPresses else Modifier).keepsFocus(kept), propagateMinConstraints = true) { content(shown, heldWhile(leaves, now)) }
            // After the page in its place, so that the focus is kept before a field there takes it.
            DisposableEffect(leaves) {
                if (leaves && shown < step && keys?.byKeys == true) kept.keep()
                onDispose {}
            }
            if (!leaves) FocusComesBack(kept)
        }
    }
}

/** A window is as high as its step. One of another width has that at once, and its step must fit it from the first frame. */
private fun windowHeight(speed: Float) = SizeTransform { from, to -> if (from.width == to.width) screenSpring(speed, IntSize.VisibilityThreshold) else snap() }

private val NoPresses = Modifier
    .onPreviewKeyEvent { it.key == Key.Enter || it.key == Key.NumPadEnter || it.key == Key.Spacebar }
    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } }

/** [now], or while [hold] what it was before: a page on its way out doesn't change with what was chosen on it. */
@Composable
internal fun <T> heldWhile(hold: Boolean, now: T): T {
    val last = remember { mutableListOf(now) }
    if (!hold) last[0] = now
    return last[0]
}
