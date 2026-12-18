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

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TabBarScrollTest {
    private fun bar() = TabBarScroll(hideAfter = 60f, showAfter = 20f)

    @Test
    fun aSmallScrollDownKeepsTheTabs() {
        val bar = bar()
        bar.scrolled(-30f, 0f)
        assertFalse(bar.hidden)
        bar.scrolled(-40f, 0f)
        assertTrue(bar.hidden)
    }

    @Test
    fun scrollingUpBringsThemBack() {
        val bar = bar()
        bar.scrolled(-100f, 0f)
        bar.scrolled(10f, 0f)
        assertTrue(bar.hidden, "a jitter of the finger is not a scroll up")
        bar.scrolled(15f, 0f)
        assertFalse(bar.hidden)
    }

    @Test
    fun aChangeOfDirectionStartsTheCountAgain() {
        val bar = bar()
        bar.scrolled(15f, 0f)
        bar.scrolled(-50f, 0f)
        assertFalse(bar.hidden)
        bar.scrolled(-15f, 0f)
        assertTrue(bar.hidden)
    }

    @Test
    fun theEndOfThePageShowsThem() {
        val bar = bar()
        bar.scrolled(-200f, 0f)
        assertTrue(bar.hidden)
        bar.scrolled(-5f, -12f)
        assertFalse(bar.hidden)
    }

    @Test
    fun showResets() {
        val bar = bar()
        bar.scrolled(-50f, 0f)
        bar.show()
        bar.scrolled(-50f, 0f)
        assertFalse(bar.hidden)
    }
}
