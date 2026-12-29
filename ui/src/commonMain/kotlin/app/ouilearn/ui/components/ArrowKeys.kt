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

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.ouilearn.ui.platform.hasHardwareKeyboard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** How far an arrow scrolls a page: about three lines, as in a web browser. */
private val ARROW_STEP = 72.dp

/** How many things that don't stand in an arrow's direction are passed over. */
private const val TRIES = 4

/** Where [KeyEvent] points to, for an arrow key pressed by itself. The arrows of a keyboard on the screen only move the cursor. */
internal fun KeyEvent.arrow(): FocusDirection? = if (!isPlainPress() || isShiftPressed || !isFromKeyboard()) null else when (key) {
    Key.DirectionUp, Key.NumPadDirectionUp -> FocusDirection.Up
    Key.DirectionDown, Key.NumPadDirectionDown -> FocusDirection.Down
    Key.DirectionLeft, Key.NumPadDirectionLeft -> FocusDirection.Left
    Key.DirectionRight, Key.NumPadDirectionRight -> FocusDirection.Right
    else -> null
}

/**
 * A place the keyboard focus can be sent to. Unlike a FocusRequester, it knows when nothing stands
 * there, such as a row scrolled out of its list, and answers no without a warning in the log.
 */
class FocusSpot {
    internal var node: FocusSpotNode? = null

    /** False when there is nothing here, or when it can't have the focus. */
    fun takeFocus(): Boolean = node?.takeIf { it.isAttached }?.requestFocus() ?: false
}

fun Modifier.focusSpot(spot: FocusSpot): Modifier = this then FocusSpotElement(spot)

private data class FocusSpotElement(val spot: FocusSpot) : ModifierNodeElement<FocusSpotNode>() {
    override fun create() = FocusSpotNode(spot)

    override fun update(node: FocusSpotNode) {
        node.leave()
        node.spot = spot
        spot.node = node
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "focusSpot"
    }
}

internal class FocusSpotNode(var spot: FocusSpot) : Modifier.Node(), FocusRequesterModifierNode {
    override fun onAttach() {
        spot.node = this
    }

    override fun onDetach() = leave()

    fun leave() {
        if (spot.node === this) spot.node = null
    }
}

/** The tabs beside the page or under it. The arrow that points [to] them leads there from the edge of the page. */
internal class TabsPlace(val to: FocusDirection) {
    internal val kept = KeptFocus(mutableStateOf(null)) {}
    val focused: Boolean get() = kept.focused() != null

    /** The tab that is open, where the arrows come in. */
    val open = FocusSpot()

    val back: FocusDirection
        get() = when (to) {
            FocusDirection.Left -> FocusDirection.Right
            FocusDirection.Right -> FocusDirection.Left
            else -> FocusDirection.Up
        }
}

/** Marks the tabs for the arrow keys, which stay among them until the one that points back to the page. */
@Composable
internal fun Modifier.arrowTabs(place: TabsPlace): Modifier {
    val keys = LocalPageKeys.current ?: return this
    DisposableEffect(keys, place) {
        keys.tabs = place
        onDispose { if (keys.tabs === place) keys.tabs = null }
    }
    return staysInside(keys).keepsFocus(place.kept)
}

/** Keeps an arrow from leading out of a part of the window by itself, to whatever happens to stand in that direction. */
internal fun Modifier.staysInside(keys: PageKeys?): Modifier =
    if (keys == null) this else focusProperties { onExit = { if (keys.arrowMoves) cancelFocusChange() } }

/** A page the arrow keys go through while it is in front. [kept] keeps where the focus was. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ArrowKeysPage(kept: KeptFocus, keys: PageKeys, content: @Composable () -> Unit) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (keys.front !== kept) keys.front = kept }
    DisposableEffect(keys, kept) {
        keys.front = kept
        onDispose { if (keys.front === kept) keys.front = null }
    }
    val writing = remember(keys) {
        PlatformTextInputInterceptor { request, next ->
            keys.writing++
            try {
                next.startInputMethod(request)
            } finally {
                keys.writing--
            }
        }
    }
    InterceptPlatformTextInput(writing) {
        Box(Modifier.staysInside(keys).keepsFocus(kept)) { content() }
    }
}

/** For a page that is mainly read: up and down scroll it until Tab or the other arrows select something. */
@Composable
fun ArrowsScroll() {
    val keys = LocalPageKeys.current ?: return
    // Beside a list, the arrows are the list's.
    if (LocalPanes.current != null) return
    DisposableEffect(keys) {
        keys.read++
        onDispose { keys.read-- }
    }
}

/** Marks what the first arrow on a page selects, where that isn't the first thing in it. */
@Composable
fun Modifier.arrowsStartHere(): Modifier {
    val keys = LocalPageKeys.current ?: return this
    if (LocalPanes.current != null) return this
    val spot = remember { FocusSpot() }
    DisposableEffect(keys, spot) {
        keys.starts.add(spot)
        onDispose { keys.starts.remove(spot) }
    }
    return focusSpot(spot)
}

/**
 * The arrow keys that no screen and no field used. They move the keyboard focus to the next thing in
 * their direction, and a page scrolls where there is nothing near enough to go to, so that nothing on
 * it is passed over unseen.
 */
class ArrowKeys internal constructor(private val keys: PageKeys, private val scope: CoroutineScope) {
    internal var focus: FocusManager? = null
    internal var step = 0f
    internal var animate = false

    /** True for every arrow: what is left at the edge of the window goes nowhere, on Android too. */
    fun handle(event: KeyEvent): Boolean {
        if (event.key == Key.Tab && event.type == KeyEventType.KeyDown) selectAgain()
        val way = event.arrow() ?: return false
        keys.letGoOf = null
        val page = keys.front
        val tabs = keys.tabs
        when {
            tabs?.focused == true && !keys.fresh -> if (way == tabs.back) toPage(page) else move(way)
            page == null || (page.focused() == null && !keys.idle && tabs?.focused != true) -> move(way)
            page.focused() == null || keys.fresh -> if (!way.upright || keys.read == 0) begin(page, way) else scroll(way)
            else -> go(page, way)
        }
        return true
    }

    /** Before the Tab after a click, which then moves on from what was selected. */
    private fun selectAgain() {
        val place = keys.letGoOf ?: return
        keys.letGoOf = null
        if (!keys.idle) return
        keys.useKeyboard(true)
        val _ = keys.front?.focusOn(place)
    }

    private fun move(way: FocusDirection): Boolean = focus?.let { keys.arrowMoves(it, way) } ?: false

    private fun scroll(way: FocusDirection): Boolean {
        if (!way.upright) return false
        val area = keys.target()?.takeIf { it.goes(way) } ?: return false
        area.scrollBy(if (way == FocusDirection.Down) step else -step, scope, animate)
        return true
    }

    /** From what has the focus on [page] to the next thing. */
    private fun go(page: KeptFocus, way: FocusDirection) {
        val from = page.focused() ?: return
        val area = keys.around()
        val view = area?.at?.let(page::rectOf)
        if (way.upright && view != null) {
            // Scrolled out of view since: on from what can be seen.
            if (!from.overlaps(view)) {
                val edge = if (way == FocusDirection.Down) view.top else view.bottom
                val x = if (way == FocusDirection.Down) view.left else view.right
                if (!page.takesFrom(x, edge, way, view)) scroll(way)
                return
            }
            // A paragraph taller than the window is read to its end first.
            val more = if (way == FocusDirection.Down) from.bottom > view.bottom + 1 else from.top < view.top - 1
            if (more && area.goes(way)) {
                scroll(way)
                return
            }
        }
        if (step(page, from, way)) {
            val to = page.focused()
            if (to == null || view == null || !way.upright || !area.focused || !skips(from, to, view, way)) return
            page.focusOn(from)
            scroll(way)
            return
        }
        if (scroll(way)) return
        val tabs = keys.tabs?.takeIf { it.to == way } ?: return
        page.keep()
        val _ = tabs.open.takeFocus()
    }

    /** Moves on from [from], but only to what stands in the direction of [way]: the search also takes what is beside it and a little further. */
    private fun step(page: KeptFocus, from: Rect, way: FocusDirection): Boolean {
        var to = if (move(way)) page.focused() ?: return true else null
        // Beside a list, another try could end up on the other side.
        var tries = if (way.upright && keys.startLists.isEmpty()) TRIES else 0
        while (to != null) {
            if (to.standsTo(way, from) || to.holds(from) || from.holds(to)) return true
            if (tries-- == 0) break
            to = if (page.focusFrom(from.center.x, if (way == FocusDirection.Down) to.bottom else to.top, way)) page.focused() else null
        }
        // A panel that opens a page can have a button standing on it.
        if (way == FocusDirection.Right && page.focusFrom(from.left, from.center.y, way) && page.focused()?.let { it != from && from.holds(it) } == true) return true
        if (page.focused() != from) page.focusOn(from)
        return false
    }

    private fun Rect.standsTo(way: FocusDirection, from: Rect): Boolean {
        val touch = (if (way.upright) minOf(height, from.height) else minOf(width, from.width)) / 4
        val away = when (way) {
            FocusDirection.Up -> from.top - bottom
            FocusDirection.Down -> top - from.bottom
            FocusDirection.Left -> from.left - right
            else -> left - from.right
        }
        return if (way.upright) {
            away >= 0 || (away >= -touch && right > from.left && left < from.right)
        } else {
            val aside = maxOf(top - from.bottom, from.top - bottom)
            aside < step && (away >= 0 || (away >= -touch && aside < 0))
        }
    }

    /** Whether something between [from] and [to] would go by without having been in [view]. */
    private fun skips(from: Rect, to: Rect, view: Rect, way: FocusDirection): Boolean {
        val room = (view.height - to.height).coerceAtLeast(0f)
        return if (way == FocusDirection.Down) to.top - from.bottom > view.bottom - from.bottom + room else from.top - to.bottom > from.top - view.top + room
    }

    /** The first arrow on [page], or the first since a click, which it goes on from. */
    private fun begin(page: KeptFocus, way: FocusDirection) {
        val clicked = keys.clicked?.let(page::pointOf)
        keys.clicked = null
        keys.begins = true
        try {
            if (!beginAt(page, way, clicked)) scroll(way)
        } finally {
            keys.begins = false
        }
    }

    private fun beginAt(page: KeptFocus, way: FocusDirection, clicked: Offset?): Boolean {
        if (clicked != null && page.takesFrom(clicked.x, clicked.y, way, page.bounds())) return true
        if (keys.starts.lastOrNull { page.shows(it) }?.takeFocus() == true) return true
        if (keys.startLists.lastOrNull()?.let { it.openRow.takeFocus() || beginIn(it.row) } == true) return true
        return beginIn(page)
    }

    /** Selects the first thing in the main list of [part], or in all of it. */
    private fun beginIn(part: KeptFocus): Boolean {
        val whole = part.bounds() ?: return false
        val view = keys.mainIn(part) ?: whole
        return part.takesFrom(view.left, view.top, FocusDirection.Down, view) || (view != whole && part.takesFrom(whole.left, whole.top, FocusDirection.Down, whole))
    }

    /** Selects what comes next in the direction of [way] from a point on the page, if that is in [view]. */
    private fun KeptFocus.takesFrom(x: Float, y: Float, way: FocusDirection, view: Rect?): Boolean {
        if (!focusFrom(x, y, way)) return false
        if (view == null || focused()?.overlaps(view) == true) return true
        focus?.clearFocus()
        return false
    }

    private fun toPage(page: KeptFocus?) {
        if (page == null) return
        scope.launch {
            if (page.giveBack(tries = 2)) return@launch
            begin(page, FocusDirection.Down)
        }
    }

    private val FocusDirection.upright: Boolean get() = this == FocusDirection.Up || this == FocusDirection.Down
}

/** The arrow keys of a window or a page whose keys go to [keys]. */
@Composable
fun rememberArrowKeys(keys: PageKeys, scope: CoroutineScope, animate: Boolean): ArrowKeys {
    val arrows = remember(keys, scope) { ArrowKeys(keys, scope) }
    val focus = LocalFocusManager.current
    val input = LocalInputModeManager.current
    val step = with(LocalDensity.current) { ARROW_STEP.toPx() }
    SideEffect {
        arrows.focus = focus
        arrows.step = step
        arrows.animate = animate
        keys.letGo = focus::clearFocus
        keys.useKeyboard = { val _ = input.requestInputMode(if (it) InputMode.Keyboard else InputMode.Touch) }
    }
    return arrows
}

/**
 * For a search field. Up and down lead out of it, to what it found: in a field of one line they only
 * went to its start and its end, as Home and End do. The first arrow on a page doesn't select it.
 */
@Composable
internal fun Modifier.arrowsLeaveSearch(): Modifier {
    val focus = LocalFocusManager.current
    val keys = LocalPageKeys.current
    return focusProperties { if (keys?.begins == true) canFocus = false }
        .onPreviewKeyEvent { event -> event.arrow()?.takeIf { it == FocusDirection.Down || it == FocusDirection.Up }?.let(focus::moveFocus) == true }
}

/**
 * The arrow keys inside a dialog or a sheet, which gets its keys apart from the page under it. It takes
 * the focus as it opens, or the arrows would do nothing there before the first Tab. Composed, so that it finds the dialog's own focus.
 */
fun Modifier.arrowsMove(): Modifier = composed {
    val keys = LocalPageKeys.current ?: return@composed this
    val focus = LocalFocusManager.current
    val input = LocalInputModeManager.current
    val keyboard = hasHardwareKeyboard()
    val spot = remember { FocusSpot() }
    var focused by remember { mutableStateOf(false) }
    var atStart by remember { mutableStateOf(false) }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(spot) {
        if (!keys.byKeys && !keyboard) return@LaunchedEffect
        // What has a field or a choice to start from has taken the focus by then.
        repeat(2) { withFrameNanos {} }
        if (!focused) { val _ = spot.takeFocus() }
    }
    onFocusChanged {
        focused = it.hasFocus
        atStart = it.isFocused
        if (it.hasFocus && !it.isFocused) entered = true
    }
        .onKeyEvent { event ->
            val way = event.arrow() ?: return@onKeyEvent false
            input.requestInputMode(InputMode.Keyboard) && focus.moveFocus(if (atStart) FocusDirection.Enter else way)
        }
        .focusSpot(spot)
        // Only a place to start from. Android's Back would stop here on its way out of a field, and leave the dialog open.
        .focusProperties { canFocus = !entered }
        .focusTarget()
}
