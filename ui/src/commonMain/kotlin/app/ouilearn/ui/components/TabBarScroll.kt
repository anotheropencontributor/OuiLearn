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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How far the floating tabs reach up from the bottom of a tab's page on a phone, navigation bar
 * included, so the page's last row, its snackbar and its add button can clear them. Zero elsewhere.
 * Pages read it only where they add it, so a sheet opened from a tab doesn't pick it up.
 */
val LocalTabBarClearance = staticCompositionLocalOf { 0.dp }

/**
 * How far, in pixels, the floating tabs have slid down out of the way right now, so something that
 * sits just above them, such as Browse's add button, can follow them down. Read it while drawing.
 */
val LocalTabBarDrop = staticCompositionLocalOf<() -> Float> { { 0f } }

/**
 * When the floating tabs slide away: after a deliberate scroll towards the end of a page, and back
 * on a short scroll up or once the page can't go further, so the tabs are there when the reading is
 * done. Distances are in pixels, negative towards the end of the page, as in nested scrolling.
 */
class TabBarScroll(private val hideAfter: Float, private val showAfter: Float) : NestedScrollConnection {
    var hidden by mutableStateOf(false)
        private set
    private var run = 0f

    fun scrolled(consumed: Float, leftOver: Float) {
        when {
            leftOver < 0f -> show()
            consumed < 0f -> {
                run = if (run > 0f) consumed else run + consumed
                if (run <= -hideAfter) hidden = true
            }
            consumed > 0f -> {
                run = if (run < 0f) consumed else run + consumed
                if (run >= showAfter) hidden = false
            }
        }
    }

    fun show() {
        hidden = false
        run = 0f
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        scrolled(consumed.y, available.y)
        return Offset.Zero
    }
}

/** Space below the end of a tab's page: [base], or the floating tabs' reach where that is more. */
@Composable
fun tabPageBottom(base: Dp): Dp = maxOf(base, LocalTabBarClearance.current)
