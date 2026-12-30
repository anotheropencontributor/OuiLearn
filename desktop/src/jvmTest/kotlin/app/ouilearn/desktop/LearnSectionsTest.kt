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

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.data.Settings
import app.ouilearn.ui.phrasebook.LearnSection
import app.ouilearn.ui.phrasebook.learnTab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/** Learn's three sections: their order, and the one it opens on. */
@OptIn(ExperimentalTestApi::class)
class LearnSectionsTest {
    /** The names are stored and in backups. A new one is fine, and none may change. */
    @Test
    fun practiceComesFirstAndEachSectionIsStoredByItsName() {
        assertEquals(listOf("Practice", "Lessons", "Reading"), LearnSection.entries.map { it.name })
        assertEquals(LearnSection.Practice.ordinal, learnTab(null))
        assertEquals(LearnSection.Practice.ordinal, learnTab(Settings()))
        assertEquals(LearnSection.Practice.ordinal, learnTab(Settings(learnSection = "From a later version")))
        for (section in LearnSection.entries) assertEquals(section.ordinal, learnTab(Settings(learnSection = section.name)))
    }

    @Test
    fun learnOpensOnPracticeAndThenWhereItWasLeft() = withDesktopApp({ pastSetup(it) }) { app ->
        for (width in listOf(412, 1366)) {
            runBlocking { app.container.settings.update { it.copy(learnSection = null) } }
            open(width, app) {
                click("Learn")
                waitForSelected("Practice")
                val across = listOf("Practice", "Lessons", "Reading").map { onAllNodes(section(it)).onFirst().fetchSemanticsNode().boundsInRoot.left }
                assertEquals(across.sorted(), across)
                click("Lessons")
                waitFor("Next lesson")
                waitUntil("it is stored", 30_000) { runBlocking { app.container.settings.current() }.learnSection == "Lessons" }
            }
            // Everything on the screen is new, as after a restart.
            open(width, app) {
                click("Learn")
                waitForSelected("Lessons")
                waitFor("Next lesson")
            }
        }
    }

    private fun open(width: Int, app: DesktopApp, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = width, height = 900) {
        setContent { Screens(app, launch = null, onLaunchHandled = {}) }
        test()
    }

    private fun section(name: String): SemanticsMatcher =
        (hasText(name) or hasContentDescription(name)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun DesktopComposeUiTest.waitForSelected(name: String) =
        waitUntil("$name is open", 30_000) { onAllNodes(section(name) and isSelected()).fetchSemanticsNodes().isNotEmpty() }

    private fun DesktopComposeUiTest.waitFor(text: String) =
        waitUntil(text, 30_000) { onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasText(name) or hasContentDescription(name)) and hasClickAction()
        waitUntil(name, 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(button).onFirst().performClick()
    }
}
