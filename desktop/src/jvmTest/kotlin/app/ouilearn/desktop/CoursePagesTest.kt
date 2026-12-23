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
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.Launch
import java.awt.datatransfer.DataFlavor
import java.nio.file.Files
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout

/** A routine that changes from week to week in the whole app: pasted, corrected, kept, changed, used, and sent again. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class CoursePagesTest {
    private val DesktopApp.courses get() = runBlocking { container.courses.all() }
    private val DesktopApp.course get() = courses.single().course
    private val DesktopApp.settings get() = runBlocking { container.settings.current() }

    private val message = """
        Bonjour, here is the winter.

        OuiLearn-routine:2:
        course | French 102
        week 1 | | Daily life
        every day | flashcards
        Mon Wed | conjugation | Present | 10
        from Tue | lesson | a2-routine | Describe your day
        week 2 | | The past
        every day | flashcards
        Tue Thu | topic | food | 10
        week 3 | | A week off
        :end
    """.trimIndent()

    private val wrong = message.replace("a2-routine", "a2-rutine").replace("| food", "| restaurants")

    @Test
    fun theErrorsAreShownCopiedAndLeftOut() = withApp { app ->
        val clipboard = HeldText()
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { CompositionLocalProvider(LocalClipboard provides clipboard) { Screens(app, launch = null, onLaunchHandled = {}) } }
            paste(wrong)
            waitFor("2 things to correct")
            waitFor("Line 6")
            waitFor("from Tue | lesson | a2-rutine | Describe your day")
            waitFor("No lesson has the name a2-rutine. The closest is:")
            waitFor("What the rest says")
            // A week can be opened only once something is kept.
            assertTrue(onAllNodes(hasText("Week 1: Daily life") and hasClickAction()).fetchSemanticsNodes().isEmpty())
            assertTrue(!shows("Use week 1"))
            click("Copy the errors")
            val copied = clipboard.nativeClipboard.getData(DataFlavor.stringFlavor) as String
            for (part in listOf("Line 1 is “OuiLearn-routine:2:”", "Line 6: from Tue | lesson | a2-rutine", "a2-routine (Describe your day)", "food (Food and cooking)", "send the whole routine again")) assertTrue(part in copied, copied)
            assertEquals(emptyList(), app.courses)

            click("Leave them out")
            waitFor("2 steps, 1 line left out")
            click("Use week 1")
            waitFor("Routine changed")
            waitUntil { app.settings.routine.week == 1 }
            assertEquals(listOf(RoutineKind.Reviews, RoutineKind.Conjugation), app.settings.routine.items.map { it.kind })
            assertEquals(listOf(1, 2, 3), app.course.weeks.map { it.number })
            click("Undo")
            waitUntil { app.settings.routine.week == null && app.courses.isEmpty() }
        }
    }

    @Test
    fun pasteAgainAndCloseLeadBackToThePaste() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(wrong), onLaunchHandled = {}) }
            waitFor("2 things to correct")
            click("Paste again")
            write("The message", message)
            click("Show the routine")
            waitFor("Use week 1")
            click("Save for later")
            waitFor("My routines")
            waitFor("3 weeks")
            waitUntil { app.courses.size == 1 }
            assertEquals(null, app.settings.routine.week)
            click("French 102")
            click("Week 2: The past")
            waitFor("The past")
            click("Back")
            waitFor("3 weeks. Open a week to see its steps or change them.")
        }
    }

    @Test
    fun aWidePageCorrectsTheLinesBesideTheErrors() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 1000) {
            setContent { Screens(app, launch = Launch.Received(wrong), onLaunchHandled = {}) }
            waitFor("Line 6")
            waitFor("Week 1: Daily life")
            onAllNodes(hasText("Check again") and hasClickAction()).onFirst().assertIsNotEnabled()
            write("The message", wrong.replace("a2-rutine", "a2-routine"))
            // What is wrong stays until the message is checked again.
            waitFor("2 things to correct")
            click("Check again")
            waitFor("1 thing to correct")
            write("The message", message)
            click("Check again")
            click("Week 2: The past")
            // The page of the week has the others beside it, with one of its steps.
            waitFor("Week 1: Daily life")
            click("Food and cooking")
            click("Increase, Words")
            waitUntil { app.course.week(2)!!.items.last().target == 15 }
            click("Week 1: Daily life")
            click("Add a step")
            click("Le or la?")
            waitUntil { app.course.week(1)!!.items.size == 4 }
            click("Remove this step")
            waitUntil { app.course.week(1)!!.items.size == 3 }
        }
    }

    @Test
    fun aWeekIsADraftToChangeUseAndSend() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(message), onLaunchHandled = {}) }
            click("Week 1: Daily life")
            waitFor("Saved in My routines")
            waitFor("French 102")
            click("Describe your day")
            waitFor("Week 1 of “French 102”")
            click("Friday")
            click("Do it again if it’s already finished")
            waitUntil { app.course.week(1)!!.items.last().let { it.days == setOf(5) && it.again } }
            click("Back")
            waitFor("From Friday")
            click("Flashcards")
            // The daily goal is each learner's own.
            waitFor("Everyone who uses this week keeps their own daily goal and number of new cards.")
            assertTrue(!shows("How much"))
            click("Back")
            click("Add a step")
            click("One text")
            waitUntil { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("mot sur le")
            click("Un mot sur le frigo")
            waitUntil { app.course.week(1)!!.items.size == 4 }
            click("Remove this step")
            waitUntil { app.course.week(1)!!.items.size == 3 }
            click("Undo")
            waitUntil { app.course.week(1)!!.items.size == 4 }
            waitFor("Daily life")
            click("More options")
            click("Change the subject")
            write("What the week is about", "Mornings")
            click("Save")
            waitFor("Mornings")
            // Nothing of the draft is in use until the learner says so.
            assertEquals(null, app.settings.routine.week)
            click("Use week 1")
            waitFor("Week 1 is in use.")
            waitUntil { app.settings.routine.week == 1 }
            assertEquals(4, app.settings.routine.items.size)
            click("More options")
            click("Share this week")
            waitUntil(timeoutMillis = 15_000) { texts().any { "OuiLearn-routine:2:" in it } }
            val sent = texts().single { "OuiLearn-routine:2:" in it }
            assertTrue(sent.startsWith("French 102\nWeek 1: Mornings\n"), sent)
            for (line in listOf("week 1 | Mornings", "from Fri | lesson | a2-routine | Describe your day | again", ":end")) assertTrue(line in sent, sent)
            assertTrue("week 2" !in sent, sent)
            click("Back")
            click("Back")
            waitFor("3 weeks. Open a week to see its steps or change them.")
            waitFor("In use")
        }
    }

    @Test
    fun theSameNameTakesThePlaceOfTheSameWeeks() = withApp { app ->
        runBlocking { app.container.courses.arriving(message)!!.let { app.container.courses.keep(it.read.course!!) } }
        val later = message.replace("week 2 | | The past", "week 2 | | The past again").replace("week 1 | | Daily life\nevery day | flashcards\nMon Wed | conjugation | Present | 10\nfrom Tue | lesson | a2-routine | Describe your day\n", "").replace("week 3 | | A week off\n", "")
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(later), onLaunchHandled = {}) }
            waitFor("You already have a routine with this name. These weeks replace the same weeks in it, and the others stay.")
            click("Save for later")
            waitUntil { app.course.week(2)?.about == "The past again" }
            waitFor("My routines")
            assertEquals(listOf(1, 2, 3), app.course.weeks.map { it.number })
        }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(later), onLaunchHandled = {}) }
            waitFor("You already have this routine.")
            assertTrue(!shows("Save for later"))
        }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(message), onLaunchHandled = {}) }
            click("Keep both")
            click("Save for later")
            waitUntil { app.courses.size == 2 }
            waitFor("My routines")
        }
    }

    @Test
    fun theRoutinePageLeadsToTheNextWeek() = withApp { app ->
        val monday = runBlocking { app.container.routine.now()!!.today }.let { it - Routine.isoDayOf(it) + 1 }
        val dated = CourseWeek(1, monday - 7, "Before", listOf(RoutineItem(RoutineKind.LeOuLa, 5, days = Routine.ALL_DAYS)))
        val course = Course("French 102", listOf(dated, dated.copy(number = 2, start = monday, about = "Now")))
        val id = runBlocking { app.container.courses.keep(course).id }
        runBlocking { app.container.routines.use(dated.toUse(course.name, id)) }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitUntil { texts().any { it.startsWith("Week 2 has started") } }
            click("Settings")
            click("Routine")
            waitFor("Week 1: Before")
            waitFor("Week 2 has started")
            click("Use week 2")
            waitUntil { app.settings.routine.week == 2 }
            waitFor("Week 2: Now")
            waitUntil { !shows("Week 2 has started") }
            // The course has the first week, so it isn't kept a second time.
            assertTrue(app.settings.savedRoutines.none { it.course == id })
            click("Week 2: Now")
            click("More options")
            click("Delete")
            waitFor("Routine deleted")
            waitUntil { app.courses.isEmpty() }
            assertEquals(2, app.settings.routine.week)
            click("Undo")
            waitUntil { app.courses.size == 1 }
        }
    }

    @Test
    fun aWeekWithItsLessonsDoneOffersOnlyOneThatHasCome() = withApp { app ->
        val monday = runBlocking { app.container.routine.now()!!.today }.let { it - Routine.isoDayOf(it) + 1 }
        val lesson = RoutineItem(RoutineKind.NamedLesson, of = "a2-went")
        val week = CourseWeek(1, monday, "Now", listOf(RoutineItem(RoutineKind.LeOuLa, 5, days = Routine.ALL_DAYS), lesson))
        val dated = Course("Dated", listOf(week, week.copy(number = 2, start = monday + 7)))
        val undated = Course("Undated", dated.weeks.map { it.copy(start = null) })
        val ids = runBlocking {
            app.container.lessonProgress.mark("a2-went", true)
            listOf(dated, undated).map { app.container.courses.keep(it).id }
        }
        val finished = "You have finished every lesson and text in this week."
        runBlocking { app.container.routines.use(dated.weeks[0].toUse("Dated", ids[0])) }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            waitFor("Week 1: Now")
            waitUntil { texts().any { it.endsWith("finished") } }
            assertTrue(!shows(finished) && !shows("Carry on with the rest"))
            runBlocking { app.container.routines.use(undated.weeks[0].toUse("Undated", ids[1])) }
            waitFor(finished)
            click("Use week 2")
            waitUntil { app.settings.routine.week == 2 }
            waitFor("You have finished every lesson and text in this routine.")
        }
    }

    /** A clipboard apart from the computer's. */
    private class HeldText : Clipboard {
        @Suppress("OVERRIDE_DEPRECATION")
        override val nativeClipboard = java.awt.datatransfer.Clipboard("test")
        override suspend fun getClipEntry(): ClipEntry? = null
        override suspend fun setClipEntry(clipEntry: ClipEntry?) = Unit
    }

    private fun DesktopComposeUiTest.paste(message: String) {
        click("Settings")
        click("Routine")
        click("Change")
        click("Paste a routine")
        write("The message", message)
        click("Show the routine")
    }

    private fun DesktopComposeUiTest.write(field: String, text: String) {
        val node = hasText(field) and hasSetTextAction()
        waitUntil("“$field” can be written in", 30_000) { onAllNodes(node).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(node).onFirst().performTextReplacement(text)
        waitForIdle()
    }

    private fun DesktopComposeUiTest.texts(): List<String> =
        onAllNodes(hasText("", substring = true)).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } }

    private fun DesktopComposeUiTest.waitFor(text: String) =
        try {
            waitUntil("“$text” shows", 15_000) { shows(text) }
        } catch (e: Throwable) {
            throw AssertionError("“$text” doesn’t show. Shown: ${texts()}", e)
        }

    private fun DesktopComposeUiTest.shows(text: String): Boolean =
        onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitUntil(condition: () -> Boolean) = waitUntil(timeoutMillis = 10_000, condition = condition)

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil("“$name” can be clicked", 15_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) {
        // Past setup the pages have a lifecycle, which checks that it is on the main thread; the
        // test runs its composition off the Swing thread.
        Dispatchers.setMain(InPlace)
        val before = Locale.getDefault()
        val app = DesktopApp(Files.createTempDirectory("ouilearn").toFile(), "test")
        try {
            app.languages.defaultOnFirstSetup()
            app.languages.setLanguage(AppLanguage.English)
            app.languages.setEnglish(EnglishChoice.UK) {}
            app.start()
            runBlocking {
                withTimeout(180_000) { app.container.deckReady.first { it } }
                app.container.settings.update { it.copy(onboarded = true, tutorialSeen = true, animations = false, firstDays = false) }
            }
            test(app)
        } finally {
            // The page just left may still have a query running on another thread, and SQLite
            // crashes the whole test run when its database closes under one.
            Thread.sleep(500)
            app.container.close()
            Locale.setDefault(before)
            Dispatchers.resetMain()
        }
    }
}
