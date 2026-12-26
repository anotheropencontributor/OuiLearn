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

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.collectLatest

/**
 * Where a typed answer's parts are: the question it answers, the field, and the buttons that end it.
 * A text field only keeps its own line in view, so on a small phone the keyboard would cover the
 * accents and Check.
 */
internal class AnswerInView {
    private var question: LayoutCoordinates? = null
    private var field: LayoutCoordinates? = null
    private var end: LayoutCoordinates? = null
    private val view = BringIntoViewRequester()
    var typing by mutableStateOf(false)
        private set

    fun question(): Modifier = Modifier.onPlaced { question = it }
    fun field(): Modifier = Modifier.bringIntoViewRequester(view).onPlaced { field = it }.onFocusChanged { typing = it.hasFocus }
    fun end(): Modifier = Modifier.onPlaced { end = it }

    /** Scrolls to as much of it as [room] pixels hold: all, the question with the field, or the field with its buttons. */
    suspend fun show(room: Int) {
        val at = field?.takeIf { it.isAttached } ?: return
        fun top(other: LayoutCoordinates) = at.localPositionOf(other, Offset.Zero).y
        val high = at.size.height.toFloat()
        val top = question?.takeIf { it.isAttached }?.let { minOf(top(it), 0f) }
        val bottom = end?.takeIf { it.isAttached }?.let { maxOf(top(it) + it.size.height, high) } ?: high
        val (from, to) = when {
            top != null && bottom - top <= room -> top to bottom
            top != null && high - top <= room -> top to high
            else -> 0f to bottom
        }
        view.bringIntoView(Rect(0f, from, at.size.width.toFloat(), to))
    }
}

/** Shows the answer to the question named by [key] each time the keyboard has opened under it, on a page that is [room] pixels high. */
@Composable
internal fun rememberAnswerInView(key: Any?, room: () -> Int = { 0 }): AnswerInView {
    val answer = remember { AnswerInView() }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(key, answer.typing) {
        if (!answer.typing) return@LaunchedEffect
        snapshotFlow { ime.getBottom(density) to room() }.collectLatest { (keyboard, _) ->
            if (keyboard == 0) return@collectLatest
            // Begins again with every step of the keyboard's way up, so the page moves once, at its end.
            repeat(SETTLED_FRAMES) { withFrameNanos {} }
            answer.show(room())
        }
    }
    return answer
}

private const val SETTLED_FRAMES = 3
