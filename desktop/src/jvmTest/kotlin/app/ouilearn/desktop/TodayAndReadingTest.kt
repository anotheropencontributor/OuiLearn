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
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.ReadingPosition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Today, the texts, and the topics together: each way from one to the other, and what is kept on the way. */
@OptIn(ExperimentalTestApi::class)
class TodayAndReadingTest {
    /** A tab keeps the page it was left on, so the same text can be open in Learn and from Today. */
    @Test
    fun aTextReadOnFromTodayIsAtThatPlaceInLearnToo() = withApp { app ->
        app.container.readingPositions.save(NECKLACE, ReadingPosition(page = 1))
        fun place() = app.container.readingPositions.of(NECKLACE)
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Reading")
            click("Continue")
            waitFor("Page 2 of 5")
            click("Today")
            click("La Parure", substring = true)
            click("4. ", substring = true)
            waitFor("Page 4 of 5")
            click("Today")
            waitFor("Something else")
            assertEquals(ReadingPosition(page = 3), place())
            click("Learn")
            waitFor("Page 4 of 5")
            assertEquals(ReadingPosition(page = 3), place())

            // The other way round as well, on the same page and with nothing kept once it is read.
            click("Today")
            waitFor("Something else")
            app.container.readingPositions.save(NECKLACE, ReadingPosition(page = 3, paragraph = 6))
            click("Learn")
            waitFor("Page 4 of 5")
            waitForIdle()
            assertEquals(ReadingPosition(page = 3, paragraph = 6), place())
            click("Today")
            waitFor("Something else")
            app.container.readingPositions.forget(NECKLACE)
            click("Learn")
            waitFor("Page 4 of 5")
            waitForIdle()
            assertNull(place())
            click("2. ", substring = true)
            waitFor("Page 2 of 5")
            assertEquals(ReadingPosition(page = 1), place())
        }
    }

    /** Only another lesson, or finishing it, takes the place of a lesson left halfway. */
    @Test
    fun aLessonLeftHalfwayStaysOnTodayWhateverIsOpenedNext() = withApp { app ->
        val finished = runBlocking { app.container.content.lessons().lessons.first { it.id == "a1-counting" } }
        app.container.lessonProgress.mark(finished.id, true)
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Start the lesson")
            click("Back")
            waitFor("Not finished yet", "Something else")
            val left = app.container.lastActivity.leftLesson()
            assertTrue(left != null && left.id != finished.id)

            for (tile in listOf("My notes", "Le or la?", "Conjugation")) {
                click(tile)
                click("Back")
                waitFor("Not finished yet", "Something else")
            }
            click("Learn")
            click("Lessons")
            click("Show the finished lesson")
            click(finished.title)
            click("Back")
            click("Reading")
            click("Read it")
            waitFor("Show the English")
            click("Back")
            click("Today")
            waitFor("Not finished yet", "Something else")
            assertEquals(left, app.container.lastActivity.leftLesson())
        }
    }

    /** The lesson on a tense, opened from a question, is there to read its rule. */
    @Test
    fun lookingUpATenseKeepsTheLessonLeftHalfway() = withApp { app ->
        app.container.lastActivity.record(ActivityKind.Lesson, "a1-greetings")
        val left = app.container.lastActivity.leftLesson()
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Not finished yet", "Something else")
            click("Conjugation")
            click("Start")
            click("Type the answers instead")
            click("Show answer")
            click("See the lesson on this tense")
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("See the lesson on this tense", substring = true)).fetchSemanticsNodes().isEmpty() }
            waitForIdle()
            click("Back")
            waitFor("See the lesson on this tense")
            assertEquals(left, app.container.lastActivity.leftLesson())
        }
    }

    /** Learn comes back with the page it was left on, which covered the one the link names. */
    @Test
    fun thePracticePageOpensWhateverLearnWasLeftOn() = withApp { app ->
        app.container.readingPositions.save(NECKLACE, ReadingPosition(page = 1))
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Reading")
            click("Continue")
            waitFor("Page 2 of 5")
            click("Today")
            click("Search")
            search("practice")
            click("Practice")
            waitFor("A text read aloud, one paragraph at a time")

            // A half-written card is still there, though.
            click("Search")
            search("zzzz")
            click("Add it as my own card")
            waitFor("Save")
            search("dépanneur")
            click("Today")
            click("Search")
            search("practice")
            click("Practice")
            waitFor("dépanneur")
        }
    }

    /** The gap under a paragraph is still in view once the next one is at the top. */
    @Test
    fun openingATextKeepsThePlaceItWasLeftAt() = withApp { app ->
        val left = ReadingPosition(page = 1, paragraph = 5)
        for ((width, height) in listOf(1440 to 900, 412 to 915)) {
            app.container.readingPositions.save(NECKLACE, left)
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                if (width > height) click("La Parure", substring = true) else click("Keep reading")
                waitFor("Show the English")
                waitForIdle()
                assertEquals(left, app.container.readingPositions.of(NECKLACE), "$width × $height")
            }
        }
    }

    private fun DesktopComposeUiTest.search(text: String) {
        waitUntil(timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(text)
    }

    private fun DesktopComposeUiTest.waitFor(vararg texts: String) = waitUntil(timeoutMillis = 30_000) {
        texts.all { onAllNodes(hasText(it, substring = true) or hasContentDescription(it)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun DesktopComposeUiTest.click(name: String, substring: Boolean = false) {
        val button = (hasContentDescription(name) or hasText(name, substring)) and hasClickAction() and !hasSetTextAction()
        fun shown() = onAllNodes(button).fetchSemanticsNodes().isNotEmpty()
        waitUntil(timeoutMillis = 30_000) {
            if (!shown()) { val _ = runCatching { onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(button) } }
            shown()
        }
        // Not a tap at a place: Today still fills in, which can move the button away in between.
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }, test = test)

    private companion object {
        /** « La Parure », by Maupassant. */
        const val NECKLACE = "la-parure"
    }
}
