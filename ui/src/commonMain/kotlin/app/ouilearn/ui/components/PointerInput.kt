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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable

/** One line of a right-click menu. */
class MenuAction(val label: String, val onClick: () -> Unit)

/**
 * On the desktop, a right-click on [content] opens a menu of [actions], as does the menu key or
 * Shift F10 while something in it has the keyboard focus. Elsewhere it is just [content]: on a
 * phone or tablet the same actions are on the page the row opens.
 */
@Composable
expect fun RightClickMenu(actions: () -> List<MenuAction>, content: @Composable () -> Unit)

/** On the desktop, the text in [content] can be selected with the mouse and copied. */
@Composable
expect fun SelectableText(content: @Composable () -> Unit)

/** On the desktop, a scrollbar to drag at the end of a scrolling area; nothing elsewhere. */
@Composable
internal expect fun BoxScope.Scrollbar(state: ScrollState)

@Composable
internal expect fun BoxScope.Scrollbar(state: LazyListState)

@Composable
expect fun BoxScope.Scrollbar(state: LazyGridState)
