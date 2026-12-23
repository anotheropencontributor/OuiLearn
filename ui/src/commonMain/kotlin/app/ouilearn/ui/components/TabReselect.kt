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
import app.ouilearn.ui.theme.LocalAnimations

/**
 * Goes up by one each time the learner taps the tab they are already on. A tab's screen reads it
 * to go back to its top, as most apps do.
 */
val LocalTabReselect = compositionLocalOf { 0 }

/** Scrolls [state] back to the top when the learner taps the tab that is already open. */
@Composable
fun ScrollToTopOnReselect(state: LazyListState) {
    val tick = LocalTabReselect.current
    val shownWith = remember { tick }
    val animate = LocalAnimations.current
    LaunchedEffect(tick) {
        if (tick == shownWith) return@LaunchedEffect
        if (animate) state.animateScrollToItem(0) else state.scrollToItem(0)
    }
}

/** Scrolls [state] back to the top when the learner taps the tab that is already open. */
@Composable
fun ScrollToTopOnReselect(state: LazyGridState) {
    val tick = LocalTabReselect.current
    val shownWith = remember { tick }
    val animate = LocalAnimations.current
    LaunchedEffect(tick) {
        if (tick == shownWith) return@LaunchedEffect
        if (animate) state.animateScrollToItem(0) else state.scrollToItem(0)
    }
}

/** Scrolls [state] back to the top when the learner taps the tab that is already open. */
@Composable
fun ScrollToTopOnReselect(state: ScrollState) {
    val tick = LocalTabReselect.current
    val shownWith = remember { tick }
    val animate = LocalAnimations.current
    LaunchedEffect(tick) {
        if (tick == shownWith) return@LaunchedEffect
        if (animate) state.animateScrollTo(0) else state.scrollTo(0)
    }
}
