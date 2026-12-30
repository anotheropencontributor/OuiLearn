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

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.pointsWithMouse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The keyboard's way between a list and the page beside it, which Tab alone would only reach past
 * the end of the list. F6 goes across and back, as in other desktop apps, Enter on the row that is
 * open already goes into its page, and Esc comes back to the row.
 */
@Stable
class Panes internal constructor(private val scope: CoroutineScope, private val keys: PageKeys?, internal val row: KeptFocus) {
    internal val list = FocusSpot()
    internal val page = FocusSpot()

    /** The row whose page is open, where a list tells which one it is. */
    internal val openRow = FocusSpot()
    internal var inPage by mutableStateOf(false)

    /** Whether the focus was last on the page's side. It is still true once the button that had it is gone. */
    internal var lastInPage by mutableStateOf(false)

    internal val byKeys: Boolean get() = keys?.byKeys == true

    internal fun cross() = if (inPage) toList() else toPage()

    internal fun toPage() {
        if (!lastInPage) row.keep()
        stayInPage()
    }

    /** As [toPage], from a page that was put in the place of the one with the focus. */
    internal fun stayInPage() {
        scope.launch {
            // What was pressed can have put another page there.
            repeat(2) { withFrameNanos {} }
            if (page.takeFocus()) keys?.focusGiven()
        }
    }

    internal fun toList() {
        lastInPage = false
        scope.launch {
            if (row.giveBack(tries = 3) || openRow.takeFocus() || list.takeFocus()) keys?.focusGiven()
        }
    }
}

/**
 * While a panel that can be closed is [open] at the side of a page, Esc closes it before it leaves the page. On a
 * computer Alt Left and the mouse's back button do as Esc does. Back on a phone or a tablet still leaves at once.
 */
@Composable
internal fun ClosesSide(open: Boolean, onClose: () -> Unit) {
    if (pointsWithMouse()) {
        val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)
        BackHandler(enabled = open && resumed, onBack = onClose)
    } else {
        KeyHandler(enabled = open) { event -> (event.key == Key.Escape && event.isPlainPress()).also { if (it) onClose() } }
    }
}

/** The list and the page around this, while they stand side by side. */
internal val LocalPanes = staticCompositionLocalOf<Panes?> { null }

@Composable
fun rememberPanes(split: Boolean): Panes {
    val scope = rememberCoroutineScope()
    val keys = LocalPageKeys.current
    val row = rememberKeptFocus()
    val panes = remember(scope, keys, row) { Panes(scope, keys, row) }
    BackHandler(enabled = split && panes.lastInPage && panes.byKeys) { panes.toList() }
    KeyHandler(enabled = split) { event -> (event.key == Key.F6 && event.isPlainPress()).also { if (it) panes.cross() } }
    return panes
}

/**
 * The list's side of [panes]. It is alone on a narrow window, and then not [split]. The up and down
 * arrows move from row to row, and from the end of a row the right one goes into the page beside it.
 */
@Composable
fun ListPane(panes: Panes, split: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val focus = LocalFocusManager.current
    val keys = LocalPageKeys.current
    if (split && keys != null) {
        DisposableEffect(keys, panes) {
            keys.startLists.add(panes)
            onDispose { keys.startLists.remove(panes) }
        }
    }
    Box(
        modifier
            .onFocusChanged { if (it.hasFocus) panes.lastInPage = false }
            .onKeyEvent { event ->
                event.isPlainPress() && when (event.key) {
                    Key.DirectionDown -> focus.moveFocus(FocusDirection.Down)
                    Key.DirectionUp -> focus.moveFocus(FocusDirection.Up)
                    Key.DirectionRight -> split && keys != null && (keys.arrowMoves(focus, FocusDirection.Right) || true.also { panes.toPage() })
                    else -> false
                }
            }
            // Below the last row there is only the page, and the page is entered at its top.
            .focusProperties {
                onExit = {
                    val sideways = keys?.arrowMoves == true && requestedFocusDirection != FocusDirection.Up
                    if (requestedFocusDirection == FocusDirection.Down || sideways) cancelFocusChange() else panes.row.keep()
                }
            }
            .focusSpot(panes.list)
            .keepsFocus(panes.row),
    ) {
        CompositionLocalProvider(LocalPanes provides panes.takeIf { split }, LocalFold provides if (split) null else LocalFold.current, content = content)
    }
}

/** The page's side of [panes]. */
@Composable
fun PagePane(panes: Panes, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val focus = LocalFocusManager.current
    val keys = LocalPageKeys.current
    Box(
        modifier
            // From its left edge, back to the row in the list.
            .onKeyEvent { event -> keys != null && event.arrow() == FocusDirection.Left && (keys.arrowMoves(focus, FocusDirection.Left) || true.also { panes.toList() }) }
            .onFocusChanged {
                panes.inPage = it.hasFocus
                if (it.hasFocus) panes.lastInPage = true
            }
            .focusProperties { onExit = { if (keys?.arrowMoves == true && requestedFocusDirection != FocusDirection.Up) cancelFocusChange() } }
            .focusSpot(panes.page)
            .focusGroup(),
    ) {
        // The list and the page have a half each, with nothing more to split.
        CompositionLocalProvider(LocalPanes provides panes, LocalFold provides null) { content() }
    }
}

/** What a press on a row does, given whether its page is [open] beside the list already: the keyboard then goes on into the page. */
@Composable
fun pressInList(open: Boolean, onClick: () -> Unit): () -> Unit {
    val panes = LocalPanes.current
    if (!open || panes == null) return onClick
    return {
        onClick()
        if (panes.byKeys) panes.toPage()
    }
}

/** Keeps the keyboard in the page beside the list when a link in it puts [id] in the place of the one before. */
@Composable
internal fun StaysInPage(id: String) {
    val panes = LocalPanes.current ?: return
    LaunchedEffect(id) { if (panes.lastInPage && !panes.inPage && panes.byKeys) panes.stayInPage() }
}
