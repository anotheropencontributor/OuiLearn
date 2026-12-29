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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** The pages that are still reading what they show, and how many have been [opened]. The clock of the animations asks. */
object PagesReading {
    private var pages = 0

    val any: Boolean get() = pages > 0

    /** How many pages have come since the app started, by opening one or by going back to it. */
    var opened = 0
        private set

    internal fun open() {
        opened++
    }

    internal fun started() {
        pages++
    }

    internal fun ended() {
        pages--
    }
}

/** Whether the page is only built out of sight, so that nothing waits for it. */
internal val LocalUnseen = staticCompositionLocalOf { false }

/**
 * Has the page slide in with what it shows, once that is [ready]. If it came while the page was moving,
 * building it would stop the slide half-way. It is only about opening the page: whatever the page reads
 * later doesn't stop anything. The wait has a limit, which [SteadyTime] keeps to.
 */
@Composable
internal fun ComeInWith(ready: Boolean) {
    if (LocalUnseen.current) return
    var came by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(ready || came) {
        if (ready || came) {
            came = true
            onDispose {}
        } else {
            PagesReading.started()
            onDispose { PagesReading.ended() }
        }
    }
}
