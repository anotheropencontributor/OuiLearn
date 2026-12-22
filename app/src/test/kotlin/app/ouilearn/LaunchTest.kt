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

package app.ouilearn

import android.app.Application
import android.content.Intent
import app.ouilearn.ui.Launch
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class LaunchTest {
    @Test
    fun selectedTextIsLookedUp() {
        val intent = Intent(Intent.ACTION_PROCESS_TEXT).putExtra(Intent.EXTRA_PROCESS_TEXT, "  « relou ! »\n")
        assertEquals(Launch.LookUp("relou"), Launch.from(intent))
    }

    @Test
    fun sharedTextIsLookedUp() {
        val intent = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, "\"avoir beau\"")
        assertEquals(Launch.LookUp("avoir beau"), Launch.from(intent))
    }

    @Test
    fun sharedLinkOpensAnEmptySearch() {
        val intent = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, "https://example.org/article")
        assertEquals(Launch.Search, Launch.from(intent))
    }

    @Test
    fun shortcutsAndPlainLaunches() {
        assertEquals(Launch.Study, Launch.from(Intent(Launch.ACTION_STUDY)))
        assertEquals(Launch.Gender, Launch.from(Intent(Launch.ACTION_GENDER)))
        assertEquals(Launch.Search, Launch.from(Intent(Launch.ACTION_SEARCH)))
        assertEquals(null, Launch.from(Intent(Intent.ACTION_MAIN)))
        assertEquals(Launch.Today, Launch.from(Intent(Intent.ACTION_MAIN).putExtra(Launch.EXTRA_TODAY, true)))
        assertEquals(null, Launch.from(null))
    }

    @Test
    fun cleanKeepsWordsAndTrimsTheRest() {
        assertEquals("aujourd’hui", Launch.clean("aujourd’hui,"))
        assertEquals("c'est-à-dire", Launch.clean("(c'est-à-dire)"))
        assertEquals("pomme de terre", Launch.clean("pomme   de\tterre"))
        assertEquals("premier", Launch.clean("\n\npremier\nsecond"))
        assertEquals(80, Launch.clean("a".repeat(200)).length)
        assertEquals("", Launch.clean(" … "))
    }
}
