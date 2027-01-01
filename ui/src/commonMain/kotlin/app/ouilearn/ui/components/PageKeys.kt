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
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollScope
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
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

/** The list that the page keys move, for what stands beside every page and scrolls it: the sidebar. */
internal class PageKeysScroll(private val keys: PageKeys) : ScrollableState {
    private val list: ScrollableState? get() = keys.target()?.state

    override val isScrollInProgress: Boolean get() = list?.isScrollInProgress == true
    override val canScrollForward: Boolean get() = list?.canScrollForward == true
    override val canScrollBackward: Boolean get() = list?.canScrollBackward == true

    override fun dispatchRawDelta(delta: Float): Float = list?.dispatchRawDelta(delta) ?: 0f

    override suspend fun scroll(scrollPriority: MutatePriority, block: suspend ScrollScope.() -> Unit) {
        list?.scroll(scrollPriority, block)
    }
}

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

    internal fun goes(way: FocusDirection): Boolean = if (way == FocusDirection.Down) state.canScrollForward else state.canScrollBackward

    /**
     * Moves the list. Presses that come faster than the list moves add up, so holding Page Down
     * goes a screen per press rather than a part of one.
     */
    fun move(move: PageMove, scope: CoroutineScope, animate: Boolean) = go(scope, animate) { carried ->
        when (move) {
            PageMove.Down, PageMove.Up -> {
                val screen = viewport()
                if (screen <= 0) return@go
                val step = screen * SCREEN_STEP * (if (move == PageMove.Down) 1f else -1f)
                stepBy(carried + step, animate)
            }
            PageMove.Top -> toEdge(false, animate)
            PageMove.End -> toEdge(true, animate)
        }
    }

    /** Moves the list by [distance], and by what is left of the presses before it. */
    internal fun scrollBy(distance: Float, scope: CoroutineScope, animate: Boolean) = go(scope, animate) { carried -> stepBy(carried + distance, animate) }

    private fun go(scope: CoroutineScope, animate: Boolean, how: suspend (carried: Float) -> Unit) {
        val carried = if (job?.isActive == true) left else 0f
        job?.cancel()
        left = 0f
        job = scope.launch {
            how(carried)
            // A jump is over before anyone sees that the list scrolls, and a text wouldn't know it is being read.
            if (!animate) state.scroll { withFrameNanos {} }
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

    /** Whether the key pressed now is the first since a click or a tap. What had the focus before that no longer shows it. */
    internal var fresh = false
        private set

    /**
     * Whether what has the focus may have it from a click, which shows no frame. Such a button keeps the arrows
     * and Shift F10, but Space and Enter are the page's first, as they are for anyone who sees nothing selected.
     */
    private var fromClick = false

    /** Something was given the focus for the keyboard, though a click came before, and keeps Space and Enter. */
    internal fun focusGiven() {
        fromClick = false
    }

    /** Whether nothing on the page has the focus, so that the app's root holds it. */
    var idle = false

    /** Whether the last key pressed was Tab. */
    internal var tabbed = false
        private set

    /** The page in front, whose buttons and rows the arrows go through. */
    internal var front: KeptFocus? = null
        set(value) {
            field = value
            clicked = null
            letGoOf = null
        }

    /** The tabs, while they show. */
    internal var tabs: TabsPlace? = null

    /** What the first arrow on the page selects, the newest last, and the lists that have a page beside them. */
    internal val starts = mutableListOf<FocusSpot>()
    internal val startLists = mutableListOf<Panes>()

    /** How many of the pages shown are mainly read. */
    internal var read = 0

    /** Where the page was last clicked or tapped, in the window, until it is scrolled or left. */
    internal var clicked: Offset? = null

    /** Where the selection was on the page that a click has ended. Tab goes on from there, not from the top. */
    internal var letGoOf: Rect? = null

    /** Whether the first arrow on a page is looking for its place, which isn't a search field: the arrows would write there. */
    internal var begins = false

    /** How many fields on the page are being written in. */
    internal var writing = 0

    /** Whether the focus moves by an arrow just now, and not because something asked for it. */
    internal var arrowMoves = false
        private set

    /** Tells the window whether the keyboard is in use. What has the focus shows it only then. */
    internal var useKeyboard: (Boolean) -> Unit = {}

    internal var letGo: () -> Unit = {}

    /** What the keys have selected on the page or among the tabs. A field that is being written in isn't a selection. */
    private fun selected(): Rect? = if (writing > 0) null else front?.focused() ?: tabs?.kept?.focused()

    internal fun arrowMoves(focus: FocusManager, way: FocusDirection): Boolean {
        val from = front?.focused()
        arrowMoves = true
        try {
            // A row's own buttons come before what stands beside the row.
            if (way == FocusDirection.Right && focus.moveFocus(FocusDirection.Enter)) {
                inRow = from
                return true
            }
            val moved = focus.moveFocus(way)
            // And from the first of them, back to the row.
            val row = inRow?.takeIf { way == FocusDirection.Left && from != null && it.holds(from) } ?: return moved
            if (front?.focused()?.let { it != from && row.holds(it) } == true) return true
            inRow = null
            return front?.focusOn(row) == true || moved
        } finally {
            arrowMoves = false
        }
    }

    /** The row that the right arrow last went into. */
    private var inRow: Rect? = null

    /**
     * Whether Back or Esc is down. Android first tries to move the focus out of what has it, and would
     * take the app's root for a place to go: the press was spent on that, and only the next one went back.
     */
    internal var leaves = false

    /** Goes up with every press, so that what waits a moment can tell whether the learner went on meanwhile. */
    internal var presses = 0
        private set

    /**
     * Whether the last key is Enter, Space, or the T of [ShortcutAction.TypeAnswers], still held down. The press that
     * checks an answer must not go on to the next question as well, nor the one that turns typing on turn it off again. A release can be missed, when the window loses the keyboard,
     * so a press after a pause is a new one.
     */
    internal var repeats = false
        private set
    private var held: Key? = null
    private var heldAt = TimeSource.Monotonic.markNow()

    /** Notes whether [event] is an Enter, a Space, or a T that is still held down. A window over the page calls it too, as its keys don't pass here. */
    internal fun noteHeld(event: KeyEvent) {
        if (event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Spacebar || event.key == Key.T) {
            val down = event.type == KeyEventType.KeyDown
            repeats = down && event.key == held && heldAt.elapsedNow() < LONGEST_REPEAT
            held = event.key.takeIf { down }
            heldAt = TimeSource.Monotonic.markNow()
        } else {
            repeats = false
        }
    }

    /** Notes each key before anything uses it. */
    val watch: Modifier = Modifier.onPreviewKeyEvent { event ->
        noteHeld(event)
        leaves = event.type == KeyEventType.KeyDown && (event.key == Key.Back || event.key == Key.Escape)
        if (event.type == KeyEventType.KeyDown) {
            presses++
            tabbed = event.key == Key.Tab
            if (event.isFromKeyboard()) {
                fresh = !byKeys
                byKeys = true
                if (event.arrow() != null) useKeyboard(true)
            }
            if (tabbed || event.arrow() != null || event.key == Key.F6) fromClick = false
        }
        event.isNextKey() && !repeats && fromClick && selected() != null && pageTakes(event)
    }

    /** Offers [event] to the page before what was clicked, which lets go of the focus if the page has a use for it. */
    private fun pageTakes(event: KeyEvent): Boolean {
        val clicked = front?.focused()
        if (!dispatch(event)) return false
        letGoOf = clicked
        letGo()
        return true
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
                    if (event.type == PointerEventType.Scroll) {
                        clicked = null
                        letGoOf = null
                    }
                    if (event.type != PointerEventType.Press) continue
                    val before = if (byKeys) selected() else null
                    // Before the press lands: what takes the focus from it shows that only with a keyboard in use.
                    if (byKeys) useKeyboard(false)
                    byKeys = false
                    fromClick = true
                    presses++
                    letGoOf = null
                    val at = event.changes.firstOrNull()?.position ?: continue
                    val inWindow = root?.takeIf { it.isAttached }?.localToWindow(at) ?: continue
                    clicked = inWindow
                    chosen = innermost(shown().filter { (_, b) -> b.contains(inWindow) })
                    // A click ends the selection, or Enter would still press a button nobody looks at any more.
                    // Not before what was clicked had its turn: a bar that shows while the focus is in it would be gone.
                    awaitPointerEvent(PointerEventPass.Final)
                    if (before != null && before == selected()) {
                        letGoOf = front?.focused()
                        letGo()
                    }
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

    /** The innermost list that has the focus in it and can scroll. */
    internal fun around(): PageKeyArea? = innermost(shown().filter { (area, _) -> area.focused })

    /** Where the largest list in [part] of the page stands, whether it can scroll or not. */
    internal fun mainIn(part: KeptFocus): Rect? {
        val whole = part.bounds() ?: return null
        return areas.filter(::onPage).mapNotNull { area -> area.at?.let(part::rectOf)?.takeIf { whole.overlaps(it) } }.maxByOrNull { it.size() }
    }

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

internal fun Rect.holds(other: Rect): Boolean = left <= other.left && top <= other.top && right >= other.right && bottom >= other.bottom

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
    state.toEdge(end, animate, { state.layoutInfo.totalItemsCount }, state::roomToEnd) { if (animate) state.animateScrollToItem(it) else state.scrollToItem(it) }
}

@Composable
internal fun rememberPageKeyArea(state: LazyGridState): PageKeyArea? = rememberPageKeyArea(state, { state.layoutInfo.viewportSize.height }) { end, animate ->
    state.toEdge(end, animate, { state.layoutInfo.totalItemsCount }, state::roomToEnd) { if (animate) state.animateScrollToItem(it) else state.scrollToItem(it) }
}

/** Takes a lazy list or grid to its first item or to the end of its last. */
private suspend fun ScrollableState.toEdge(end: Boolean, animate: Boolean, items: () -> Int, room: () -> Float?, toItem: suspend (Int) -> Unit) {
    if (!end) return toItem(0)
    val last = items() - 1
    if (last < 0) return
    toItem(last)
    // A last item taller than the screen: on to its end.
    room()?.takeIf { it > 0f && it.isFinite() }?.let { if (animate) animateScrollBy(it) else scrollBy(it) }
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
