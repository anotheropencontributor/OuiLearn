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

// Phones and tablets keep touch's ways: actions on a row's page, a long press to select text, and the
// thin scroll cue in place of a scrollbar.

@Composable
actual fun RightClickMenu(actions: () -> List<MenuAction>, content: @Composable () -> Unit) = content()

@Composable
actual fun SelectableText(parts: Boolean, content: @Composable () -> Unit) = content()

@Composable
internal actual fun BoxScope.Scrollbar(state: ScrollState) = Unit

@Composable
internal actual fun BoxScope.Scrollbar(state: LazyListState) = Unit

@Composable
actual fun BoxScope.Scrollbar(state: LazyGridState) = Unit
