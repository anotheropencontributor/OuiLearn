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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalFocusManager
import app.ouilearn.ui.platform.BackHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The keyboard's way between a list and the page beside it, which Tab alone would only reach past
 * the end of the list. F6 goes across and back, as in other desktop apps, Enter on the row that is
 * open already goes into its page, and Esc comes back to the row.
 */
@Stable
class Panes internal constructor(private val scope: CoroutineScope, private val keys: PageKeys?, internal val row: KeptFocus) {
    internal val list = FocusRequester()
    internal val page = FocusRequester()

    /** The row whose page is open, where a list tells which one it is. */
    internal val openRow = FocusRequester()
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
            val _ = runCatching { page.requestFocus() }
        }
    }

    internal fun toList() {
        lastInPage = false
        scope.launch {
            if (row.giveBack(tries = 3) || openRow.takesFocus()) return@launch
            val _ = list.takesFocus()
        }
    }
}

/** Asks for the focus where there can be nothing to take it, as for a row that is scrolled out of view. */
private fun FocusRequester.takesFocus(): Boolean = runCatching { requestFocus() }.getOrDefault(false)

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
 * arrows move from row to row, which a computer leaves to Tab by itself.
 */
@Composable
fun ListPane(panes: Panes, split: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val focus = LocalFocusManager.current
    Box(
        modifier
            .onFocusChanged { if (it.hasFocus) panes.lastInPage = false }
            .onKeyEvent { event ->
                event.isPlainPress() && when (event.key) {
                    Key.DirectionDown -> focus.moveFocus(FocusDirection.Down)
                    Key.DirectionUp -> focus.moveFocus(FocusDirection.Up)
                    else -> false
                }
            }
            // Below the last row there is only the page.
            .focusProperties { onExit = { if (requestedFocusDirection == FocusDirection.Down) cancelFocusChange() else panes.row.keep() } }
            .focusRequester(panes.list)
            .keepsFocus(panes.row),
    ) {
        CompositionLocalProvider(LocalPanes provides panes.takeIf { split }, LocalFold provides if (split) null else LocalFold.current, content = content)
    }
}

/** The page's side of [panes]. */
@Composable
fun PagePane(panes: Panes, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .onFocusChanged {
                panes.inPage = it.hasFocus
                if (it.hasFocus) panes.lastInPage = true
            }
            .focusRequester(panes.page)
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
