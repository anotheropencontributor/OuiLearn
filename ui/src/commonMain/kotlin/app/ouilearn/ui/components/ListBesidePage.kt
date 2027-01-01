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

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner

/** Width from which a list shows what is open beside it: Material's expanded window size. */
val TWO_PANE_WIDTH = 840.dp

/** The list's width beside what is open, enough for a word, its meaning and its level. */
val LIST_PANE_WIDTH = 400.dp

/** The widest a page of rows or a note gets beside its list. Only an ultra-wide window has more room. */
val BesideListWidth = 1280.dp

/** The fold a list and what is open from it meet at, on a wide device held half open like a book. */
@Composable
internal fun rememberListFold(): FoldLine? = LocalFold.current?.takeIf { !it.across && LocalWideLayout.current }?.let { rememberFoldLine(it) }

/** How wide a list stands beside what is open from it: up to the [fold], or as usual with [room] for both. Null without it. */
@Composable
internal fun listWidth(room: Dp, fold: FoldLine?): Dp? = when {
    !LocalWideLayout.current -> null
    fold != null -> with(LocalDensity.current) { fold.pixels.toDp() }
    room >= TWO_PANE_WIDTH -> LIST_PANE_WIDTH
    else -> null
}

/**
 * A list, and on a wide window what is [open] from it on the right, or [nothing] in words while
 * nothing is. [list] is told whether it has the page beside it: then a press shows the item there,
 * and otherwise it opens a page of its own. An [empty] list takes the whole window until something
 * is opened, still told that its pages come beside it.
 */
@Composable
fun ListBesidePage(open: String?, page: @Composable (String) -> Unit, nothing: String = "", empty: Boolean = false, list: @Composable (beside: Boolean) -> Unit) {
    val fold = rememberListFold()
    BoxWithConstraints(Modifier.fillMaxSize().then(fold?.modifier ?: Modifier)) {
        val width = listWidth(maxWidth, fold)
        val beside = width != null
        val split = beside && (open != null || !empty)
        val panes = rememberPanes(split)
        Row(Modifier.fillMaxSize()) {
            ListPane(panes, split, if (split) Modifier.width(width).fillMaxHeight() else Modifier.fillMaxSize()) { list(beside) }
            if (split) {
                VerticalDivider()
                PagePane(panes, Modifier.weight(1f).fillMaxHeight()) {
                    if (open != null) PageBesideList(open) { page(open) } else NothingOpen(nothing)
                }
            }
        }
    }
}

/**
 * Keeps the row [open] beside the [list] in view when the window gets lower, where it was before. A row that
 * the learner has scrolled away stays away. [open] is the row's key in the list, or null while none is open.
 */
@Composable
fun OpenRowStaysInView(list: LazyListState, open: Any?) {
    if (open == null) return
    val fade = with(LocalDensity.current) { FADE_ROOM.roundToPx() }
    LaunchedEffect(list, open, fade) {
        var height = 0
        var index: Int? = null
        var size = 0
        snapshotFlow { list.layoutInfo }.collect { now ->
            val row = now.visibleItemsInfo.firstOrNull { it.key == open }
            val lower = now.viewportSize.height < height
            height = now.viewportSize.height
            val end = now.viewportEndOffset
            val was = index
            if (lower && was != null) {
                val foot = if (list.canScrollForward) end - fade else end
                if (row == null) {
                    list.scrollToItem(was, -(foot - size).coerceAtLeast(0))
                } else if (row.offset + row.size > foot) {
                    list.scrollBy(minOf(row.offset + row.size - foot, row.offset).toFloat())
                }
            } else {
                index = row?.takeIf { it.offset >= 0 && it.offset + it.size <= end }?.index
                size = row?.size ?: 0
            }
        }
    }
}

/** What stands beside a list before anything is opened from it. */
@Composable
fun BoxScope.NothingOpen(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.align(Alignment.Center).padding(32.dp),
    )
}

/**
 * The page of [id] beside a list. It has view models of its own, let go when the next one replaces
 * it, so stepping through hundreds of words doesn't keep hundreds of them, and its buttons stay in
 * its own pane: a bar the platform draws stays the list's.
 */
@Composable
fun PageBesideList(id: String, page: @Composable () -> Unit) {
    key(id) {
        val owner = remember {
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        }
        DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
        StaysInPage(id)
        CompositionLocalProvider(LocalNativeBar provides null, LocalViewModelStoreOwner provides owner, content = page)
    }
}

/** A list row's colours, tinted while its page is the one beside the list. */
@Composable
fun rowColors(open: Boolean): ListItemColors =
    if (open) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors()
