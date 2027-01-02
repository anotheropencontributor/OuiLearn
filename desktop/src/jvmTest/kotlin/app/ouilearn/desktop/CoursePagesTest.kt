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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.Rating
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** A routine that changes from week to week in the whole app: pasted, corrected, kept, changed, used, and sent again. */
@OptIn(ExperimentalTestApi::class)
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
            val copied = clipboard.text
            for (part in listOf("Line 1 is “OuiLearn-routine:2:”", "Line 6: from Tue | lesson | a2-rutine", "a2-routine (Describe your day)", "food (Food and cooking)", "send the whole routine again")) assertTrue(part in copied, copied)
            assertEquals(emptyList(), app.courses)

            click("Leave them out")
            waitFor("2 steps, 1 line left out")
            click("Use week 1")
            waitFor("Routine changed")
            waitFor { app.settings.routine.week == 1 }
            assertEquals(listOf(RoutineKind.Reviews, RoutineKind.Conjugation), app.settings.routine.items.map { it.kind })
            assertEquals(listOf(1, 2, 3), app.course.weeks.map { it.number })
            click("Undo")
            waitFor { app.settings.routine.week == null && app.courses.isEmpty() }
        }
    }

    /** The app has read no lesson or text yet, so it takes a moment to know what the routine asks for. */
    @Test
    fun aSharedRoutineNeverShowsThePageToPasteOne() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(message), onLaunchHandled = {}) }
            waitFor {
                assertTrue(!shows("Paste a routine"))
                shows("Use week 1")
            }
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
            waitFor { app.courses.size == 1 }
            assertEquals(null, app.settings.routine.week)
            click("French 102")
            click("Week 2: The past")
            waitFor("The past")
            click("Back")
            waitFor("Open a week to see its steps or change them.")
        }
    }

    /** The offer to undo saving a routine stays on the page that says so. The pages of its weeks close when the routine goes in another way. */
    @Test
    fun aPageOfAWeekClosesWhenTheRoutineGoes() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(message), onLaunchHandled = {}) }
            for (page in listOf("Add a step", "Conjugation")) {
                if (page == "Conjugation") {
                    click("Paste a routine")
                    write("The message", message)
                    click("Show the routine")
                }
                click("Save for later")
                waitFor { app.courses.size == 1 }
                click("French 102")
                click("Week 1: Daily life")
                click(page)
                if (page == "Add a step") click("Close")
                waitFor { !shows("Undo") }
                runBlocking { app.container.courses.delete(app.container.courses.all().single().id) }
                waitFor("Paste a routine")
                assertEquals(emptyList(), app.courses)
            }
        }
    }

    /** Texts can come with a routine, which are far longer than the routine is. */
    @Test
    fun aLongMessageOpensBesideItsErrors() = withApp { app ->
        runDesktopComposeUiTest(width = 2_880, height = 2_000) {
            val long = wrong + "\n\n" + "Il pleut.\n".repeat(10_000)
            setContent { CompositionLocalProvider(LocalDensity provides Density(2f)) { Screens(app, launch = Launch.Received(long), onLaunchHandled = {}) } }
            waitFor("1 thing to correct")
            waitFor("The message")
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
            waitFor { app.course.week(2)!!.items.last().target == 15 }
            click("Week 1: Daily life")
            click("Add a step")
            click("Le or la?")
            click("Increase, Right answers")
            waitFor("30")
            assertEquals(3, app.course.week(1)!!.items.size)
            click("Save")
            waitFor { app.course.week(1)!!.items.last().let { it.kind == RoutineKind.LeOuLa && it.target == 30 } }
            click("Le or la?")
            click("Remove this step")
            waitFor { app.course.week(1)!!.items.size == 3 }
        }
    }

    @Test
    fun onAWidePageBackFromAddAStepShowsTheWeekAgain() = withApp { app ->
        runBlocking { app.container.courses.arriving(message)!!.let { app.container.courses.keep(it.read.course!!) } }
        runDesktopComposeUiTest(width = 1440, height = 1000) {
            // The app's window sends Esc here, and a test has no window.
            val back = DirectNavigationEventInput()
            setContent {
                val dispatcher = LocalNavigationEventDispatcherOwner.current!!.navigationEventDispatcher
                DisposableEffect(dispatcher) {
                    dispatcher.addInput(back)
                    onDispose { dispatcher.removeInput(back) }
                }
                Screens(app, launch = null, onLaunchHandled = {})
            }
            click("Settings")
            click("Routine")
            click("Change")
            click("French 102")
            click("Week 1: Daily life")
            click("Add a step")
            click("One text")
            waitFor { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            runOnIdle { back.backCompleted() }
            waitFor("Le or la?")
            runOnIdle { back.backCompleted() }
            waitFor("Week 2: The past")
            waitFor("Describe your day")
        }
    }

    /** Its lesson can be looked at before the step is saved. */
    @Test
    fun aNewStepOutlivesALookAtItsLesson() = withApp { app ->
        runBlocking { app.container.courses.arriving(message)!!.let { app.container.courses.keep(it.read.course!!) } }
        runDesktopComposeUiTest(width = 1440, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            click("French 102")
            click("Week 1: Daily life")
            click("Add a step")
            click("One lesson")
            click("Introduce yourself")
            click("Friday")
            click("Open the lesson")
            waitFor { !shows("Open the lesson") }
            click("Back")
            waitFor("Open the lesson")
            assertEquals(3, app.course.week(1)!!.items.size)
            click("Save")
            waitFor { app.course.week(1)!!.items.size == 4 }
            app.course.week(1)!!.items.last().let { assertTrue(it.of == "a1-introduce" && it.days == setOf(5), "$it") }
        }
    }

    /** A foldable closed half-way, and opened again. */
    @Test
    fun aNewStepOfAWeekOutlivesAFold() = withApp { app ->
        runBlocking { app.container.courses.arriving(message)!!.let { app.container.courses.keep(it.read.course!!) } }
        runDesktopComposeUiTest(width = 1440, height = 1600) {
            var width by mutableStateOf(1440.dp)
            setContent { Box(Modifier.width(width).fillMaxHeight()) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("Settings")
            click("Routine")
            click("Change")
            click("French 102")
            click("Week 1: Daily life")
            click("Add a step")
            click("Le or la?")
            click("Increase, Right answers")
            waitFor("30")
            for (now in listOf(412.dp, 1440.dp, 412.dp)) {
                width = now
                waitForIdle()
                waitFor("30")
            }
            click("Save")
            waitFor { app.course.week(1)!!.items.last().let { it.kind == RoutineKind.LeOuLa && it.target == 30 } }
        }
    }

    /** On a wide page with a step beside its week, Esc closes the step first, and only then leaves the weeks. */
    @Test
    fun escClosesTheStepBesideAWeekFirst() = withApp { app ->
        runBlocking { app.container.courses.arriving(message)!!.let { app.container.courses.keep(it.read.course!!) } }
        runDesktopComposeUiTest(width = 1440, height = 1000) {
            val back = DirectNavigationEventInput()
            setContent {
                val dispatcher = LocalNavigationEventDispatcherOwner.current!!.navigationEventDispatcher
                DisposableEffect(dispatcher) {
                    dispatcher.addInput(back)
                    onDispose { dispatcher.removeInput(back) }
                }
                Screens(app, launch = null, onLaunchHandled = {})
            }
            click("Settings")
            click("Routine")
            click("Change")
            click("French 102")
            click("Week 1: Daily life")
            click("Describe your day")
            fun open() = onAllNodes(hasContentDescription("Remove this step")).fetchSemanticsNodes().isNotEmpty()
            waitFor { open() }
            runOnIdle { back.backCompleted() }
            waitFor { !open() }
            waitFor("Week 2: The past")
            runOnIdle { back.backCompleted() }
            waitFor { !shows("Week 2: The past") }
        }
    }

    /** Strict accents is about typed answers, and the search has a setting of its own. */
    @Test
    fun theSearchForAStepFollowsTheSearchsOwnAccents() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(strictAccents = true) } }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(message), onLaunchHandled = {}) }
            click("Week 1: Daily life")
            click("Add a step")
            click("One text")
            waitFor { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("laitiere")
            waitFor { texts().any { it.startsWith("La laitière") } }
            runBlocking { app.container.settings.update { it.copy(strictAccents = false, strictAccentsSearch = true) } }
            waitFor { texts().none { it.startsWith("La laitière") } }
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
            waitFor { app.course.week(1)!!.items.last().let { it.days == setOf(5) && it.again } }
            click("Back")
            waitFor("From Friday")
            click("Flashcards")
            // The daily goal is each learner's own.
            waitFor("Everyone who uses this week keeps their own daily goal and number of new cards.")
            assertTrue(!shows("How much"))
            click("Back")
            click("Add a step")
            click("One text")
            waitFor { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("mot sur le")
            click("Un mot sur le frigo")
            waitFor("Week 1 of “French 102”")
            click("Friday")
            click("Read it again if it’s already read")
            click("Save")
            waitFor { app.course.week(1)!!.items.size == 4 }
            app.course.week(1)!!.items.last().let { assertTrue(it.days == setOf(5) && it.again, "$it") }
            click("Un mot sur le frigo")
            click("Remove this step")
            waitFor { app.course.week(1)!!.items.size == 3 }
            // Before this shows, Undo is still the one for saving the routine.
            waitFor("Step removed")
            click("Undo")
            waitFor { app.course.week(1)!!.items.size == 4 }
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
            waitFor { app.settings.routine.week == 1 }
            assertEquals(4, app.settings.routine.items.size)
            click("More options")
            click("Share this week")
            waitUntil(timeoutMillis = 30_000) { texts().any { "OuiLearn-routine:2:" in it } }
            val sent = texts().single { "OuiLearn-routine:2:" in it }
            assertTrue(sent.startsWith("French 102\nWeek 1: Mornings\n"), sent)
            for (line in listOf("week 1 | Mornings", "from Fri | lesson | a2-routine | Describe your day | again", ":end")) assertTrue(line in sent, sent)
            assertTrue("week 2" !in sent, sent)
            click("Close")
            click("Back")
            waitFor("Open a week to see its steps or change them.")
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
            waitFor { app.course.week(2)?.about == "The past again" }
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
            waitFor { app.courses.size == 2 }
            waitFor("My routines")
        }
    }

    /** A student in week 2 gets a correction to week 1, which has gone by. It is kept, and nothing sends them back. */
    @Test
    fun aCorrectionToAnotherWeekIsOnlySaved() = withApp { app ->
        keep(app, 2)
        val before = app.settings.routine
        val first = message.replace("Daily life", "Daily routine").replace("week 2 | | The past\nevery day | flashcards\nTue Thu | topic | food | 10\nweek 3 | | A week off\n", "")
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(first), onLaunchHandled = {}) }
            waitFor("Save for later")
            assertTrue(!shows("Use week 1"))
            click("Save for later")
            waitFor { app.abouts == listOf("Daily routine", "The past", "A week off") }
            assertEquals(before, app.settings.routine)
        }
    }

    /** The message above as it is kept, with the learner in its week [number]. */
    private fun keep(app: DesktopApp, number: Int) = runBlocking {
        val id = app.container.courses.arriving(message)!!.let { app.container.courses.keep(it.read.course!!).id }
        app.container.routines.use(app.course.week(number)!!.toUse(app.course.name, id))
    }

    private val DesktopApp.abouts get() = course.weeks.map { it.about }

    /** Presses [text] in a menu a second time before the menu has gone. */
    private fun DesktopComposeUiTest.clickTwice(text: String) {
        waitFor(text)
        val press = onNode(hasText(text) and hasClickAction()).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        runOnUiThread { repeat(2) { press() } }
        waitForIdle()
    }

    @Test
    fun weeksAreAddedMovedAndRemovedOnAPhone() = withApp { app ->
        keep(app, 2)
        val kept = app.course
        val routine = app.settings.routine
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Week 2: The past")
            // A new week opens, ready for its first step.
            waitFor("Add a week")
            click("Add a week")
            waitFor("Week 4")
            waitFor("Add a step")
            click("Back")
            click("Undo")
            waitFor { app.course == kept }

            click("Edit")
            click("Week 1: Daily life")
            assertTrue(!shows("Move week 1 earlier"), "nowhere to go")
            click("Move week 1 later")
            waitFor("Week moved")
            waitFor { app.abouts == listOf("The past", "Daily life", "A week off") }
            waitFor("Week 1: The past")
            assertEquals(routine.copy(week = 1), app.settings.routine)
            click("Undo")
            waitFor { app.course == kept && app.settings.routine == routine }
            waitFor("Week 1: Daily life")

            click("Week 1: Daily life")
            clickTwice("Duplicate this week")
            waitFor { app.abouts == listOf("Daily life", "Daily life", "The past", "A week off") }
            waitFor("Week 2: Daily life")
            click("Week 2: Daily life")
            click("Remove this week")
            waitFor("Week removed")
            waitFor { app.course == kept && app.settings.routine == routine }
            click("Done")
            waitFor("Open a week to see its steps or change them.")

            // The page of the week in use closes with it, and its steps stay.
            click("Week 2: The past")
            waitFor("Week 2 is in use.")
            click("More options")
            clickTwice("Remove this week")
            waitFor("Week removed. Its steps stay in your routine.")
            waitFor { app.settings.routine == routine.copy(course = null, week = null) }
            assertEquals(listOf(1, 2), app.course.weeks.map { it.number })
            click("Undo")
            waitFor { app.course == kept && app.settings.routine == routine }
        }
    }

    @Test
    fun aWeekIsDraggedByItsHandle() = withApp { app ->
        keep(app, 1)
        val kept = app.course
        runDesktopComposeUiTest(width = 412, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Week 1: Daily life")
            click("Edit")
            fun drag(from: String, x: Float, to: String) {
                fun bounds(text: String) = onAllNodes(hasText(text) and hasClickAction()).fetchSemanticsNodes().first().boundsInRoot
                val start = bounds(from)
                val way = bounds(to).center.y - start.center.y
                onRoot().performTouchInput {
                    down(Offset(start.left + x, start.center.y))
                    repeat(20) { moveBy(Offset(0f, way * 1.1f / 20)) }
                    up()
                }
            }
            waitFor("Done")
            // A finger on the rest of the row scrolls the page.
            drag("Week 1: Daily life", 150f, "Week 3: A week off")
            waitForIdle()
            assertEquals(kept, app.course)
            drag("Week 1: Daily life", 20f, "Week 3: A week off")
            waitFor { app.abouts == listOf("The past", "A week off", "Daily life") }
            waitFor { app.settings.routine.week == 3 }
            waitFor("Week 3: Daily life")
            drag("Week 3: Daily life", 20f, "Week 2: A week off")
            waitFor { app.abouts == listOf("The past", "Daily life", "A week off") }
        }
    }

    @Test
    fun aWidePageStaysWithTheWeekItShows() = withApp { app ->
        keep(app, 1)
        val kept = app.course
        runDesktopComposeUiTest(width = 1440, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            fun shown() = texts().count { it == "The past" || it == "Week 2: The past" || it == "Week 1: The past" || it == "Week 3: The past" }
            click("Settings")
            click("Routine")
            click("Week 1: Daily life")
            click("Week 2: The past")
            waitFor("Food and cooking")
            click("Edit")
            click("Week 1: Daily life")
            click("Add a week after this one")
            waitFor { app.abouts == listOf("Daily life", null, "The past", "A week off") }
            // The new week is the one to fill now.
            waitFor { !shows("Food and cooking") && shows("Week 2") }
            click("Undo")
            waitFor { app.course == kept }
            click("Week 2: The past")
            click("Move week 2 earlier")
            waitFor { app.abouts == listOf("The past", "Daily life", "A week off") }
            click("Done")
            click("Week 1: The past")
            waitFor("Food and cooking")
            assertTrue(shown() >= 2)
            click("More options")
            click("Remove this week")
            waitFor { app.abouts == listOf("Daily life", "A week off") }
            waitFor("Describe your day")
            click("Undo")
            waitFor { app.abouts == listOf("The past", "Daily life", "A week off") }
        }
    }

    /** The weeks are saved before the one in use, and the page doesn't offer to use that one in between. */
    @Test
    fun theWeekInUseStaysInUseWhileItMoves() = withApp { app ->
        keep(app, 1)
        runDesktopComposeUiTest(width = 1440, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Week 1: Daily life")
            waitFor("Week 2: The past")
            click("Week 1: Daily life")
            waitFor("Week 1 is in use.")
            click("Edit")
            fun moveEarlier(row: String, until: () -> Boolean) {
                click(row)
                val button = hasText("Move week 2 earlier") and hasClickAction()
                waitFor { inFront(button).fetchSemanticsNodes().isNotEmpty() }
                inFront(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
                // Every frame, as it was only there for a moment.
                mainClock.autoAdvance = false
                val end = System.nanoTime() + 30_000_000_000L
                do {
                    mainClock.advanceTimeByFrame()
                    assertFalse(texts().any { it.startsWith("Use week") }, "${texts()}")
                } while (!until() && System.nanoTime() < end)
                assertTrue(until())
                mainClock.autoAdvance = true
            }
            repeat(3) {
                moveEarlier("Week 2: The past") { app.settings.routine.week == 2 && shows("Week 2: Daily life") }
                moveEarlier("Week 2: Daily life") { app.settings.routine.week == 1 && shows("Week 1: Daily life") }
            }
        }
    }

    /** Whoever gets the routine early sees when it starts on every page, and can move it. */
    @Test
    fun aRoutineSaysWhenItStartsAndTheDayCanBeChanged() = withApp { app ->
        // Today is Wednesday 4 March 2026.
        val dated = message.replace("week 1 |", "week 1 | 2026-03-16").replace("week 2 |", "week 2 | 2026-03-23").replace("week 3 |", "week 3 | 2026-03-30")
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(dated), onLaunchHandled = {}) }
            waitFor("Starts Monday 16 March")
            click("Use week 1")
            waitFor { app.settings.routine.week == 1 }
            waitFor("3 weeks · Starts Monday 16 March")
            click("Week 1: Daily life")
            val before = app.course to app.settings.routine
            click("Starts Monday 16 March")
            waitFor("The last week ends on Sunday 5 April.")
            click("Next month")
            click("Monday 6 April")
            waitFor("The last week ends on Sunday 26 April.")
            click("Save")
            waitFor("Start date changed")
            waitFor("Starts Monday 6 April")
            waitFor("From 6 Apr · 3 steps")
            waitFor { app.settings.routine.items.last().from == before.second.items.last().from!! + 21 }
            click("Undo")
            waitFor { app.course == before.first && app.settings.routine == before.second }
            click("Starts Monday 16 March")
            click("No dates")
            click("Save")
            waitFor("No start date")
            waitFor { app.course.weeks.all { it.start == null } }
            click("No start date")
            click("Monday 2 March")
            click("Save")
            waitFor("Started Monday 2 March")
            waitFor("It’s week 1 now.")
        }
        runBlocking {
            app.container.courses.start(app.courses.single().id, app.settings.routine.items.last().from!! + 19)
        }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Starts Monday 23 March")
            waitFor("French 102")
            // The lesson waits for its Tuesday.
            assertTrue("Lesson" !in texts() && !shows("Describe your day"), texts().toString())
        }
    }

    /** The calendar opens where the chosen day is, also when the routine began in an earlier month. */
    @Test
    fun theStartDateOpensOnTheMonthItIsIn() = withApp { app ->
        // Today is Wednesday 4 March 2026.
        val dated = message.replace("week 1 |", "week 1 | 2026-02-23").replace("week 2 |", "week 2 | 2026-03-02").replace("week 3 |", "week 3 | 2026-03-09")
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(dated), onLaunchHandled = {}) }
            waitFor("Use week 2")
            click("Use week 2")
            waitFor { app.settings.routine.week == 2 }
            waitFor("3 weeks · Started Monday 23 February")
            click("Week 2: The past")
            click("Started Monday 23 February")
            waitFor("February 2026")
            click("Next month")
            waitFor("March 2026")
        }
    }

    /** Someone who learns alone begins at the first week of a class that is in its third, and keeps those dates when the class sends it again. */
    @Test
    fun aRoutineUnderWayCanBeginAtItsFirstWeek() = withApp { app ->
        // Today is Wednesday 4 March 2026.
        val dated = message.replace("week 1 |", "week 1 | 2026-02-23").replace("week 2 |", "week 2 | 2026-03-02").replace("week 3 |", "week 3 | 2026-03-09") + "\n+ weeks | 3\n+ dates | class"
        fun open(sent: String, test: suspend DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(sent), onLaunchHandled = {}) }
            test()
        }
        open(dated) {
            waitFor("It’s week 2 now. These are the dates of a class.")
            waitFor("Use week 2")
            click("From week 1, at my own pace")
            click("Use week 1")
            waitFor { app.settings.routine.week == 1 }
            assertEquals("2026-03-02", java.time.LocalDate.ofEpochDay(app.course.start!!).toString())
            assertTrue(!app.course.ofClass, "the learner chose these")
        }
        val mine = app.course
        open(dated.replace("The past", "The future")) {
            waitFor("Week 1 starts on Monday 23 February")
            click("The dates I have now")
            click("Use week 1")
            waitFor { app.course.weeks[1].about == "The future" }
            assertEquals(mine.weeks.map { it.start } to false, app.course.weeks.map { it.start } to app.course.ofClass)
            runBlocking { app.container.courses.start(app.courses.single().id, mine.start, ofClass = true) }
            waitFor("3 weeks · Started Monday 2 March")
            click("Week 1: Daily life")
            click("Started Monday 2 March")
            click("Next month")
            click("Monday 6 April")
            waitFor("These are the dates of a class. If you change them, your weeks no longer match those of the class.")
            click("The dates of a class")
            click("Save")
            waitFor { !app.course.ofClass }
        }
    }

    @Test
    fun todayOffersARoutineSavedForLaterWhenItStarts() = withApp { app ->
        val own = app.settings.routine
        runBlocking {
            val id = app.container.courses.keep(app.container.courses.arriving(message)!!.read.course!!).id
            app.container.courses.start(id, app.container.routine.now()!!.today - 2)
        }
        for (width in listOf(412, 1440)) runDesktopComposeUiTest(width = width, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("French 102 has started")
            waitFor("Week 1: Daily life")
            click("Not now")
            waitFor("It stays in My routines")
            waitFor { !shows("French 102 has started") }
            assertEquals(own, app.settings.routine)
            click("Undo")
            click("Use week 1")
            waitFor { app.settings.routine.week == 1 }
            waitFor("Routine changed")
            assertTrue(!shows("French 102 has started"))
            click("Undo")
            waitFor("French 102 has started")
        }
    }

    /** A teacher who takes the last week out and shares the routine again has it gone everywhere. */
    @Test
    fun aShorterRoutineTakesTheWholeOfTheOldOnesPlace() = withApp { app ->
        keep(app, 1)
        val shorter = message.replace("week 3 | | A week off\n", "") + "\n+ weeks | 2"
        val before = app.settings.routine
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(shorter), onLaunchHandled = {}) }
            waitFor("You already have a routine with this name. This one takes its place. 1 week isn’t in it any more and will be removed.")
            click("Save for later")
            waitFor { app.course.weeks.map { it.number } == listOf(1, 2) }
            assertEquals(before, app.settings.routine)
            click("Undo")
            waitFor { app.course.weeks.size == 3 }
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
            waitFor { texts().any { it.startsWith("Week 2 has started") } }
            click("Settings")
            click("Routine")
            waitFor("Week 1: Before")
            waitFor("Week 2 has started")
            click("Use week 2")
            waitFor { app.settings.routine.week == 2 }
            waitFor("Week 2: Now")
            waitFor { !shows("Week 2 has started") }
            // The course has the first week, so it isn't kept a second time.
            assertTrue(app.settings.savedRoutines.none { it.course == id })
            click("Week 2: Now")
            click("More options")
            click("Delete")
            waitFor("Routine deleted")
            waitFor { app.courses.isEmpty() }
            assertEquals(2, app.settings.routine.week)
            click("Undo")
            waitFor { app.courses.size == 1 }
        }
    }

    @Test
    fun todayOffersTheNewWeekAndTheWeeksSayWhatIsLeft() = withApp { app ->
        val monday = runBlocking { app.container.routine.now()!!.today }.let { it - Routine.isoDayOf(it) + 1 }
        val lesson = RoutineItem(RoutineKind.NamedLesson, of = "a2-went")
        val week = CourseWeek(1, monday - 7, "Before", listOf(RoutineItem(RoutineKind.LeOuLa, 5, days = Routine.ALL_DAYS), lesson))
        val course = Course("French 102", listOf(week, week.copy(number = 2, start = monday, about = "Now", items = week.items.take(1))))
        for (width in listOf(360, 1_440)) {
            runBlocking { app.container.routines.use(week.toUse(course.name, app.container.courses.keep(course, onto = app.courses.firstOrNull()?.id).id)) }
            runDesktopComposeUiTest(width = width, height = 1000) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("Week 2 has started")
                waitFor("Week 1: Before")
                assertEquals(1, app.settings.routine.week)
                // Next for you has it on a wide window, so nothing there starts a step of the old week.
                assertEquals(1, onAllNodes(hasText("Use week 2") or hasContentDescription("Use week 2")).fetchSemanticsNodes().size)
                waitFor { "Practise" !in texts() }
                click("Use week 2")
                waitFor { app.settings.routine.week == 2 }
                waitFor("Week 2: Now")
                click("Undo")
                waitFor { app.settings.routine.week == 1 }
                click("Use week 2")
                waitFor { app.settings.routine.week == 2 }
                click("Settings")
                click("Routine")
                click("Week 2: Now")
                waitFor { texts().any { it.endsWith("1 lesson or text to finish") } }
            }
        }
    }

    /** Le or la of the week before gives way to what the new week asks for, and comes back with that week. */
    @Test
    fun nextPracticeSuitsTheWeekThatWaits() = withApp { app ->
        val monday = runBlocking { app.container.routine.now()!!.today }.let { it - Routine.isoDayOf(it) + 1 }
        fun item(kind: RoutineKind) = RoutineItem(kind, 5, days = Routine.ALL_DAYS)
        val old = CourseWeek(1, monday - 7, "Before", listOf(item(RoutineKind.LeOuLa)))
        val course = Course("French 102", listOf(old, CourseWeek(2, monday, "Now", listOf(item(RoutineKind.Expressions), item(RoutineKind.Constructions)))))
        runBlocking { app.container.routines.use(old.toUse(course.name, app.container.courses.keep(course).id)) }
        runDesktopComposeUiTest(width = 412, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Week 2 has started")
            click("Learn")
            waitFor("Next practice")
            fun next() = texts().let { all -> all.drop(all.indexOf("Next practice")).take(3) }
            waitFor { next().getOrNull(1) == "Expressions and idioms" }
            assertTrue(next()[2].startsWith("From your routine"))
            // The rest of the day's exercises follow, and what was done for them stays done once the week is used.
            repeat(5) { app.container.activityProgress.recordPhraseRight(PhraseKind.Expressions) }
            waitFor { next().getOrNull(1) == "Constructions" }
            runBlocking { app.container.routines.use(course.weeks[1].toUse(course.name, app.courses.single().id), replaces = true) }
            waitFor { app.settings.routine.week == 2 }
            waitFor { next().getOrNull(1) == "Constructions" }
        }
    }

    /** In French the tag is long, and beside it a week's date and steps would take three lines. */
    @Test
    fun aWeeksTagGoesUnderADateItLeavesTooLittleRoom() = withApp { app ->
        app.languages.setLanguage(AppLanguage.French)
        val monday = runBlocking { app.container.routine.now()!!.today }.let { it - Routine.isoDayOf(it) + 1 }
        val week = CourseWeek(1, monday - 7, "Avant", listOf(RoutineItem(RoutineKind.LeOuLa, 5, days = Routine.ALL_DAYS)))
        val course = Course("Français 102", listOf(week, week.copy(number = 2, start = monday, about = "Maintenant")))
        runBlocking { app.container.routines.use(week.toUse(course.name, app.container.courses.keep(course).id)) }
        for ((width, isUnder) in listOf(360 to true, 700 to false)) {
            runDesktopComposeUiTest(width = width, height = 1000) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("Réglages")
                click("Réglages")
                click("Routine")
                click("Semaine 1\u00A0: Avant")
                waitFor("Cette semaine")
                fun bounds(text: String) = onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().last().boundsInRoot
                val tag = bounds("Cette semaine")
                val date = bounds("étape")
                assertEquals(isUnder, tag.top >= date.bottom, "$width: $tag $date")
                assertTrue(date.height < 30, "$width: $date")
            }
        }
    }

    @Test
    fun aWeekOffRestsOnEveryPageAndKeepsTheStreak() = withApp { app ->
        val today = runBlocking { app.container.routine.now()!!.today }
        val monday = today - Routine.isoDayOf(today) + 1
        val week = CourseWeek(1, monday - 7, "Before", listOf(RoutineItem(RoutineKind.LeOuLa, 5, days = Routine.ALL_DAYS)))
        val course = Course("French 102", listOf(week, CourseWeek(2, monday, "Holidays"), week.copy(number = 3, start = monday + 7)))
        runBlocking {
            // Progress has the routine once something was studied.
            val settings = app.container.settings.current()
            app.container.study.let { it.grade(it.buildQueue(settings).first(), Rating.Good, settings, 1_000) }
            val progress = app.container.activityProgress
            // As a restore does: the app itself would judge the week by the routine from before, and end the streak.
            app.container.routine.beforeRestore()
            progress.replace(progress.export().copy(routineDays = (monday - 7 until monday).toList(), restDays = emptyList(), restDaysThrough = monday - 2))
            progress.load()
            app.container.routines.use(week.toUse(course.name, app.container.courses.keep(course).id))
            app.container.routine.catchUpDays()
        }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("This is a week off")
            click("Progress")
            waitFor("7 days in a row")
            waitFor("This is a week off, and your routine streak carries on.")
            click("Settings")
            click("Routine")
            click("Week 1: Before")
            click("Week 2: Holidays")
            waitFor("No steps, a week off. Its days are rest days, and your routine streak carries on.")
        }
    }

    @Test
    fun aChangedWeekUsedAgainStillLeadsToTheNextOne() = withApp { app ->
        val monday = runBlocking { app.container.routine.now()!!.today }.let { it - Routine.isoDayOf(it) + 1 }
        val week = CourseWeek(1, monday - 7, "Before", listOf(RoutineItem(RoutineKind.LeOuLa, 5, days = Routine.ALL_DAYS)))
        val course = Course("French 102", listOf(week, week.copy(number = 2, start = monday, about = "Now")))
        runBlocking {
            val changed = week.toUse(course.name, app.container.courses.keep(course).id)
            app.container.routines.use(changed.copy(items = changed.items + RoutineItem(RoutineKind.Mistakes, 1)))
            app.container.routines.use(Routine(name = "Another"))
        }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            click("French 102 · Week 1")
            click("Use this routine")
            waitFor { app.settings.routine.name == "French 102" }
            assertEquals(1, app.settings.routine.week)
            click("Back")
            waitFor("Week 2 has started")
        }
    }

    /** Beside a long name, the news of a new week left it a column three words high. */
    @Test
    fun theNewWeekGoesUnderALongName() = withApp { app ->
        val monday = runBlocking { app.container.routine.now()!!.today }.let { it - Routine.isoDayOf(it) + 1 }
        val week = CourseWeek(1, monday - 7, "Before", listOf(RoutineItem(RoutineKind.LeOuLa, 5, days = Routine.ALL_DAYS), RoutineItem(RoutineKind.Mistakes, 1, days = Routine.ALL_DAYS)))
        val name = "French 102, Tuesday evenings"
        val course = Course(name, listOf(week, week.copy(number = 2, start = monday, about = "Now")))
        runBlocking { app.container.routines.use(week.toUse(name, app.container.courses.keep(course).id)) }
        runDesktopComposeUiTest(width = 360, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Week 2 has started")
            fun bounds(text: String) = onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot
            assertTrue(bounds("Week 2 has started").top >= bounds(name).bottom)
            assertTrue(bounds(name).height < 30f)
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
            waitFor { texts().any { it.endsWith("finished") } }
            assertTrue(!shows(finished) && !shows("Carry on with the rest"))
            runBlocking { app.container.routines.use(undated.weeks[0].toUse("Undated", ids[1])) }
            waitFor(finished)
            click("Use week 2")
            waitFor { app.settings.routine.week == 2 }
            waitFor("You have finished every lesson and text in this routine.")
        }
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
            waitUntil("“$text” shows", 30_000) { shows(text) }
        } catch (e: Throwable) {
            throw AssertionError("“$text” doesn’t show. Shown: ${texts()}", e)
        }

    private fun DesktopComposeUiTest.shows(text: String): Boolean =
        onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(condition: () -> Boolean) = waitUntil(timeoutMillis = 30_000, condition = condition)

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil("“$name” can be clicked", 30_000) { inFront(button).fetchSemanticsNodes().isNotEmpty() }
        inFront(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }, EnglishChoice.UK, test = test)
}
