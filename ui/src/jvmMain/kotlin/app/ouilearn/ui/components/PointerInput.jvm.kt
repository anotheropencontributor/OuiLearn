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

import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuDataProvider
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.ContextMenuState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.platform.setText
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.word_copy_french
import java.awt.event.KeyEvent as AwtKeyEvent
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
actual fun RightClickMenu(actions: () -> List<MenuAction>, ofPage: Boolean, byHolding: Boolean, content: @Composable () -> Unit) {
    val state = remember { ContextMenuState() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val open: (KeyEvent) -> Boolean = { event ->
        event.isMenuPress().also {
            // From the keyboard the menu opens near the start of the row, where its text begins.
            if (it) state.status = ContextMenuState.Status.Open(Rect(Offset(48f, size.height / 2f), 0f))
        }
    }
    KeyHandler(enabled = ofPage, onKey = open)
    ContextMenuArea(items = { actions().map { ContextMenuItem(it.label, it.onClick) } }, state = state) {
        Box(Modifier.onSizeChanged { size = it }.onKeyEvent(open)) { content() }
    }
}

actual fun KeyEvent.isMenuPress(): Boolean =
    type == KeyEventType.KeyDown && (key.nativeKeyCode == AwtKeyEvent.VK_CONTEXT_MENU || (key == Key.F10 && isShiftPressed))

actual fun KeyEvent.isFromKeyboard(): Boolean = true

@Composable
actual fun SelectableText(parts: Boolean, copy: String?, content: @Composable () -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val label = stringResource(Res.string.word_copy_french)
    val all = if (copy == null) emptyList() else listOf(ContextMenuItem(label) { scope.launch { val _ = clipboard.setText(copy) } })
    // The selection's own menu shows these too, under its Copy.
    ContextMenuDataProvider({ all }) { SelectionContainer(Modifier.selectableTextStop(parts), content = content) }
}

/** In a window it ends over the round corner at the window's foot, which would cut its last part away. */
private val ScrollbarModifier: Modifier
    @Composable get() = Modifier.fillMaxHeight().padding(start = 2.dp, top = 4.dp, end = 2.dp, bottom = if (LocalInWindow.current) 16.dp else 4.dp)

/**
 * Lays the bar over the box without taking part in its size: a bar that filled the height itself
 * would stretch a box with only a maximum height, such as the tour card's text, to that maximum.
 */
@Composable
private fun BoxScope.ScrollbarLayer(bar: @Composable () -> Unit) =
    Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) { bar() }

@Composable
internal actual fun BoxScope.Scrollbar(state: ScrollState) =
    ScrollbarLayer { VerticalScrollbar(rememberScrollbarAdapter(state), ScrollbarModifier) }

@Composable
internal actual fun BoxScope.Scrollbar(state: LazyListState) =
    ScrollbarLayer { VerticalScrollbar(rememberScrollbarAdapter(state), ScrollbarModifier) }

@Composable
actual fun BoxScope.Scrollbar(state: LazyGridState) =
    ScrollbarLayer { VerticalScrollbar(rememberScrollbarAdapter(state), ScrollbarModifier) }
