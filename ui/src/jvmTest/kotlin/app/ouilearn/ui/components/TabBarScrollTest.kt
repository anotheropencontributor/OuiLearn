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

    @Test
    fun aPageWithLittleLeftKeepsTheTabs() {
        val room = TabScrollRoom().apply { add { 200f } }
        val bar = TabBarScroll(hideAfter = 60f, showAfter = 20f, hideRoom = 240f, endRoom = 100f, room = room)
        bar.scrolled(-80f, 0f)
        assertFalse(bar.hidden, "they would only come back a moment later")
    }

    @Test
    fun theTabsComeBackAsThePagesEndComesIntoView() {
        var left = 1_000f
        val room = TabScrollRoom().apply { add { left } }
        val bar = TabBarScroll(hideAfter = 60f, showAfter = 20f, hideRoom = 240f, endRoom = 100f, room = room)
        bar.scrolled(-80f, 0f)
        assertTrue(bar.hidden)
        left = 300f
        bar.scrolled(-700f, 0f)
        assertTrue(bar.hidden, "still a way to go")
        left = 90f
        bar.scrolled(-210f, 0f)
        assertFalse(bar.hidden, "the room kept for them at the end is in view")
        // Going on down to the end keeps them.
        left = 0f
        bar.scrolled(-90f, 0f)
        assertFalse(bar.hidden)
    }

    @Test
    fun theNewestPageSpeaksForTheTab() {
        val room = TabScrollRoom()
        val first = room.add { 10f }
        val second = room.add { 500f }
        assertTrue(room.left() == 500f)
        second()
        assertTrue(room.left() == 10f)
        first()
        assertTrue(room.left() == null)
    }
}
