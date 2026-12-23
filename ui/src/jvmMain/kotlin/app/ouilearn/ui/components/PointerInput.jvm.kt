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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.awt.event.KeyEvent as AwtKeyEvent

@Composable
actual fun RightClickMenu(actions: () -> List<MenuAction>, content: @Composable () -> Unit) {
    val state = remember { ContextMenuState() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    ContextMenuArea(items = { actions().map { ContextMenuItem(it.label, it.onClick) } }, state = state) {
        Box(
            Modifier
                .onSizeChanged { size = it }
                .onKeyEvent { event ->
                    val menuKey = event.key.nativeKeyCode == AwtKeyEvent.VK_CONTEXT_MENU || (event.key == Key.F10 && event.isShiftPressed)
                    if (event.type != KeyEventType.KeyDown || !menuKey) return@onKeyEvent false
                    // From the keyboard the menu opens near the start of the row, where its text begins.
                    state.status = ContextMenuState.Status.Open(Rect(Offset(48f, size.height / 2f), 0f))
                    true
                },
        ) { content() }
    }
}

@Composable
actual fun SelectableText(parts: Boolean, content: @Composable () -> Unit) = SelectionContainer(Modifier.selectableTextStop(parts), content = content)

private val ScrollbarModifier = Modifier.fillMaxHeight().padding(vertical = 4.dp, horizontal = 2.dp)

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
