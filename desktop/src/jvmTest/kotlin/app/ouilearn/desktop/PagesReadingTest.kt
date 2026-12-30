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

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.today.TodayTile
import app.ouilearn.ui.components.PagesReading
import kotlin.test.Test
import kotlin.test.assertFalse

/** Which pages the clock of the animations on Android waits for: one just opened, until it has what it shows. */
@OptIn(ExperimentalTestApi::class)
class PagesReadingTest {
    @Test
    fun aPageReadsOnceAndThenHasWhatItShows() = withDesktopApp({ s -> pastSetup(s).copy(firstDays = false, todayTiles = TodayTile.entries.map { it.name }) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            for (tile in listOf("Le or la?", "Conjugation", "Common mistakes")) {
                open(tile)
                back(tile)
            }
            click("Browse")
            for (page in listOf("My notes", "Grammar", "Situations")) {
                open(page)
                back(page)
            }
            open("Topics")
            open("Daily life and routine")
            back("Topics")
        }
    }

    /** Right after setup that takes seconds, and the tour goes through both tabs meanwhile. */
    @Test
    fun aTabDoesNotWaitForWordsStillBeingInstalled() = withDesktopApp({ s -> pastSetup(s).copy(animations = true) }) { app ->
        app.container.data.deckReady.value = false
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            for (tab in listOf("Browse", "Learn")) {
                waitFor(tab)
                mainClock.autoAdvance = false
                click(tab)
                repeat(40) {
                    mainClock.advanceTimeByFrame()
                    waitForIdle()
                    assertFalse(PagesReading.any, "$tab waits")
                }
                mainClock.autoAdvance = true
            }
        }
    }

    /** Opens a page, which must be seen to read and then to be done. */
    private fun DesktopComposeUiTest.open(name: String) {
        waitFor(name)
        assertFalse(PagesReading.any, "before $name")
        mainClock.autoAdvance = false
        click(name)
        waitUntil("$name reads", timeoutMillis = 30_000) {
            mainClock.advanceTimeByFrame()
            PagesReading.any
        }
        mainClock.autoAdvance = true
        waitUntil("$name has what it shows", timeoutMillis = 30_000) { !PagesReading.any }
    }

    /** The page under this one was read before, so coming back to it is nothing to wait for. */
    private fun DesktopComposeUiTest.back(name: String) {
        waitFor("Back")
        mainClock.autoAdvance = false
        click("Back")
        repeat(30) {
            mainClock.advanceTimeByFrame()
            waitForIdle()
            assertFalse(PagesReading.any, "leaving $name")
        }
        mainClock.autoAdvance = true
    }

    private fun DesktopComposeUiTest.button(name: String) = onAllNodes((hasText(name) or hasContentDescription(name)) and hasClickAction())

    private fun DesktopComposeUiTest.waitFor(name: String) = waitUntil(name, timeoutMillis = 30_000) { button(name).fetchSemanticsNodes().isNotEmpty() }

    private fun DesktopComposeUiTest.click(name: String) {
        waitFor(name)
        button(name).onFirst().performClick()
    }
}
