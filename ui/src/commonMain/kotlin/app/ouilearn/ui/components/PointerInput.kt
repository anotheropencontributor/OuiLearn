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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** One line of a right-click menu. */
class MenuAction(val label: String, val onClick: () -> Unit)

/**
 * A right-click on [content] opens a menu of [actions], as does the menu key or Shift F10 while
 * something in it has the keyboard focus, or wherever the focus is with [ofPage], for the one thing a
 * page is about. A finger or a pen opens nothing here on Android: the same actions are on the page the row opens.
 * On iOS a long press opens it too, unless holding [content] does something else ([byHolding] is false).
 */
@Composable
expect fun RightClickMenu(actions: () -> List<MenuAction>, ofPage: Boolean = false, byHolding: Boolean = true, content: @Composable () -> Unit)

/** The menu key or Shift F10 pressed down, which open what a right-click does. */
expect fun KeyEvent.isMenuPress(): Boolean

/**
 * False for what comes as a key without a keyboard: a phone's Back and volume buttons, a headset's, and
 * what the keyboard on the screen sends.
 */
expect fun KeyEvent.isFromKeyboard(): Boolean

/**
 * On the desktop, the text in [content] can be selected with the mouse and copied. With [parts],
 * [content] is a whole part of a page, with headings and buttons of its own (see [selectableTextStop]).
 * A right-click there and on Android offers to copy all of [copy], since a selection can't start on a
 * word that opens its meaning.
 */
@Composable
expect fun SelectableText(parts: Boolean = false, copy: String? = null, content: @Composable () -> Unit)

/** On the desktop, a scrollbar to drag at the end of a scrolling area; nothing elsewhere. */
@Composable
internal expect fun BoxScope.Scrollbar(state: ScrollState)

@Composable
internal expect fun BoxScope.Scrollbar(state: LazyListState)

@Composable
expect fun BoxScope.Scrollbar(state: LazyGridState)

/**
 * For a container of text that can be selected. It is a stop for Tab by nature, but one that showed
 * nothing and said nothing. Below the end of a lazy list it was also gone again as soon as it had
 * the focus, and Tab started over from the top of the page. Here the stop is an ordinary one, which
 * stays, comes into view, shows, and has its text read. The container itself is left to the mouse,
 * for copying.
 *
 * With [parts] there is no stop: Tab goes to the buttons inside, and a screen reader reads each text
 * and heading by itself. As one stop they would be one long text, with the buttons after it.
 */
@Composable
fun Modifier.selectableTextStop(parts: Boolean = false): Modifier {
    var pressed by remember { mutableStateOf(false) }
    val stop = if (parts) this else textStop { pressed = false }
    return stop
        .pointerInput(Unit) { awaitPointerEventScope { while (true) { if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) pressed = true } } }
        .onFocusChanged { if (!it.hasFocus) pressed = false }
        .focusProperties { canFocus = pressed }
}

@Composable
private fun Modifier.textStop(onStop: () -> Unit): Modifier {
    var stoppedAt by remember { mutableStateOf(false) }
    val tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    val keys = LocalPageKeys.current
    return onFocusChanged {
        stoppedAt = it.isFocused
        if (it.isFocused) onStop()
    }
        .drawBehind { if (stoppedAt && keys?.byKeys != false) drawRoundRect(tint, cornerRadius = CornerRadius(4.dp.toPx())) }
        .semantics(mergeDescendants = true) {}
        .focusable()
}
