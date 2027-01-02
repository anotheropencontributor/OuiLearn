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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified

/**
 * True on a wide screen (a tablet, or a phone on its side) while the Wide layout setting is on:
 * the tabs go down the side, Today shows two columns and other pages keep to [Readable]'s width.
 */
val LocalWideLayout = staticCompositionLocalOf { false }

/** From this width (in dp) a screen counts as wide; Material's medium window size starts here. */
const val WIDE_SCREEN_DP = 600

/** True when the five pages sit beside the full sidebar, which shows the day's progress and streak at its foot. */
val LocalSidebar = staticCompositionLocalOf { false }

/** A screen whose shorter side is at least this wide (in dp) is a tablet, not a phone on its side. */
private val TABLET_DP = 600.dp

/** True on a screen the size of a tablet's, whichever way it is held. */
@Composable
fun tabletScreen(): Boolean {
    val window = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) { minOf(window.width, window.height).toDp() } >= TABLET_DP
}

/** Under this height a window is a phone on its side, or the low half of a split screen. */
private val LOW_WINDOW = 480.dp

/** True in a window with so little height that what is read or answered needs all of it. */
@Composable
fun lowWindow(): Boolean = windowHeight() < LOW_WINDOW

@Composable
internal fun windowHeight(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }

/** Lines longer than this are hard to read, and lists this wide leave the eye a long way to travel. */
val ReadableWidth = 840.dp

/**
 * The widest a page of panels, tiles, or lists gets. It fills a maximised window on most screens. On
 * an ultra-wide one it stands in the middle, since the eye would have too far to travel across it.
 */
val LargePageWidth = 1840.dp

/** For a column or a card beside another: a screen reader goes through all of it before the next, not across them line by line. */
fun Modifier.readWhole(): Modifier = semantics { isTraversalGroup = true }

/**
 * One thing at a time, such as a setup step, a card or a question with its answers, keeps to this
 * width on a wide layout, so answer buttons stay a size a thumb or an eye can take in at once.
 */
val FocusWidth = 640.dp

/**
 * The widest a page is on a wide layout, set by [PageColumn] and kept by [PageScaffold]. Unspecified
 * where a page fills the screen or lays itself out for the width.
 */
val LocalPageColumn = compositionLocalOf { Dp.Unspecified }

/** The width of the page's top bar, where it is not [LocalPageColumn]. */
private val LocalBarColumn = compositionLocalOf { Dp.Unspecified }

/**
 * Gives a page at most [maxWidth] on a wide layout. The page itself takes the whole width: its
 * [PageScaffold] keeps what it holds to a column in the middle, with the title over the start of it
 * and the page's buttons over its end. Elsewhere the page fills the screen. A page whose column
 * changes its width while it is open gives its top bar a [bar] width of its own, so that the button
 * that was pressed stays under the pointer.
 *
 * The page has the same place in the composition at every width. Turned, folded, or made narrow, it
 * would otherwise start anew, and what was typed in it would be gone.
 */
@Composable
fun PageColumn(maxWidth: Dp = ReadableWidth, bar: Dp = maxWidth, content: @Composable () -> Unit) {
    // A window is a column already.
    if (LocalPageWindow.current != null) return content()
    val wide = LocalWideLayout.current
    Box(Modifier.fillMaxSize().then(if (wide) Modifier.background(MaterialTheme.colorScheme.background) else Modifier)) {
        CompositionLocalProvider(
            LocalPageColumn provides if (wide) maxWidth else Dp.Unspecified,
            LocalBarColumn provides if (wide) bar else Dp.Unspecified,
            content = content,
        )
    }
}

/** What a page has beside its top bar, such as a row of sections under it, at the width of the page's column. */
@Composable
fun Modifier.pageColumn(): Modifier = column(LocalPageColumn.current)

private fun Modifier.column(width: Dp): Modifier = fillMaxWidth().wrapContentWidth().widthIn(max = width).fillMaxWidth()

/**
 * A page's Scaffold. The top bar, the content, the bottom bar and the snackbar keep to the page's
 * column ([LocalPageColumn]) in the middle of it. The empty page at the
 * column's sides scrolls its main list, whose scrollbar stands at the page's far edge ([PageScroll]).
 *
 * A page shows no [bottomBar] with null, not with a bar that draws nothing. The Scaffold pads the
 * content and lifts the snackbar and a floating button clear of the navigation bar only while it has
 * no bottom bar at all, and a bar kept to the column is always there.
 */
@Composable
fun PageScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    if (LocalPageWindow.current != null) return WindowScaffold(topBar, bottomBar, snackbarHost, content)
    val second = remember { SecondTap() }
    Scaffold(
        modifier = modifier,
        topBar = {
            Box(Modifier.column(LocalBarColumn.current)) {
                // A page can leave its bar out, and still has to start below the status bar.
                Spacer(Modifier.windowInsetsPadding(ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Top)))
                topBar()
            }
        },
        bottomBar = { if (bottomBar != null) Box(Modifier.pageColumn().pageFoot()) { bottomBar() } },
        snackbarHost = { Box(Modifier.pageColumn()) { snackbarHost() } },
        floatingActionButton = floatingActionButton,
    ) { padding ->
        val column = LocalPageColumn.current
        val scroll = remember { PageScroll() }
        val density = LocalDensity.current.density
        SideEffect { scroll.density = density }
        val wide = LocalWideLayout.current
        // The bar stays as it is, and its Undo may be meant twice.
        Box(Modifier.fillMaxSize().leavesOutSecondTap(second).onGloballyPositioned { scroll.page = it }) {
            if (wide) PageSides(scroll)
            // A page without a column of the scaffold's may centre one itself, and says where it is.
            val place = if (column.isSpecified) Modifier.onGloballyPositioned { scroll.column = it.boundsInParent() } else Modifier
            Box(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = column).fillMaxWidth().then(place)) {
                CompositionLocalProvider(LocalPageScroll provides scroll.takeIf { wide }, LocalSecondTap provides second) { content(padding) }
            }
        }
    }
}

/**
 * Centres [content] at no more than [maxWidth] on a wide layout; elsewhere it fills the screen.
 * For part of a page. A whole page takes [PageColumn], which lines its top bar up with the rest.
 */
@Composable
fun Readable(maxWidth: Dp = ReadableWidth, content: @Composable () -> Unit) {
    if (!LocalWideLayout.current) {
        content()
        return
    }
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(Modifier.widthIn(max = maxWidth).fillMaxSize()) { content() }
    }
}
