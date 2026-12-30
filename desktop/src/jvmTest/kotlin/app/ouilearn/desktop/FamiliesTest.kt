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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The way from a family to its lessons and its practice, and from a lesson or a card back to the family. */
@OptIn(ExperimentalTestApi::class)
class FamiliesTest {
    @Test
    fun aFamilyLeadsToItsPracticeAndKeepsTheTrainersOwnChoices() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        val before = app.container.phraseSetup.choices.value
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            listFamily("Animals")
            waitFor("Family: Animals")
            waitFor("Lessons on this")
            click("Practice")
            waitFor("10\u00A0expressions")
            assertTrue(shows("Animals\u00A0· "))
            click("Change")
            waitFor("Your choice lasts for this visit")
            assertTrue(shows("Family: Animals"))
            click("Family: Animals")
            click("All families")
            waitFor("Family: All families")
            click("Back")
            waitFor("10\u00A0expressions")
            assertFalse(shows("Animals\u00A0· "))
        }
        assertEquals(before, app.container.phraseSetup.choices.value)
    }

    @Test
    fun aLessonDoneLeadsToItsFamily() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runBlocking { app.container.lessonProgress.record("b1-coup", LessonScore(10, 10)) }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            listFamily("With “coup”")
            waitFor("Lessons on this")
            onAllNodes(hasText("Expressions with", substring = true) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            val link = hasText("Expressions: With “coup”")
            waitUntil("the lesson", timeoutMillis = 30_000) { runCatching { onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(link) }.isSuccess }
            assertTrue(shows("Go further"))
            click("Expressions: With “coup”")
            waitFor("Family: With “coup”")
        }
    }

    @Test
    fun aConstructionLeadsToItsLessonsItsGrammarAndItsFamily() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 2400) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            listFamily("Comparing")
            waitFor("Family: Comparing")
            waitFor("Lessons on this")
            click("aussi… que")
            waitFor("Grammar")
            assertTrue(shows("Compare things"))
            click("Constructions: Comparing")
            waitFor("Family: Comparing")
            // Back goes to the card the family was opened from.
            click("Back")
            waitFor("Constructions: Comparing")
            assertTrue(shows("Compare things"))
        }
    }

    /** Its lessons can be read before its cards are, and must not push the count out of sight. */
    @Test
    fun aFamilyOpenedFromAPageStartsAtItsCount() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runBlocking { app.container.content.lessons() }
        runDesktopComposeUiTest(width = 1440, height = 810) {
            setContent { Screens(app, launch = Launch.LookUp("appeler un chat un chat"), onLaunchHandled = {}) }
            click("appeler un chat un chat")
            click("Expressions: Animals")
            waitFor("Lessons on this")
            waitFor("avaler des couleuvres")
            onNode(hasText("Practice") and hasClickAction()).assertIsDisplayed()
        }
    }

    /** From Browse to the list of expressions, with [family] picked in its sheet. */
    private fun DesktopComposeUiTest.listFamily(family: String) {
        click("Browse")
        click("Expressions")
        click("Family: All families")
        waitFor("What it mentions")
        click(family)
    }

    private fun DesktopComposeUiTest.shows(text: String) =
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) { shows(text) }

    private fun DesktopComposeUiTest.click(name: String) {
        // A family's name is said with its count.
        val button = (hasContentDescription(name) or hasText(name) or hasContentDescription("$name, ", substring = true)) and hasClickAction() and !hasSetTextAction()
        waitUntil(name, timeoutMillis = 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        val _ = runCatching { onAllNodes(button).onFirst().performScrollTo() }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }
}
