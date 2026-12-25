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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** *Brouter*, to graze, has a sexual meaning too, which its page only warns about until the learner asks for it. */
@OptIn(ExperimentalTestApi::class)
class ExplicitMeaningsTest {
    @Test
    fun theWarningOpensItsSettingAndBackReturnsToTheWord() = warnedAndShown(width = 412)

    @Test
    fun besideTheListTheWarningDoesTheSame() = warnedAndShown(width = 1440)

    private fun warnedAndShown(width: Int) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = width, height = 915) {
            setContent { Screens(app, launch = Launch.LookUp("brouter"), onLaunchHandled = {}) }
            click("brouter")
            waitFor(WARNING)
            assertFalse(shows(EXPLICIT))

            click(WARNING)
            val switch = hasText("Show explicit meanings") and isToggleable()
            waitUntil("the setting", timeoutMillis = 30_000) { onAllNodes(switch).fetchSemanticsNodes().isNotEmpty() }
            onNode(switch).assertIsOff().performSemanticsAction(SemanticsActions.OnClick)
            waitUntil("the switch on", timeoutMillis = 30_000) { runCatching { onNode(switch).assertIsOn() }.isSuccess }

            click("Back")
            waitFor(EXPLICIT)
            assertTrue(shows("to graze"))
            assertFalse(shows(WARNING))
        }
    }

    /** A page opened from a session would end it, so the notice there leads nowhere. */
    @Test
    fun aSessionOnlySaysThatThereIsOne() = studied(showExplicit = false) {
        waitFor(WARNING)
        assertFalse(shows(EXPLICIT))
        assertEquals(0, onAllNodes(hasText(WARNING) and hasClickAction()).fetchSemanticsNodes().size)
    }

    @Test
    fun aSessionShowsItWithTheAnswerOnly() = studied(showExplicit = true) {
        waitFor(EXPLICIT)
        assertFalse(shows(WARNING))
    }

    private fun studied(showExplicit: Boolean, answer: DesktopComposeUiTest.() -> Unit) =
        withDesktopApp({ pastSetup(it).copy(firstDays = false, showExplicit = showExplicit) }) { app ->
            runBlocking { app.container.study.prioritise("lx-brouter-verb") }
            runDesktopComposeUiTest(width = 412, height = 915) {
                setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
                waitFor("Show answer")
                assertTrue(shows("brouter"))
                assertFalse(shows(WARNING) || shows(EXPLICIT))
                click("Show answer")
                waitFor("to graze")
                answer()
            }
        }

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) { shows(text) }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil(name, timeoutMillis = 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        val _ = runCatching { onAllNodes(button).onLast().performScrollTo() }
        onAllNodes(button).onLast().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private companion object {
        const val WARNING = "This word can also have a vulgar or sexual meaning."
        const val EXPLICIT = "Explicit: (vulgar) to perform cunnilingus"
    }
}
