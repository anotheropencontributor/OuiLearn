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

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The longest a system waits before a held key repeats, and a little more. */
private val LONGEST_REPEAT = 1200.milliseconds

/** Where Page Up, Page Down, Home and End take a page. */
enum class PageMove { Down, Up, Top, End }

/** The move [event] asks for, if it is one of the page keys. */
fun pageMove(event: KeyEvent): PageMove? = AppShortcuts.match(event, PAGE_MOVES.keys)?.let(PAGE_MOVES::get)

private val PAGE_MOVES = mapOf(
    ShortcutAction.ScreenDown to PageMove.Down,
    ShortcutAction.ScreenUp to PageMove.Up,
    ShortcutAction.ToTop to PageMove.Top,
    ShortcutAction.ToEnd to PageMove.End,
)

/**
 * A screen less a little, so the last lines of one screen are still in view at the top of the next,
 * as in a web browser. The fades at the top and bottom of a list cover less than what is kept.
 */
private const val SCREEN_STEP = 0.875f

/** A list that the page keys can scroll, with the ways to reach its two ends. */
internal class PageKeyArea(
    internal val state: ScrollableState,
    private val viewport: () -> Int,
    private val toEdge: suspend (end: Boolean, animate: Boolean) -> Unit,
) {
    internal var at: LayoutCoordinates? = null

    /** Whether something inside the list has the keyboard focus. */
    internal var focused = false

    /** How much of a screen step an earlier press still had to go when a new press cut it short. */
    private var left = 0f
    private var job: Job? = null

    internal val canScroll: Boolean get() = state.canScrollForward || state.canScrollBackward

    /**
     * Moves the list. Presses that come faster than the list moves add up, so holding Page Down
     * goes a screen per press rather than a part of one.
     */
    fun move(move: PageMove, scope: CoroutineScope, animate: Boolean) {
        val carried = if (job?.isActive == true) left else 0f
        job?.cancel()
        left = 0f
        job = scope.launch {
            when (move) {
                PageMove.Down, PageMove.Up -> {
                    val screen = viewport()
                    if (screen <= 0) return@launch
                    val step = screen * SCREEN_STEP * (if (move == PageMove.Down) 1f else -1f)
                    stepBy(carried + step, animate)
                }
                PageMove.Top -> toEdge(false, animate)
                PageMove.End -> toEdge(true, animate)
            }
        }
    }

    private suspend fun stepBy(distance: Float, animate: Boolean) {
        if (!animate) {
            state.scrollBy(distance)
            return
        }
        left = distance
        state.scroll {
            var gone = 0f
            AnimationState(0f).animateTo(distance, spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.5f)) {
                val delta = value - gone
                val used = scrollBy(delta)
                gone = value
                left = distance - value
                // The list came to its end, so there is nothing left to go to.
                if (abs(delta - used) > 0.5f) {
                    left = 0f
                    cancelAnimation()
                }
            }
        }
        left = 0f
    }
}

/**
 * The lists on screen that Page Up, Page Down, Home and End scroll. The app's root gets the keys
 * that nothing with the focus used, and moves one list, as a desktop browser does: the one the
 * keyboard focus went into or the last click or tap landed in, whichever came later, else the
 * largest in view. So a page with a side panel scrolls its text until the panel is clicked. Lists
 * inside each other go by the innermost. Lists in dialogs and sheets are left out.
 */
class PageKeys {
    private val areas = mutableListOf<PageKeyArea>()
    private var root: LayoutCoordinates? = null
    private var chosen: PageKeyArea? = null

    /**
     * What the app's root does with a key. A list with the focus inside it would scroll a whole
     * screen on Page Up and Page Down by itself, so it hands those keys here first, and a screen
     * such as Reading still gets its say.
     */
    var dispatch: (KeyEvent) -> Boolean = { false }

    /** Whether a key was pressed last, and not the mouse or the screen. Only then is the focus worth moving. */
    var byKeys by mutableStateOf(false)
        private set

    /** Whether nothing on the page has the focus, so that the app's root holds it. */
    var idle = false
        internal set

    /** Whether the last key pressed was Tab. */
    internal var tabbed = false
        private set

    /**
     * Whether Back or Esc is down. Android first tries to move the focus out of what has it, and would
     * take the app's root for a place to go: the press was spent on that, and only the next one went back.
     */
    internal var leaves = false

    /** Goes up with every press, so that what waits a moment can tell whether the learner went on meanwhile. */
    internal var presses = 0
        private set

    /**
     * Whether the last key is Enter or Space, still held down. The press that checks an answer must not
     * go on to the next question as well. A release can be missed, when the window loses the keyboard,
     * so a press after a pause is a new one.
     */
    internal var repeats = false
        private set
    private var held: Key? = null
    private var heldAt = TimeSource.Monotonic.markNow()

    /** Notes each key before anything uses it. */
    val watch: Modifier = Modifier.onPreviewKeyEvent { event ->
        if (event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Spacebar) {
            val down = event.type == KeyEventType.KeyDown
            repeats = down && event.key == held && heldAt.elapsedNow() < LONGEST_REPEAT
            held = event.key.takeIf { down }
            heldAt = TimeSource.Monotonic.markNow()
        } else {
            repeats = false
        }
        leaves = event.type == KeyEventType.KeyDown && (event.key == Key.Back || event.key == Key.Escape)
        if (event.type == KeyEventType.KeyDown) {
            presses++
            tabbed = event.key == Key.Tab
            if (event.isFromKeyboard()) byKeys = true
        }
        false
    }

    internal fun add(area: PageKeyArea) { areas.add(area) }

    internal fun remove(area: PageKeyArea) {
        areas.remove(area)
        if (chosen === area) chosen = null
    }

    internal fun focusChanged(area: PageKeyArea, focused: Boolean) {
        if (area.focused == focused) return
        area.focused = focused
        if (focused) chosen = area else if (chosen === area) chosen = null
    }

    /** Notes the list each press lands in, without taking any of the root's pointer events. */
    val modifier: Modifier = Modifier
        .onGloballyPositioned { root = it }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type != PointerEventType.Press) continue
                    byKeys = false
                    presses++
                    val at = event.changes.firstOrNull()?.position ?: continue
                    val inWindow = root?.takeIf { it.isAttached }?.localToWindow(at) ?: continue
                    chosen = innermost(shown().filter { (_, b) -> b.contains(inWindow) })
                }
            }
        }

    /** Whether [area] is on the page itself, not in a dialog or a sheet over it. */
    internal fun onPage(area: PageKeyArea): Boolean {
        val on = root?.takeIf { it.isAttached } ?: return false
        val at = area.at?.takeIf { it.isAttached } ?: return false
        return at.findRootCoordinates() === on.findRootCoordinates()
    }

    /** The lists in view on the page that can scroll, with where they are in the window. */
    private fun shown(): List<Pair<PageKeyArea, Rect>> {
        val on = root?.takeIf { it.isAttached } ?: return emptyList()
        val page = on.findRootCoordinates()
        return areas.mapNotNull { area ->
            val at = area.at?.takeIf { it.isAttached } ?: return@mapNotNull null
            if (at.findRootCoordinates() !== page) return@mapNotNull null
            val bounds = at.boundsInWindow()
            if (bounds.width <= 0f || bounds.height <= 0f || !area.canScroll) null else area to bounds
        }
    }

    private fun innermost(shown: List<Pair<PageKeyArea, Rect>>): PageKeyArea? = shown.minByOrNull { (_, b) -> b.size() }?.first

    /** The list last clicked or focused, or else one with the focus, while it is in view and can scroll. */
    private fun picked(shown: List<Pair<PageKeyArea, Rect>>): PageKeyArea? =
        chosen?.takeIf { c -> shown.any { it.first === c } } ?: innermost(shown.filter { (area, _) -> area.focused })

    /** The list the page keys move now, if any. */
    internal fun target(): PageKeyArea? {
        val shown = shown()
        if (shown.isEmpty()) return null
        // The newest of two alike wins, as while one screen slides in over another.
        val most = shown.maxOf { (_, b) -> b.size() }
        return picked(shown) ?: shown.last { (_, b) -> b.size() == most }.first
    }

    /** True when the last click or the focus is on a list that can scroll and isn't [state]. */
    internal fun pickedOther(state: ScrollableState?): Boolean = picked(shown())?.let { it.state !== state } ?: false

    /** Scrolls the list [target] picks for [event]; true when the key was a page key with a list to move. */
    fun handle(event: KeyEvent, scope: CoroutineScope, animate: Boolean): Boolean {
        val move = pageMove(event) ?: return false
        val area = target() ?: return false
        area.move(move, scope, animate)
        return true
    }

    private fun Rect.size() = width * height
}

val LocalPageKeys = staticCompositionLocalOf<PageKeys?> { null }

@Composable
private fun rememberPageKeyArea(
    state: ScrollableState,
    viewport: () -> Int,
    toEdge: suspend (end: Boolean, animate: Boolean) -> Unit,
): PageKeyArea? {
    val keys = LocalPageKeys.current ?: return null
    val area = remember(keys, state) { PageKeyArea(state, viewport, toEdge) }
    DisposableEffect(area) {
        keys.add(area)
        onDispose { keys.remove(area) }
    }
    return area
}

/** Lets the page keys scroll [state]; null outside the app's pages, as in previews. */
@Composable
internal fun rememberPageKeyArea(state: ScrollState): PageKeyArea? = rememberPageKeyArea(state, { state.viewportSize }) { end, animate ->
    val to = if (end) state.maxValue else 0
    if (animate) state.animateScrollTo(to) else state.scrollTo(to)
}

@Composable
internal fun rememberPageKeyArea(state: LazyListState): PageKeyArea? = rememberPageKeyArea(state, { state.layoutInfo.viewportSize.height }) { end, animate ->
    if (!end) {
        if (animate) state.animateScrollToItem(0) else state.scrollToItem(0)
    } else {
        val last = state.layoutInfo.totalItemsCount - 1
        if (last < 0) return@rememberPageKeyArea
        if (animate) state.animateScrollToItem(last) else state.scrollToItem(last)
        // A last item taller than the screen: on to its end.
        state.roomToEnd()?.takeIf { it > 0f && it.isFinite() }?.let { if (animate) state.animateScrollBy(it) else state.scrollBy(it) }
    }
}

@Composable
internal fun rememberPageKeyArea(state: LazyGridState): PageKeyArea? = rememberPageKeyArea(state, { state.layoutInfo.viewportSize.height }) { end, animate ->
    if (!end) {
        if (animate) state.animateScrollToItem(0) else state.scrollToItem(0)
    } else {
        val last = state.layoutInfo.totalItemsCount - 1
        if (last < 0) return@rememberPageKeyArea
        if (animate) state.animateScrollToItem(last) else state.scrollToItem(last)
        state.roomToEnd()?.takeIf { it > 0f && it.isFinite() }?.let { if (animate) state.animateScrollBy(it) else state.scrollBy(it) }
    }
}

@Composable
internal fun Modifier.pageKeyArea(area: PageKeyArea?): Modifier {
    val keys = LocalPageKeys.current
    if (area == null || keys == null) return this
    return onGloballyPositioned { area.at = it }
        .onFocusChanged { keys.focusChanged(area, it.hasFocus) }
        .onPreviewKeyEvent { event ->
            area.focused && pageMove(event).let { it == PageMove.Down || it == PageMove.Up } && keys.onPage(area) && keys.dispatch(event)
        }
}
