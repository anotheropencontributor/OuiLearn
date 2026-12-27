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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How far the floating tabs reach up from the bottom of a tab's page on a phone, navigation bar
 * included, so the page's last row, its snackbar and its add button can clear them. Zero elsewhere.
 * Pages read it only where they add it, so a sheet opened from a tab doesn't pick it up.
 */
val LocalTabBarClearance = staticCompositionLocalOf { 0.dp }

/**
 * How far, in pixels, the floating tabs have slid down out of the way right now, so something that
 * sits just above them, such as Browse's add button, can follow them down. Read it while drawing.
 */
val LocalTabBarDrop = staticCompositionLocalOf<() -> Float> { { 0f } }

/**
 * When the floating tabs slide away: after a deliberate scroll towards the end of a page, and back
 * on a short scroll up or as the page comes to its end, so the tabs are there when the reading is
 * done. Distances are in pixels, negative towards the end of the page, as in nested scrolling.
 *
 * Where the page says how much of it is left below ([room]), the tabs go only while at least
 * [hideRoom] is, so a page that is barely longer than the screen, such as Today, keeps them instead
 * of losing them and getting them back a moment later. They come back once no more than [endRoom]
 * is left, the space the page keeps at its end for them, so they return while it is still moving
 * and never cover its last line. Without that, they come back when the page can't go further.
 */
class TabBarScroll(
    private val hideAfter: Float,
    private val showAfter: Float,
    private val hideRoom: Float = 0f,
    private val endRoom: Float = 0f,
    private val room: TabScrollRoom? = null,
) : NestedScrollConnection {
    var hidden by mutableStateOf(false)
        private set
    private var run = 0f

    fun scrolled(consumed: Float, leftOver: Float) {
        val left = room?.left()
        when {
            leftOver < 0f -> show()
            consumed < 0f -> {
                run = if (run > 0f) consumed else run + consumed
                when {
                    left != null && left <= endRoom -> show()
                    run <= -hideAfter && (left == null || left >= hideRoom) -> hidden = true
                }
            }
            consumed > 0f -> {
                run = if (run < 0f) consumed else run + consumed
                if (run >= showAfter) hidden = false
            }
        }
    }

    fun show() {
        hidden = false
        run = 0f
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        scrolled(consumed.y, available.y)
        return Offset.Zero
    }
}

/**
 * How much of a tab's page is left to scroll towards its end, in pixels, as the page's scrolling
 * container last said. The container that scrolls the page reports it ([reportTabScrollRoom]); the
 * newest one there is counts, as a page that replaces another adds its own after the old one.
 */
class TabScrollRoom {
    private val sources = mutableListOf<() -> Float?>()

    /** What is left, or null when no page has said. */
    fun left(): Float? = sources.lastOrNull()?.invoke()

    fun add(source: () -> Float?): () -> Unit {
        sources += source
        return { sources -= source }
    }
}

/** Set on a tab's page on a phone, where the floating tabs slide away; null elsewhere. */
val LocalTabScrollRoom = staticCompositionLocalOf<TabScrollRoom?> { null }

/**
 * Tells the floating tabs how much of the page is [left] below, from the container that scrolls a
 * tab's page. Only one that keeps room at its end for the tabs ([clearsTabs]) does: a sheet or a
 * list inside the page doesn't speak for it.
 */
@Composable
fun reportTabScrollRoom(clearsTabs: Boolean, left: () -> Float?) {
    val room = LocalTabScrollRoom.current
    if (!clearsTabs || room == null) return
    val source by rememberUpdatedState(left)
    DisposableEffect(room) {
        val remove = room.add { source() }
        onDispose { remove() }
    }
}

/** Something that sits just above the floating tabs, such as a snackbar, goes down with them as they slide away. */
fun Modifier.followsTabs(): Modifier = composed {
    val drop = LocalTabBarDrop.current
    graphicsLayer { translationY = drop() }
}

/** Space below the end of a tab's page: [base], or the floating tabs' reach where that is more. */
@Composable
fun tabPageBottom(base: Dp): Dp = maxOf(base, LocalTabBarClearance.current)

/** The list of a page that can be a tab's: with the fade and arrow over what is below, clear of the floating tabs. */
@Composable
fun TabPageList(
    state: LazyListState,
    contentPadding: PaddingValues,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyListScope.() -> Unit,
) {
    LazyScrollCueBox(
        state = state,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize(),
        bottomInset = LocalTabBarClearance.current,
    ) {
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}
