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

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.platform.pointsWithMouse
import kotlin.math.roundToInt

/**
 * What a [PageScaffold] knows of the lists that scroll in its column on a wide layout. The column
 * leaves the page empty at both sides, and a desktop page scrolls wherever the pointer is and has
 * its scrollbar at the window's edge. So the page hands the wheel over its sides to its main list,
 * and takes that list's scrollbar to its far edge.
 */
internal class PageScroll {
    val lists = mutableStateListOf<PageList>()
    var page: LayoutCoordinates? = null

    /**
     * The column on the page, in pixels: the [PageScaffold]'s own under a [PageColumn], or the one a
     * page centres for itself ([centredPage]). Empty where the page has neither.
     */
    var column by mutableStateOf(Rect.Zero)

    /** How many panels stand in the page's corner, where the scrollbar would go. */
    var corners by mutableStateOf(0)

    /** The page's pixels to a dp, for the room its scrollbar takes. */
    var density by mutableFloatStateOf(1f)

    /** The page's main list: the largest in the column, and the newest of two alike while one takes the other's place. */
    val main: PageList? by derivedStateOf {
        var best: PageList? = null
        var most = 0f
        for (list in lists) {
            val at = list.bounds ?: continue
            if (at.center.x !in column.left..column.right) continue
            val area = at.width * at.height
            if (area > 0f && area >= most) {
                best = list
                most = area
            }
        }
        best
    }
}

/** A list that scrolls on a page, with the scrollbar it has for a mouse and when that is [shown]. */
internal class PageList(val page: PageScroll, val state: ScrollableState, val shown: ScrollBarShown, val bar: @Composable BoxScope.() -> Unit) {
    /** Where the list is on its page, in pixels. Null until it is laid out, and in a dialog or a sheet. */
    var bounds by mutableStateOf<Rect?>(null)

    /** True once the list is known to be off the page, as in a dialog or a sheet. */
    var apart by mutableStateOf(false)

    /** True while the page shows the list's scrollbar at its own edge. */
    val atPageEdge: Boolean
        get() {
            val at = bounds ?: return false
            val dp = page.density
            return page.main === this && page.corners == 0 && page.column.left >= BAR_ROOM.value * dp &&
                page.column.right - at.right <= BAR_REACH.value * dp
        }

    /** False while the page shows the bar for it, and until the list knows where it stands. */
    val showsOwnBar: Boolean get() = apart || (bounds != null && !atPageEdge)

    fun placed(at: LayoutCoordinates) {
        val on = page.page
        // A dialog or a sheet has a root of its own: nothing in it is on the page.
        if (on == null || !on.isAttached || on.findRootCoordinates() !== at.findRootCoordinates()) {
            apart = true
            bounds = null
        } else {
            apart = false
            bounds = on.localBoundingBoxOf(at, clipBounds = false)
        }
    }
}

/** The empty page a scrollbar needs beside the column, and how far from the column's end a list may stop and still own the page's bar. */
private val BAR_ROOM = 16.dp
private val BAR_REACH = 96.dp
private val BAR_WIDTH = 12.dp

/** The strip at the page's edge that shows the bar when the mouse comes into it. */
private val BAR_REVEAL = 48.dp

internal val LocalPageScroll = compositionLocalOf<PageScroll?> { null }

/** Makes a scrolling list known to its page; null where the page keeps no column, as on a phone. */
@Composable
internal fun rememberPageList(state: ScrollableState, shown: ScrollBarShown, bar: @Composable BoxScope.() -> Unit): PageList? {
    val page = LocalPageScroll.current ?: return null
    val list = remember(page, state) { PageList(page, state, shown, bar) }
    DisposableEffect(list) {
        page.lists += list
        onDispose { page.lists -= list }
    }
    return list
}

internal fun Modifier.pageList(list: PageList?): Modifier = if (list == null) this else onGloballyPositioned(list::placed)

/** Tells the page where the column it centres for itself is, so its sides scroll too. */
@Composable
internal fun Modifier.pageColumnPlace(): Modifier {
    val scroll = LocalPageScroll.current ?: return this
    return onGloballyPositioned { at ->
        val on = scroll.page
        if (on != null && on.isAttached) scroll.column = on.localBoundingBoxOf(at, clipBounds = false)
    }
}

/** Keeps the page's scrollbar off its far edge while a panel stands in the corner there. */
@Composable
internal fun HoldsPageCorner() {
    val scroll = LocalPageScroll.current ?: return
    DisposableEffect(scroll) {
        scroll.corners++
        onDispose { scroll.corners-- }
    }
}

/** Scrolls a list from beside it, as from inside it. */
@Composable
internal fun Modifier.scrolls(state: ScrollableState): Modifier = scrollable(
    state,
    Orientation.Vertical,
    reverseDirection = ScrollableDefaults.reverseDirection(LocalLayoutDirection.current, Orientation.Vertical, reverseScrolling = false),
)

/**
 * The empty sides of a page beside its column: both scroll the page's main list, and the far one
 * holds its scrollbar. They lie under the page, so a panel in its corner keeps its own clicks.
 */
@Composable
internal fun BoxScope.PageSides(scroll: PageScroll) {
    val main = scroll.main ?: return
    val side = scroll.column.left
    if (side < 1f) return
    // The list itself is what a screen reader scrolls: the sides say nothing of their own.
    val wheel = Modifier.clearAndSetSemantics {}.scrolls(main.state)
    with(LocalDensity.current) {
        Box(Modifier.align(Alignment.TopStart).fillMaxHeight().width(side.toDp()).then(wheel))
        Box(Modifier.align(Alignment.TopEnd).fillMaxHeight().width(side.toDp()).then(wheel)) {
            val at = main.bounds
            if (at != null && main.atPageEdge && pointsWithMouse()) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .absoluteOffset { IntOffset(0, at.top.roundToInt()) }
                        .width(BAR_REVEAL)
                        .height(at.height.toDp())
                        .watchesScrollBar(main.shown),
                ) {
                    Box(Modifier.align(Alignment.TopEnd).width(BAR_WIDTH).fillMaxHeight()) { ShownScrollBar(main.shown, main.bar) }
                }
            }
        }
    }
}
