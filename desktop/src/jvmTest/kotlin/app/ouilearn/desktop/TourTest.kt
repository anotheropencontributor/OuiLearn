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

package app.ouilearn.desktop

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import app.ouilearn.ui.tutorial.TutorialDialog
import kotlin.test.Test
import kotlin.test.assertEquals

/** The tabs the tour opens behind its card. */
@OptIn(ExperimentalTestApi::class)
class TourTest {
    /** The tab follows its page a moment later, and saving that the tour is over takes a moment too. */
    @Test
    fun noTabOpensOnceTheTourIsOver() = runDesktopComposeUiTest(width = 412, height = 867) {
        val opened = mutableListOf<Int>()
        setContent { TutorialDialog(onDone = {}, onShowTab = { opened += it }) }
        waitForIdle()
        mainClock.autoAdvance = false
        onNode(hasText("Next")).performClick()
        mainClock.advanceTimeBy(1_000)
        assertEquals(listOf(0, 0), opened)
        onNode(hasText("Next")).performClick()
        mainClock.advanceTimeByFrame()
        onNode(hasContentDescription("Skip the tour")).performClick()
        mainClock.advanceTimeBy(1_000)
        assertEquals(listOf(0, 0, 0), opened)
    }
}
