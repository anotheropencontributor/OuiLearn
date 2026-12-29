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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import app.ouilearn.ui.theme.LocalAnimations

/**
 * Goes up by one each time the learner taps the tab they are already on. A tab's screen reads it
 * to go back to its top, as most apps do.
 */
val LocalTabReselect = compositionLocalOf { 0 }

/** Goes up by one each time the learner comes to the tab from another one, if its page then starts at the top. */
val LocalTabVisit = compositionLocalOf { 0 }

/** The scroll state of a tab's page: kept while another page covers it, and at the top again on the next [LocalTabVisit]. */
@Composable
fun rememberTabVisitScrollState(): ScrollState {
    val visit = LocalTabVisit.current
    val saver = listSaver<ScrollState, Int>(
        save = { listOf(visit, it.value) },
        restore = { (savedOn, place) -> ScrollState(if (savedOn == visit) place else 0) },
    )
    return rememberSaveable(visit, saver = saver) { ScrollState(0) }
}

/** Scrolls [state] back to the top when the learner taps the tab that is already open. */
@Composable
fun ScrollToTopOnReselect(state: LazyListState) = OnReselect { animate ->
    if (animate) state.animateScrollToItem(0) else state.scrollToItem(0)
}

/** Scrolls [state] back to the top when the learner taps the tab that is already open. */
@Composable
fun ScrollToTopOnReselect(state: LazyGridState) = OnReselect { animate ->
    if (animate) state.animateScrollToItem(0) else state.scrollToItem(0)
}

/** Scrolls [state] back to the top when the learner taps the tab that is already open. */
@Composable
fun ScrollToTopOnReselect(state: ScrollState) = OnReselect { animate ->
    if (animate) state.animateScrollTo(0) else state.scrollTo(0)
}

@Composable
private fun OnReselect(toTop: suspend (animate: Boolean) -> Unit) {
    val tick = LocalTabReselect.current
    val shownWith = remember { tick }
    val animate = LocalAnimations.current
    LaunchedEffect(tick) { if (tick != shownWith) toTop(animate) }
}
