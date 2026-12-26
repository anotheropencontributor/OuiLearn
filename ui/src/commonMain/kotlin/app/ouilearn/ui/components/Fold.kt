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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.platform.pointsWithMouse
import kotlin.math.roundToInt

/**
 * Where a device that stands half open bends: [across] the window or down it, [at] this distance from
 * its top or its left edge. [whole] is the length it divides, with the keyboard away, and [margin]
 * stays clear on each side of it. Where each page is a view of its own, both count from the page.
 */
@Immutable
data class Fold(val across: Boolean, val at: Dp, val whole: Dp = Dp.Unspecified, val margin: Dp = FoldMargin) {
    /** This fold with the length of the [window] it divides. */
    internal fun within(window: DpSize) = copy(whole = if (across) window.height else window.width)

    /** False where one of the halves is too small for text as large as [scale]. */
    fun usable(scale: Float): Boolean = minOf(at, whole - at) >= LEAST_HALF * scale.coerceAtLeast(1f)
}

/** What the platform knows of the device's hinge: whether it [folds] at all, and its [fold] while it stands half open. */
@Immutable
data class Hinge(val folds: Boolean = false, val fold: Fold? = null)

/** Set by the platform. A device without a hinge has none to tell of. */
val LocalHinge = compositionLocalOf { Hinge() }

/** The fold that pages split at, or null while they are laid out as on any other device. */
val LocalFold = compositionLocalOf<Fold?> { null }

/** The usual [margin][Fold.margin] on each side of the fold, where the screen bends and a tap is hard to place. */
val FoldMargin = 16.dp

/** The least a half needs at the usual text size. With less, a page is easier to use whole. */
private val LEAST_HALF = 216.dp

/** How long a device stays half open before the pages split. One that is only being opened or closed passes through sooner. */
const val HALF_OPEN_MS = 400L

/**
 * Where the pages stand once they have come to rest. A page slides in from the side, and the fold
 * must not wander over it meanwhile.
 */
@Stable
class PagesPlace {
    /** The room all pages have, which doesn't move. */
    internal var room: LayoutCoordinates? = null
}

val LocalPagesPlace = staticCompositionLocalOf<PagesPlace?> { null }

/** The page itself, which moves inside [LocalPagesPlace]. Without that, the fold counts from the page. */
class PagePlace {
    internal var page: LayoutCoordinates? = null
}

val LocalPagePlace = staticCompositionLocalOf<PagePlace?> { null }

fun Modifier.holdsPages(place: PagesPlace): Modifier = onGloballyPositioned { place.room = it }

fun Modifier.isPage(place: PagePlace): Modifier = onGloballyPositioned { place.page = it }

/** How far it is from the start of a part of a page to [fold]. The part takes [modifier]. */
@Stable
class FoldLine internal constructor(val fold: Fold, start: Int, private val at: Float, private val pages: PagesPlace?, private val own: PagePlace?) {
    /** In pixels, from the part's top or its left edge. */
    var pixels by mutableIntStateOf(start)
        private set

    /** All of the part, the same way. */
    var length by mutableIntStateOf(start * 2)
        private set

    val modifier: Modifier = Modifier.onGloballyPositioned { part ->
        val room = pages?.room?.takeIf { it.isAttached }
        val page = own?.page?.takeIf { it.isAttached }
        val from = when {
            page != null && pages == null -> page.localPositionOf(part, Offset.Zero)
            page != null && room != null -> room.positionInWindow() + page.localPositionOf(part, Offset.Zero)
            else -> part.positionInWindow()
        }
        pixels = (at - if (fold.across) from.y else from.x).roundToInt()
        length = if (fold.across) part.size.height else part.size.width
    }
}

@Composable
fun rememberFoldLine(fold: Fold): FoldLine {
    val at = with(LocalDensity.current) { fold.at.toPx() }
    val pages = LocalPagesPlace.current
    val own = LocalPagePlace.current
    // Nobody sees the first frame, before anything has a place: a page starts out of sight or see-through.
    return remember(fold, at, pages, own) { FoldLine(fold, at.roundToInt(), at, pages, own) }
}

/** The room under a page's top bar, with [first] above or to the left of [fold], and [second] below or to the right of it. */
@Composable
fun FoldHalves(fold: Fold, modifier: Modifier = Modifier, first: @Composable BoxScope.() -> Unit, second: @Composable BoxScope.() -> Unit) {
    val line = rememberFoldLine(fold)
    // A screen reader goes through one half and then the other, not from side to side.
    val half = Modifier.fillMaxSize().semantics { isTraversalGroup = true }
    Layout(
        content = {
            Box(half, content = first)
            Box(half, content = second)
        },
        modifier = modifier.fillMaxSize().then(line.modifier),
    ) { halves, room ->
        val width = room.maxWidth
        val height = room.maxHeight
        val whole = if (fold.across) height else width
        val margin = fold.margin.roundToPx()
        val before = (line.pixels - margin).coerceIn(0, whole)
        // The keyboard may have come up over the fold.
        val from = (line.pixels + margin).coerceIn(0, whole)
        fun of(length: Int) = if (fold.across) Constraints.fixed(width, length) else Constraints.fixed(length, height)
        val one = halves[0].measure(of(before))
        val two = halves[1].measure(of(whole - from))
        layout(width, height) {
            one.place(0, 0)
            if (fold.across) two.place(0, from) else two.place(from, 0)
        }
    }
}

/** For what stands at the foot of a part of a page with a fold across it: it takes all there is below the fold. */
internal fun Modifier.belowFold(line: FoldLine): Modifier = layout { measurable, room ->
    val margin = line.fold.margin.roundToPx()
    val height = (line.length - line.pixels - margin).coerceIn(0, room.maxHeight)
    val half = measurable.measure(room.copy(minHeight = height, maxHeight = height))
    // What stands above it ends as far from the fold.
    val whole = minOf(height + margin * 2, room.maxHeight)
    layout(half.width, whole) { half.place(0, whole - height) }
}

/** True where the keyboard covers all there is below [fold], as on a large phone that stands like a laptop. */
@Composable
internal fun keyboardFillsHalf(fold: Fold): Boolean = fold.across && fold.whole - fold.at < LEAST_UNDER_KEYS && !hasHardwareKeyboard()

/** With less than this below the fold, the keyboard leaves no room there for the accents and buttons. */
private val LEAST_UNDER_KEYS = 420.dp

/** The panel in the half of a page under the thumbs. */
@Composable
internal fun HalfPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, border = panelOutline(), modifier = modifier, content = content)
}

/** How tall the half of the page is that something stands in. */
internal val LocalHalfHeight = compositionLocalOf { 0.dp }

/** What a half holds, in the [middle] of it or from its top, and scrolling once there is more than fits. An [arrow] then says so. */
@Composable
internal fun HalfColumn(
    scroll: ScrollState,
    modifier: Modifier = Modifier,
    middle: Boolean = true,
    arrow: Boolean = true,
    fadeColor: Color = MaterialTheme.colorScheme.background,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight
        ScrollCueBox(scroll, fadeColor, Modifier.fillMaxSize(), showArrow = arrow && !pointsWithMouse(), endsBare = true) {
            Box(Modifier.fillMaxSize().verticalScroll(scroll), contentAlignment = Alignment.TopCenter) {
                Column(
                    // Half of a large phone that stands like a laptop is too wide for lines to be read across it.
                    modifier.widthIn(max = LocalCentredColumn.current).fillMaxWidth().heightIn(min = room).padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, if (middle) Alignment.CenterVertically else Alignment.Top),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CompositionLocalProvider(LocalHalfHeight provides room) { content() }
                }
            }
        }
    }
}
