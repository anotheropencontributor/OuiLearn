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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.data.Settings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Choices in Settings that can't be made, and what they say about it. */
@OptIn(ExperimentalTestApi::class)
class SettingsChoicesTest {
    @Test
    fun theLastCardTypeStaysAndSaysWhy() = settings({ it.copy(types = setOf(EntryType.Word)) }) { app ->
        assertTrue(!shows(WHY))
        click("Word")
        waitFor(WHY)
        assertEquals(setOf(EntryType.Word), runBlocking { app.container.settings.current() }.types)
        click("Expression")
        waitUntil("it goes", 30_000) { !shows(WHY) }
    }

    /** It would set what is set already. */
    @Test
    fun theLevelCheckHasNothingToSetAtTheLearnersOwnLevel() = settings({ it.copy(startLevel = Level.B1) }) {
        click("Not sure? Check your level")
        repeat(2) { click("Yes, next level") }
        click("Start at this level")
        waitForIdle()
        assertTrue(!shows("Set level to B1"))
        click("Close")
        click("Not sure? Check your level")
        click("Start at this level")
        waitFor("Set level to A1")
        assertTrue(shows("Cancel"))
    }

    /** A page for C2 had "Yes, next level" too, with no level after it, and the same result either way. */
    @Test
    fun theLevelCheckEndsWithC1() = settings({ it }) {
        click("Not sure? Check your level")
        repeat(5) { click("Yes, next level") }
        waitFor("Set level to C2")
    }

    private fun settings(change: (Settings) -> Settings, test: DesktopComposeUiTest.(DesktopApp) -> Unit) = withDesktopApp({ change(pastSetup(it).copy(firstDays = false)) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 3000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("What you study")
            test(app)
        }
    }

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, 30_000) { shows(text) }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasText(name) or hasContentDescription(name)) and hasClickAction()
        waitUntil(name, 30_000) { inFront(button).fetchSemanticsNodes().isNotEmpty() }
        inFront(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private companion object {
        const val WHY = "Keep at least one. With none, there would be no new cards."
    }
}
