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

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot

/**
 * The key of the row at the top when the list last changed its number of [columns], for [rowKey].
 *
 * A list keeps its place by the key of its top row. With more or fewer columns, as a phone is opened or
 * a tablet turned, what that row was known by may no longer be the first of its row. The list would then
 * go by the number of the row, and jump.
 */
@Composable
internal fun LazyListState.keyAtTop(columns: Int): Any? = remember(this, columns) {
    Snapshot.withoutReadObservation { layoutInfo.visibleItemsInfo.find { it.index == firstVisibleItemIndex }?.key }
}

@Composable
internal fun LazyGridState.keyAtTop(columns: Int): Any? = remember(this, columns) {
    Snapshot.withoutReadObservation { layoutInfo.visibleItemsInfo.find { it.index == firstVisibleItemIndex }?.key }
}

/**
 * Keeps a list that stands at its very top there as its first rows come back from the overview [beside] it.
 * By its key, the list would keep to the row that was first, with the others out of sight above it. One that
 * was further down before the overview came goes back to where it was.
 */
@Composable
internal fun LazyListState.StaysAtTop(beside: Boolean) {
    val fromTop = remember(this) { booleanArrayOf(true) }
    remember(this, beside) {
        Snapshot.withoutReadObservation {
            if (beside) fromTop[0] = firstVisibleItemIndex == 0
            else if (fromTop[0] && firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0) requestScrollToItem(0)
        }
    }
}

/** The key of this row of a list: that of its first cell, or [atTop] where one of its cells has it ([keyAtTop]). */
internal fun <T> List<T>.rowKey(atTop: Any?, key: (T) -> Any): Any = map(key).let { keys -> keys.find { it == atTop } ?: keys.first() }
