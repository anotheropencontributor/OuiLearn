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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import app.ouilearn.ui.Launch
import app.ouilearn.ui.MOST_LINKED
import app.ouilearn.ui.platform.commandIsMeta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Going from word to word, there and back. *facile* and *difficile* are each other's opposite, so their pages lead round in a circle. */
@OptIn(ExperimentalTestApi::class)
class LinkedPagesTest {
    @Test
    fun backGoesOnePageAtATimeRoundACircle() = opened {
        circle(1..4)
        for (page in 3 downTo 1) {
            click("Back")
            waitFor(meaning(page))
            assertEquals(page >= 3, shows(LEAVE))
        }
        click("Back")
        waitFor(LIST)
    }

    @Test
    fun fromTheThirdPageOneButtonLeavesThemAll() = opened {
        circle(1..2)
        assertFalse(shows(LEAVE))
        circle(3..5)
        click(LEAVE)
        waitFor(LIST)
        // The next row counts from the start.
        circle(1..2)
        assertFalse(shows(LEAVE))
    }

    @Test
    fun aWordOfAnExampleIsPartOfTheRow() = opened {
        circle(1..3)
        val example = onAllNodes(hasText("C’est une question difficile.")).onFirst()
        example.performScrollTo()
        // Its words can be tapped once the word list is read.
        waitUntil("the word's sheet", timeoutMillis = 30_000) {
            example.performTouchInput { click(Offset(width * 0.38f, height / 2f)) }
            waitForIdle()
            shows("Open the word")
        }
        click("Open the word")
        waitFor("une question")
        assertTrue(shows(LEAVE))
        click("Back")
        waitFor(meaning(3))
        // The word's sheet doesn't come back with the page.
        assertFalse(shows("Open the word"))
        click(LEAVE)
        waitFor(LIST)
    }

    @Test
    fun aLongRowKeepsItsLastPagesAndItsStart() = opened {
        circle(1..MOST_LINKED + 5)
        val last = MOST_LINKED + 5
        // The page in front took the place of the ones before it past the limit.
        click("Back")
        waitFor(meaning(MOST_LINKED - 1))
        circle(MOST_LINKED..last)
        click(LEAVE)
        waitFor(LIST)
    }

    /** A search opened over the row starts one of its own, and leaving that one leads back to the first. */
    @Test
    fun aSearchOverTheRowGoesBackToIt() = opened {
        circle(1..3)
        command(Key.K)
        onAllNodes(hasSetTextAction()).onFirst().performTextInput("complexe")
        click("complexe")
        waitFor("complex, complicated")
        assertFalse(shows(LEAVE))
        click("compliqué")
        waitFor("complicated, intricate, convoluted")
        click("difficile")
        waitFor(meaning(1))
        click(LEAVE)
        waitFor(LIST)
        click("Back")
        waitFor(meaning(3))
        assertTrue(shows(LEAVE))
        click("Back")
        waitFor(meaning(2))
        assertFalse(shows(LEAVE))
    }

    /** A tab keeps its row while another tab is open. */
    @Test
    fun aRowWaitsInItsTab() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Search words, lessons, and texts")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("difficile")
            // The first opens beside the list.
            circle(1..4)
            assertTrue(shows(LEAVE))
            command(Key.Two)
            waitUntil("Learn", timeoutMillis = 30_000) { !shows(LEAVE) }
            command(Key.Three)
            waitFor(meaning(4))
            waitFor(LEAVE)
            click("Back")
            waitFor(meaning(3))
            click("facile")
            waitFor(LEAVE)
            click(LEAVE)
            waitFor(LIST)
            // The word the row began on is still beside its list.
            waitFor(meaning(1))
        }
    }

    /** A note on a word is typed as the learner leaves, on a page that is open twice. */
    @Test
    fun aHalfTypedNoteIsKeptOnEveryWayOut() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        fun note() = runBlocking { app.container.deck.notesFor(listOf("lx-difficile-adj")).values.singleOrNull() }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.LookUp("difficile"), onLaunchHandled = {}) }
            waitFor(LIST)
            circle(1..3)
            click("Add a note")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("comme difficult")
            click(LEAVE)
            waitFor(LIST)
            waitUntil("the note", timeoutMillis = 30_000) { note() == "comme difficult" }
            circle(1..3)
            click("Edit note")
            onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("deux f")
            click("Back")
            click("Back")
            waitFor("deux f")
            assertEquals("deux f", note())
        }
    }

    /** A session waits at the same card, with its answer still shown. */
    @Test
    fun theRowLeadsBackToTheSessionItBeganIn() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runBlocking { app.container.study.prioritise("lx-difficile-adj") }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
            click("Show answer")
            waitFor(GRADE)
            click("More options")
            click("Open full entry")
            waitFor("Add a note")
            circle(2..3)
            click(LEAVE)
            waitFor(GRADE)
            waitFor(meaning(1))
        }
    }

    private fun DesktopComposeUiTest.command(key: Key) {
        onRoot().performKeyInput { withKeyDown(if (commandIsMeta()) Key.MetaLeft else Key.CtrlLeft) { pressKey(key) } }
        waitForIdle()
    }

    /** Opens the pages numbered [pages]: the odd ones are *difficile*, from the list first, the even ones *facile*. */
    private fun DesktopComposeUiTest.circle(pages: IntRange) = pages.forEach {
        click(if (it % 2 == 1) "difficile" else "facile")
        waitFor(meaning(it))
    }

    private fun meaning(page: Int) = if (page % 2 == 1) "choosy, fussy, picky" else "easy, simple"

    private fun opened(test: DesktopComposeUiTest.() -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.LookUp("difficile"), onLaunchHandled = {}) }
            waitFor(LIST)
            test()
        }
    }

    private fun DesktopComposeUiTest.shows(text: String) =
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) { shows(text) }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil(name, timeoutMillis = 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        val _ = runCatching { onAllNodes(button).onFirst().performScrollTo() }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private companion object {
        const val LEAVE = "Back to where you started"

        /** One of the grades a session offers once the answer shows. */
        const val GRADE = "Again, comes back in 1 minute"

        /** The search field of the list the row starts on. */
        const val LIST = "Clear search"
    }
}
