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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import app.ouilearn.core.deck.Level
import app.ouilearn.ui.LocalDesktopLanguage
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.theme.OuiLearnTheme
import app.ouilearn.ui.triage.TriageScreen
import kotlin.test.Test
import kotlin.test.assertTrue

/** On the smallest phone with the largest text, what a page is for stays in reach. */
@OptIn(ExperimentalTestApi::class)
class SmallPhoneTest {
    @Test
    fun theExpressionsKeepTheirSortAndFiltersInSight() = page {
        click("Browse")
        click("Expressions")
        waitFor("Family: All families")
        for (name in listOf("Family: All families", "Kind", "Filters")) {
            val at = onAllNodes(named(name) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
            assertTrue(at.left >= 0f && at.right <= WIDTH && at.width >= 48f, "$name is at $at")
        }
    }

    /** The keyboard takes nearly half of the page. */
    @Test
    fun aListKeepsRoomToWriteOverTheKeyboard() = page(height = 360) {
        click("Browse")
        click("Add a card")
        click("Make cards from a list")
        waitFor("Check the list")
        val field = onAllNodes(hasSetTextAction()).onFirst().fetchSemanticsNode().boundsInRoot
        assertTrue(field.height >= 96f, "the field is at $field")
    }

    /** Four buttons, each with a reminder of what it does, once took the whole page and lay over each other. */
    @Test
    fun easierWordsKeepRoomForTheWord() = easierWords(WIDTH, 640) {
        val buttons = listOf("Learn it", "Not sure", "I know it", "Don’t show again").map { onAllNodes(named(it) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot }
        buttons.zipWithNext { above, below -> assertTrue(below.top >= above.bottom, "$below lies over $above") }
        assertTrue(buttons.last().bottom <= 640f && buttons.first().top >= 260f, "the buttons are at $buttons")
    }

    /** On a tablet they stand two by two, and there is room for what each one does. */
    @Test
    fun easierWordsSayWhatTheButtonsDoOnATablet() = easierWords(800, 1000) { waitFor("First in your new cards") }

    private fun easierWords(width: Int, height: Int, test: DesktopComposeUiTest.() -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false, startLevel = Level.C1) }) { app ->
        runDesktopComposeUiTest(width = width, height = height) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 2f), LocalAppServices provides app.container, LocalDesktopLanguage provides app.languages) {
                    OuiLearnTheme(app.container.settingsState.value!!) { TriageScreen(onClose = {}, onPickWords = {}) }
                }
            }
            waitFor("Learn it")
            test()
        }
    }

    private fun page(height: Int = 640, test: DesktopComposeUiTest.() -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = WIDTH, height = height) {
            setContent { CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 2f)) { Screens(app, launch = null, onLaunchHandled = {}) } }
            test()
        }
    }

    private fun named(text: String) = hasText(text, substring = true) or hasContentDescription(text, substring = true)

    private fun DesktopComposeUiTest.waitFor(text: String) =
        waitUntil(text, timeoutMillis = 30_000) { onAllNodes(named(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun DesktopComposeUiTest.click(text: String) {
        val target = named(text) and hasClickAction()
        waitUntil(text, timeoutMillis = 30_000) { onAllNodes(target).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(target).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private companion object {
        const val WIDTH = 320
    }
}
