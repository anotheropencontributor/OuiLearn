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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.ItemStatus
import app.ouilearn.core.routine.LongGoal
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.SharedRoutine
import app.ouilearn.core.text.VerbTense
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.Launch
import app.ouilearn.ui.components.formatReminderTime
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.routine.RoutineViewModel
import app.ouilearn.ui.routine.reminderItem
import app.ouilearn.ui.routine.reminderText
import java.awt.datatransfer.ClipboardOwner
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** The routine's own pages, and a routine sent from one learner to another, in the whole app. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class RoutinePagesTest {
    private val trip = Routine(
        name = "Avant le voyage",
        days = setOf(1, 3, 5),
        items = listOf(
            RoutineItem(RoutineKind.Reviews),
            RoutineItem(RoutineKind.Conjugation, 10, "PasseCompose"),
            RoutineItem(RoutineKind.Topic, 10, "food"),
            RoutineItem(RoutineKind.NamedLesson, 1, "a2-train"),
        ),
    )

    private val DesktopApp.routine: Routine get() = runBlocking { container.settings.current() }.routine

    private fun DesktopApp.uses(routine: Routine) = runBlocking { container.settings.update { it.copy(routine = routine) } }

    @Test
    fun aStepIsAddedChangedTakenOutAndPutBack() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Add a step")
            click("Conjugation")
            click("Imparfait")
            // Nothing is in the routine before it is saved.
            click("Increase, Right answers")
            click("Sunday")
            waitFor("Every day")
            click("Back")
            waitFor("Subjonctif")
            click("Imparfait")
            waitFor("20")
            assertEquals(1, app.routine.items.size)
            click("Save")
            waitFor { app.routine.items.size == 2 }
            waitFor("Share this routine")
            assertEquals(RoutineItem(RoutineKind.Conjugation, 20, "Imparfait"), app.routine.items.last())
            click("Conjugation")
            waitFor("A step in your routine")
            click("Increase, Right answers")
            waitFor { app.routine.items.last().target == 25 }
            // Another tense keeps the amount and the place.
            click("Change")
            click("Subjonctif")
            waitFor { app.routine.items.last() == RoutineItem(RoutineKind.Conjugation, 25, "Subjonctif") }
            waitFor("Subjonctif")
            click("Remove this step")
            waitFor("Step removed")
            waitFor { app.routine.items.size == 1 }
            click("Undo")
            waitFor { app.routine.items.size == 2 }
            assertEquals(RoutineItem(RoutineKind.Conjugation, 25, "Subjonctif"), app.routine.items.last())
        }
    }

    @Test
    fun aGoalTakenOutComesBackWithItsNumber() = withApp { app ->
        val goals = listOf(LongGoal(GoalKind.WordsKnown, 700), LongGoal(GoalKind.Lessons, 30))
        runBlocking { app.container.settings.update { s -> s.copy(routine = s.routine.copy(goals = goals)) } }
        runDesktopComposeUiTest(width = 412, height = 1200) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Long-term goals")
            click("Remove Words known")
            waitFor("Goal removed")
            waitFor { runBlocking { app.container.settings.current() }.routine.goals == goals.drop(1) }
            click("Undo")
            waitFor { runBlocking { app.container.settings.current() }.routine.goals == goals }
        }
    }

    @Test
    fun finishedLessonsComeBackAfterCarryingOn() = withApp { app ->
        val lesson = runBlocking { app.container.content.lessons().lessons.first().id }
        val items = listOf(RoutineItem(RoutineKind.NamedLesson, of = lesson), RoutineItem(RoutineKind.Mistakes, 1))
        runBlocking {
            app.container.lessonProgress.mark(lesson, true)
            app.container.settings.update { s -> s.copy(routine = s.routine.copy(items = items)) }
        }
        runDesktopComposeUiTest(width = 412, height = 1200) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Carry on with the rest")
            waitFor("Finished lessons and texts removed")
            waitFor { app.routine.items.map { it.kind } == listOf(RoutineKind.Mistakes) }
            click("Undo")
            waitFor { app.routine.items.map { it.step } == items.map { it.step } }
        }
    }

    /** On the routine's page and in Settings. A time changed to one that is there already would lose one of the two. */
    @Test
    fun aReminderTakenOutComesBackAndNoneIsLostToAnother() = withApp { app ->
        fun times() = runBlocking { app.container.settings.current() }.reminderTimes
        runBlocking { app.container.settings.update { it.copy(remindersEnabled = true).withReminderTimes(listOf(8 * 60, 9 * 60)) } }
        for (path in listOf("Routine", "General")) runDesktopComposeUiTest(width = 412, height = 2400) {
            var eight = ""
            var nine = ""
            setContent {
                eight = formatReminderTime(8 * 60)
                nine = formatReminderTime(9 * 60)
                Screens(app, launch = null, onLaunchHandled = {})
            }
            click("Settings")
            click(path)
            if (path == "Routine") click("Reminder at $eight, $nine")
            click("Remove reminder $eight")
            waitFor("Reminder removed")
            waitFor { times() == listOf(9 * 60) }
            click("Undo")
            waitFor { times() == listOf(8 * 60, 9 * 60) }
            click(eight)
            click("Switch to text input")
            onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("09")
            click("Save")
            waitFor("There’s already a reminder at this time")
            assertEquals(listOf(8 * 60, 9 * 60), times())
        }
    }

    /** A name typed with a straight apostrophe looks the same on every page, and is kept as it was typed. */
    @Test
    fun aNameHasItsApostropheOnEveryPage() = withApp { app ->
        val name = "L'autre club"
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(RoutineCode.write(Routine(name = name, items = listOf(RoutineItem(RoutineKind.Mistakes, 1))))), onLaunchHandled = {}) }
            waitFor("L’autre club")
            click("Use this routine")
            waitFor { runBlocking { app.container.settings.current() }.routine.name == name }
            waitFor("L’autre club")
            click("Common mistakes")
            waitFor("A step in “L’autre club”")
            click("Back")
            click("Change")
            waitFor("L’autre club")
            waitFor("My routines")
            assertTrue(!shows(name))
        }
    }

    @Test
    fun aStepPutBackPushesNoOtherOneOutOfAFullRoutine() = withApp { app ->
        val tenses = VerbTense.entries.take(Routine.MAX_ITEMS + 1).map { RoutineItem(RoutineKind.Conjugation, 10, it.name) }
        app.uses(Routine(items = tenses.take(Routine.MAX_ITEMS)))
        val notes = OpenNotes(app.container)
        val page = RoutineViewModel(app.container)
        page.remove(tenses.first().step, notes)
        val undo = runBlocking { notes.message.first { it != null } }!!.act
        page.routine { it.copy(items = it.items + tenses.last()) }
        runBlocking {
            app.container.settings.settings.first { it.routine.items == tenses.drop(1) }
            undo()
        }
        assertEquals(tenses.drop(1), app.routine.items)
        app.uses(Routine(items = tenses.drop(2)))
        runBlocking { undo() }
        assertEquals(listOf(tenses.first()) + tenses.drop(2), app.routine.items)
    }

    @Test
    fun theNumbersOfTheCardsAreThoseOfSettings() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Flashcards")
            click("Increase, Daily goal")
            waitFor { runBlocking { app.container.settings.current() }.dailyGoal == 30 }
            click("Back")
            waitFor("Daily goal: 30 reviews")
        }
    }

    @Test
    fun aLessonIsChosenByItsGrammarAndOpenedFromItsStep() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Add a step")
            click("One lesson")
            waitFor("Search lessons")
            for ((typed, title) in listOf("passe compose" to "Tell what you did", "imparfait" to "Tell a story", "COD" to "Use le, la, and les", "y et en" to "Use y and en", "qui que" to "Link ideas with qui, que, and où", "Dire où on est allé" to "Say where you went")) {
                onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(typed)
                waitFor(title)
            }
            onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("passe compose")
            waitFor("A2 · passé composé")
            click("Tell what you did")
            waitFor("Save")
            // Another page would close this window, and the step with it.
            assertTrue(!shows("Open the lesson"))
            click("Save")
            waitFor { app.routine.items.lastOrNull()?.kind == RoutineKind.NamedLesson }
            click("Tell what you did")
            click("Open the lesson")
            waitFor { !shows("Open the lesson") }
            click("Back")
            waitFor("Open the lesson")
        }
    }

    @Test
    fun aNewStepIsSavedAsItWasSetUp() = withApp { app ->
        app.uses(Routine(items = emptyList()))
        fun settings() = runBlocking { app.container.settings.current() }
        val before = settings()
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            // The daily goal is that of the settings, and stays so until the step is saved.
            click("Add a step")
            click("Flashcard reviews")
            click("Increase, Daily goal")
            waitFor("${before.dailyGoal + 5}")
            click("Back")
            waitFor("One lesson")
            assertEquals(before.dailyGoal, settings().dailyGoal)
            click("Flashcard reviews")
            waitFor("${before.dailyGoal}")
            click("Increase, Daily goal")
            click("Save")
            waitFor { settings().dailyGoal == before.dailyGoal + 5 && app.routine.items.map { it.kind } == listOf(RoutineKind.Reviews) }
            click("Add a step")
            click("Conjugation")
            click("Imparfait")
            click("Decrease, Right answers")
            click("Sunday")
            click("Saturday")
            // Another tense keeps the amount and the days, also after a look at the list alone.
            click("Change")
            waitFor("Any tense")
            click("Back")
            click("Change")
            click("Subjonctif")
            waitFor("15")
            click("Save")
            waitFor { app.routine.items.size == 2 }
            assertEquals(RoutineItem(RoutineKind.Conjugation, 15, "Subjonctif", days = setOf(1, 2, 3, 4, 5)), app.routine.items.last())
        }
    }

    /** Undo can put a step back while another is being set up. */
    @Test
    fun aRoutineFilledUpMeanwhileSaysSoBeforeAStepIsSaved() = withApp { app ->
        val full = VerbTense.entries.take(Routine.MAX_ITEMS).map { RoutineItem(RoutineKind.Conjugation, 10, it.name) }
        app.uses(Routine(items = full.drop(1)))
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Add a step")
            click("Le or la?")
            waitFor("How much")
            app.uses(Routine(items = full))
            waitFor("A routine has room for ${Routine.MAX_ITEMS} steps. Remove one to add another.")
            onNode(hasText("Save") and hasClickAction()).assertIsNotEnabled()
        }
    }

    /** The button on a new learner's card leads to the page that adds steps, where a whole class begins with a message. */
    @Test
    fun aMessageIsPastedFromThePageThatAddsSteps() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Add a step")
            click("Paste a routine")
            waitFor("The message")
            onAllNodes(hasSetTextAction() and isFocused()).onFirst().performTextReplacement(RoutineCode.write(trip))
            click("Show the routine")
            click("Use this routine")
            waitFor { app.routine.name == trip.name }
            waitFor("Avant le voyage")
        }
    }

    @Test
    fun aRoutineSentAgainReplacesTheOneOfItsName() = withApp { app ->
        app.uses(trip.copy(items = trip.items.take(2)))
        fun saved() = runBlocking { app.container.settings.current() }.savedRoutines
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(RoutineCode.write(trip)), onLaunchHandled = {}) }
            waitFor("You already have a routine with this name. This one replaces it.")
            assertTrue(!shows("The one you have now stays in My routines."))
            click("Use this routine")
            waitFor { app.routine.items.size == trip.items.size }
            assertEquals(emptyList(), saved())
            click("Undo")
            waitFor { app.routine.items.size == 2 }
        }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(RoutineCode.write(trip)), onLaunchHandled = {}) }
            click("Keep both")
            click("Use it instead of “Avant le voyage”")
            waitFor { app.routine.items.size == trip.items.size }
            assertEquals(listOf(trip.name), saved().map { it.name })
        }
    }

    /** A class that saves the routine of each week for later would have twenty of one name by spring. */
    @Test
    fun aRoutineSentAgainTakesThePlaceOfTheSavedOneToo() = withApp { app ->
        fun week(n: Int) = trip.copy(items = trip.items.take(n))
        fun saved() = runBlocking { app.container.settings.current() }.savedRoutines.map { it.items.size }
        app.uses(trip.copy(name = "Another"))
        runBlocking { app.container.routines.save(week(1)) }
        fun open(n: Int, act: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(RoutineCode.write(week(n))), onLaunchHandled = {}) }
            waitFor("You already have a routine with this name. This one replaces it.")
            act()
        }
        open(2) {
            click("Save for later")
            waitFor { saved() == listOf(2) }
            click("Undo")
            waitFor { saved() == listOf(1) }
        }
        open(2) {
            click("Keep both")
            click("Save for later")
            waitFor { saved() == listOf(2, 1) }
            click("Undo")
            waitFor { saved() == listOf(1) }
        }
        open(2) {
            click("Use it beside “Another”")
            waitFor { saved().isEmpty() }
            click("Undo")
            waitFor { saved() == listOf(1) }
        }
    }

    @Test
    fun aMessageSaysWhichVersionItsStepsNeedAndWhereTheAppIs() = withApp { app ->
        val needs = "Some of these steps need OuiLearn 2.3.0 or later."
        for (new in listOf(false, true)) {
            app.uses(if (new) trip.copy(items = trip.items + RoutineItem(RoutineKind.SmallWords, 10, "y-en")) else trip)
            runDesktopComposeUiTest(width = 412, height = 1600) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                click("Settings")
                click("Routine")
                click("Share this routine")
                waitFor { texts().any { "OuiLearn-routine:1:" in it } }
                val sent = texts().single { "OuiLearn-routine:1:" in it }
                assertEquals(new, needs in sent, sent)
                assertTrue("/docs/INSTALL.md" in sent, sent)
                val read = assertIs<SharedRoutine.Read>(RoutineCode.read(sent))
                assertEquals(app.routine.items.map { it.step }, read.routine.items.map { it.step })
            }
        }
    }

    @Test
    fun aLessonDoneBeforeIsAskedForAgain() = withApp { app ->
        val lesson = runBlocking { app.container.content.lessons().lessons.first() }
        app.container.lessonProgress.record(lesson.id, LessonScore(10, 10))
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Add a step")
            click("One lesson")
            waitFor { texts().any { it.endsWith(" · Finished") } }
            click(lesson.title)
            waitFor("${lesson.level.name} · until it’s finished")
            click("Save")
            waitFor { app.routine.items.size == 2 }
            assertEquals(RoutineItem(RoutineKind.NamedLesson, 1, lesson.id, again = true), app.routine.items.last())
        }
    }

    /** The list leaves out what the routine has, so a search for it would seem to find no such lesson. */
    @Test
    fun aLessonAlreadyInTheRoutineIsNotSaidToBeMissing() = withApp { app ->
        app.uses(trip)
        val lesson = runBlocking { app.container.content.lessons().lessons.first { it.id == "a2-train" } }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Add a step")
            click("One lesson")
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasSetTextAction()).performTextInput(lesson.title)
            waitFor("Everything here is already in your routine.")
        }
    }

    /** Esc takes a page's own step back before it leaves the page. */
    @Test
    fun escGoesBackOneStepAtATime() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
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
            fun esc() = runOnIdle { back.backCompleted() }
            click("Settings")
            click("Appearance")
            waitFor { !shows("Card direction, answers, and daily limits") }
            esc()
            waitFor("Card direction, answers, and daily limits")
            click("Routine")
            click("Add a step")
            click("Conjugation")
            waitFor("Imparfait")
            esc()
            waitFor("One lesson")
            assertTrue(!shows("Imparfait"))
            esc()
            waitFor("Share this routine")
            esc()
            waitFor("Card direction, answers, and daily limits")
        }
    }

    /** On a wide page Esc closes the step at the side first, and only then leaves the routine. */
    @Test
    fun escClosesTheStepAtTheSideFirst() = withApp { app ->
        app.uses(trip)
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
            fun open() = shows("Remove this step")
            click("Settings")
            click("Routine")
            waitFor("Share this routine")
            click("Conjugation")
            waitFor { open() }
            runOnIdle { back.backCompleted() }
            waitFor { !open() }
            waitFor("Share this routine")
            runOnIdle { back.backCompleted() }
            waitFor { !shows("Share this routine") }
        }
    }

    /** A swipe on a touch screen goes back as Esc does. */
    @Test
    fun aSwipeGoesBackOneStepAtATime() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            fun swipe() {
                onAllNodes(isRoot()).onLast().performTouchInput { swipeRight(startX = width * 0.3f, endX = width * 0.9f) }
                waitForIdle()
            }
            click("Settings")
            click("Routine")
            click("Add a step")
            click("Conjugation")
            waitFor("Imparfait")
            swipe()
            waitFor("One lesson")
            // The window itself has a button for that.
            click("Close")
            waitFor("Share this routine")
        }
    }

    @Test
    fun pasteSaysWhenThereIsNothingToPaste() = withApp { app ->
        val clipboard = object : Clipboard {
            var copied: ClipEntry? = null
            override suspend fun getClipEntry() = copied
            override suspend fun setClipEntry(clipEntry: ClipEntry?) {
                copied = clipEntry
            }
        }
        val nothing = "There’s no text to paste. Copy the message first."
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { CompositionLocalProvider(LocalClipboard provides clipboard) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("Settings")
            click("Routine")
            click("Change")
            click("Paste a routine")
            click("Paste")
            waitFor(nothing)
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("Bon")
            waitFor { !shows(nothing) }
            clipboard.copied = ClipEntry(StringSelection("Bonjour"))
            click("Paste")
            waitFor("There’s no routine in this text. Copy the whole message, down to “:end”.")
            assertTrue(!shows(nothing))
        }
    }

    @Test
    fun aSharedMessageIsPastedUsedAndTakenBack() = withApp { app ->
        app.uses(trip)
        var message = ""
        runDesktopComposeUiTest(width = 1440, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            waitFor("Share this routine")
            waitUntil(timeoutMillis = 30_000) { texts().any { "OuiLearn-routine:" in it } }
            message = texts().single { "OuiLearn-routine:" in it }
        }
        assertTrue(message.startsWith("Avant le voyage\n"), message)
        for (line in listOf("Flashcards", "Conjugation, passé composé, 10 right answers", "10 words from the topic “Food and cooking”", "Once: the lesson “Take the train”")) assertTrue(line in message, message)

        val mine = Routine(items = listOf(RoutineItem(RoutineKind.Reviews), RoutineItem(RoutineKind.LeOuLa, 15)), name = "Mine")
        app.uses(mine)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            click("Paste a routine")
            waitFor("The message")
            val field = onAllNodes(hasSetTextAction()).onFirst()
            field.performTextInput("Bonjour")
            click("Show the routine")
            waitFor("There’s no routine in this text. Copy the whole message, down to “:end”.")
            field.performTextClearance()
            field.performTextInput(message.dropLast(20))
            click("Show the routine")
            waitFor("Part of the routine is missing. Copy the whole message again, down to “:end”.")
            field.performTextClearance()
            field.performTextInput(message)
            click("Show the routine")
            waitFor("New routine")
            waitFor("Your own daily goal")
            click("Use it instead of “Mine”")
            waitFor("Routine changed")
            waitFor { app.routine.name == "Avant le voyage" }
            assertTrue(app.routine.samePlanAs(trip))
            click("Undo")
            waitFor { app.routine.name == "Mine" }
            assertEquals(mine.items, app.routine.items)
            assertEquals(emptyList(), runBlocking { app.container.settings.current() }.savedRoutines)
        }
    }

    @Test
    fun aRoutineSharedFromAnotherAppOpensAtOnceAndItsStepsCanBeAdded() = withApp { app ->
        val launch = Launch.shared("Regarde :\n${RoutineCode.write(trip)}")
        assertTrue(launch is Launch.Received)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = launch, onLaunchHandled = {}) }
            waitFor("New routine")
            waitFor("Take the train")
            click("Add to mine")
            waitFor("Steps added to your routine")
            waitFor("Show my routine")
            waitFor { app.routine.items.size == 4 }
            // The steps that repeat keep the days they were sent with, and the learner's own stays on every day.
            assertEquals(listOf(null, setOf(1, 3, 5), setOf(1, 3, 5), null), app.routine.items.map { it.days })
            assertEquals(Routine.ALL_DAYS, app.routine.days)
        }
    }

    @Test
    fun aLessonDoneBeforeIsNamedByItsChipAndAFullRoutineSaysSo() = withApp { app ->
        app.container.lessonProgress.record("a2-train", LessonScore(10, 10))
        val tenses = VerbTense.entries.take(Routine.MAX_ITEMS).map { RoutineItem(RoutineKind.Conjugation, 5, it.name) }
        val full = Routine(name = "Full", items = (tenses + RoutineKind.entries.filterNot { it.needsOf }.map { RoutineItem(it) }).take(Routine.MAX_ITEMS))
        app.uses(full)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(RoutineCode.write(trip)), onLaunchHandled = {}) }
            click("Do it again, Take the train")
            waitFor("A routine has room for 12 steps. Remove one to add another.")
            assertTrue(!shows("Add to mine"))
            click("Use it instead of “Full”")
            waitFor { app.routine.items.any { it.again } }
            waitFor("Show my routine")
            click("More options")
            click("Rename")
            waitFor("Name of the routine")
        }
    }

    /** The teacher sends the routine with a step more, and the lesson the learner chose to do again is still to do. */
    @Test
    fun aNewerVersionStillAsksForTheLessonToDoAgain() = withApp { app ->
        app.container.lessonProgress.record("a2-train", LessonScore(10, 10))
        // It was done on another day.
        app.container.activityProgress.forgetToday(setOf(trip.items.last().step))
        app.uses(trip.copy(items = trip.items.map { if (it.kind.named) it.copy(again = true) else it }))
        val newer = trip.copy(items = trip.items + RoutineItem(RoutineKind.LeOuLa, 15))
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(RoutineCode.write(newer)), onLaunchHandled = {}) }
            waitFor("Do it again")
            click("Use this routine")
            waitFor { app.routine.items.size == newer.items.size }
            assertTrue(app.routine.items.single { it.kind.named }.again)
        }
    }

    @Test
    fun whatIsLeftOutIsSaidAndTheSameRoutineOffersNothing() = withApp { app ->
        val more = trip.copy(items = trip.items + RoutineItem(RoutineKind.NamedText, 1, "a-text-of-later"))
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(RoutineCode.write(more)), onLaunchHandled = {}) }
            waitFor("1 step is left out, because this version of OuiLearn doesn’t have it. Update the app, then paste the message again.")
        }
        app.uses(trip)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(RoutineCode.write(trip)), onLaunchHandled = {}) }
            waitFor("This is the routine you have now.")
            assertTrue(!shows("Use this routine"))
            assertTrue(!shows("Add to mine"))
        }
    }

    @Test
    fun onceItsLessonsAreDoneTheRoutineLeadsBackOrOn() = withApp { app ->
        app.uses(Routine(name = "Mine"))
        runBlocking { app.container.routines.use(trip) }
        app.container.lessonProgress.record("a2-train", LessonScore(10, 10))
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            waitFor("You have finished every lesson and text in this routine.")
            waitFor("Change to “Mine”")
            click("Carry on with the rest")
            waitFor { app.routine.items.none { it.kind.named } }
            assertEquals(3, app.routine.items.size)
        }
    }

    @Test
    fun eachStepHasItsDays() = withApp { app ->
        app.uses(trip)
        fun days(kind: RoutineKind) = app.routine.let { r -> r.daysOf(r.items.first { it.kind == kind }) }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Conjugation")
            waitFor("Monday, Wednesday, and Friday")
            click("Tuesday")
            click("Monday")
            waitFor("Tuesday, Wednesday, and Friday")
            waitFor { days(RoutineKind.Conjugation) == setOf(2, 3, 5) }
            assertEquals(setOf(1, 3, 5), days(RoutineKind.Reviews))
            assertEquals(setOf(1, 2, 3, 5), app.routine.days)
            click("Tuesday")
            click("Wednesday")
            waitFor { days(RoutineKind.Conjugation) == setOf(5) }
            // The last day stays.
            click("Friday")
            waitFor { days(RoutineKind.Conjugation) == setOf(5) }
            click("Every day")
            waitFor { days(RoutineKind.Conjugation) == Routine.ALL_DAYS }
            click("Back")
            waitFor("Mon, Wed, Fri")
        }
    }

    @Test
    fun aStepPutBackHasItsDaysAgain() = withApp { app ->
        // Without the flashcards the routine has two days, which they would have to do with.
        val before = Routine(items = listOf(RoutineItem(RoutineKind.Reviews), RoutineItem(RoutineKind.Readings, 1, days = setOf(2, 4))))
        app.uses(before)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Flashcards")
            click("Remove this step")
            waitFor("Step removed")
            waitFor { app.routine.days == setOf(2, 4) }
            click("Undo")
            waitFor { app.routine.items.size == 2 }
            assertEquals(listOf(Routine.ALL_DAYS, setOf(2, 4)), app.routine.items.map { app.routine.daysOf(it) })
        }
    }

    /** Nothing else moves when the last step goes, and the page says that there is none. */
    @Test
    fun theLastStepCanBeTakenOutAndPutBack() = withApp { app ->
        for ((width, height) in listOf(1440 to 1000, 412 to 1600)) {
            runBlocking { app.container.settings.update { it.copy(routine = Routine(), dailyGoal = 60) } }
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                fun change() = onNode(hasText("Change") and hasClickAction()).fetchSemanticsNode().boundsInRoot
                click("Settings")
                click("Routine")
                waitFor("Daily goal: 60 reviews")
                val before = change()
                click("Flashcards")
                waitFor("How much")
                // The step's page still shows for a moment while it closes.
                mainClock.autoAdvance = false
                onNode(hasContentDescription("Remove this step") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
                waitFor { app.routine.items.isEmpty() }
                repeat(20) {
                    mainClock.advanceTimeByFrame()
                    assertTrue(!shows("25"))
                }
                mainClock.autoAdvance = true
                waitFor("Step removed")
                waitFor("No steps yet")
                waitForIdle()
                assertEquals(before, change())
                click("Undo")
                waitFor("Daily goal: 60 reviews")
                assertTrue(!shows("No steps yet"))
                assertEquals(Routine(), app.routine)
            }
        }
        // Closed and opened again, it is still without steps.
        assertEquals(emptyList(), Routine.decode(Routine(items = emptyList()).encode()).items)
    }

    @Test
    fun aLessonCanWaitForADay() = withApp { app ->
        app.uses(trip)
        val today = runBlocking { app.container.routine.now()!!.isoDay }
        val names = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        val next = names[today % 7]
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Take the train")
            waitFor("It’s on your list now. Choose a day if it should wait until then.")
            click(next)
            waitFor("It comes onto your list on $next.")
            assertTrue(runBlocking { app.container.routine.now()!! }.status.items.none { it.item.kind.named })
            click("Back")
            waitFor("From $next")
            click("Take the train")
            click("Right away")
            waitFor("It’s on your list now. Choose a day if it should wait until then.")
            assertTrue(runBlocking { app.container.routine.now()!! }.status.items.any { it.item.kind.named })
        }
    }

    /** The page of a message says when a lesson will come once the routine is used, and then it does. */
    @Test
    fun aLessonInAMessageKeepsItsDate() = withApp { app ->
        val today = runBlocking { app.container.routine.now()!!.today }
        val names = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        val lesson = trip.items.last()
        fun from(ahead: Int) = trip.copy(items = trip.items.dropLast(1) + lesson.copy(days = setOf(Routine.isoDayOf(today + ahead)), from = today + ahead))
        for (ahead in listOf(2, -2)) {
            val name = names[Routine.isoDayOf(today + ahead) - 1]
            runDesktopComposeUiTest(width = 412, height = 1600) {
                setContent { Screens(app, launch = Launch.Received(RoutineCode.write(from(ahead))), onLaunchHandled = {}) }
                waitFor("Take the train")
                assertEquals(ahead > 0, shows("From $name"))
                click("Use this routine")
                waitFor { app.routine.items.lastOrNull()?.step == lesson.step }
                assertEquals(today + maxOf(ahead, 0), app.routine.items.last().from)
            }
            // Sent again for the week after, it is the routine they have, with the day it has there.
            runDesktopComposeUiTest(width = 412, height = 1600) {
                setContent { Screens(app, launch = Launch.Received(RoutineCode.write(from(if (ahead > 0) ahead else ahead + 7))), onLaunchHandled = {}) }
                waitFor("This is the routine you have now.")
                assertEquals(ahead > 0, shows("From $name"))
            }
            runBlocking { app.container.settings.update { it.copy(routine = Routine(), savedRoutines = emptyList()) } }
        }
    }

    @Test
    fun aWidePageHasTheDaysInTheList() = withApp { app ->
        app.uses(trip)
        runDesktopComposeUiTest(width = 1440, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            waitFor("Take the train")
            waitFor { onAllNodes(hasContentDescription("Tuesday") and hasClickAction()).fetchSemanticsNodes().size == 3 }
            // The first is that of the flashcards.
            click("Tuesday")
            waitFor { app.routine.daysOf(app.routine.items.first()) == setOf(1, 2, 3, 5) }
            assertEquals(setOf(1, 3, 5), app.routine.daysOf(app.routine.items[1]))
            click("On your list")
            click("From Monday")
            waitFor { app.routine.items.last().days == setOf(1) }
        }
    }

    @Test
    fun aWidePageOpensAStepBesideTheRoutine() = withApp { app ->
        app.uses(trip)
        runDesktopComposeUiTest(width = 1440, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            waitFor("Copy the message")
            click("Take the train")
            waitFor("It’s on your list now. Choose a day if it should wait until then.")
            assertTrue(!shows("Copy the message"))
            click("Close")
            waitFor("Copy the message")
            // The list stays while a step is chosen, changed, and taken out.
            click("Conjugation")
            waitFor("How much")
            waitFor("Take the train")
            click("Remove this step")
            waitFor("Copy the message")
            waitFor { app.routine.items.none { it.kind == RoutineKind.Conjugation } }
            click("Add a step")
            click("Common mistakes")
            waitFor("How much")
            click("Save")
            waitFor { app.routine.items.last().kind == RoutineKind.Mistakes }
            waitFor("Copy the message")
        }
    }

    @Test
    fun aWidePageHasTheReadyMadeRoutinesBesideTheSavedOnes() = withApp { app ->
        fun DesktopComposeUiTest.edges(text: String) = onNode(hasText(text, substring = true)).fetchSemanticsNode().boundsInRoot
        fun DesktopComposeUiTest.myRoutines() {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            waitFor("Verbs every day")
        }
        val seven = trip.copy(
            name = "Seven steps",
            items = trip.items + RoutineItem(RoutineKind.Readings, 1, days = setOf(1, 3)) + RoutineItem(RoutineKind.Expressions, 10) + RoutineItem(RoutineKind.Mistakes, 1),
        )
        runBlocking { app.container.settings.update { it.copy(routine = trip, savedRoutines = listOf(seven)) } }
        runDesktopComposeUiTest(width = 1440, height = 1000) {
            myRoutines()
            // Each panel has the first four steps and counts the rest.
            assertTrue(shows("3 more steps") && !shows("Expressions and idioms"))
            assertEquals(edges("Saved").top, edges("Ready to use").top)
            assertTrue(edges("Your goals, reminder").top > edges("Le or la, and a topic").bottom)
        }
        runDesktopComposeUiTest(width = 800, height = 1280) {
            myRoutines()
            assertEquals(edges("Saved").left, edges("Ready to use").left)
        }
    }

    @Test
    fun theDaysTakeTheWholeLineOfAPhone() = withApp { app ->
        app.uses(trip)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Conjugation")
            waitFor("How much")
            val days = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
                .map { onNode(hasContentDescription(it)).fetchSemanticsNode().boundsInRoot }.sortedBy { it.left }
            assertEquals(1, days.map { it.top }.toSet().size)
            assertTrue(days.all { it.width == 48f }, "$days")
            assertEquals(412f, days.first().left + days.last().right)
        }
    }

    @Test
    fun anUprightTabletHasTheMessageUnderTheRoutine() = withApp { app ->
        app.uses(trip)
        runDesktopComposeUiTest(width = 800, height = 1280) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            waitFor("Show my routine")
            assertTrue(texts().none { "Confetti" in it })
            waitFor("Copy the message")
        }
    }

    /** On Windows, another program can hold the clipboard for a moment. */
    @Test
    fun copyingSaysSoOnlyWhenItWorked() = withApp { app ->
        app.uses(trip)
        var busy = true
        var tries = 0
        val system = object : java.awt.datatransfer.Clipboard("test") {
            override fun setContents(contents: Transferable?, owner: ClipboardOwner?) {
                tries++
                check(!busy)
                super.setContents(contents, owner)
            }
        }
        val clipboard = object : Clipboard {
            @Suppress("OVERRIDE_DEPRECATION")
            override val nativeClipboard = system
            override suspend fun getClipEntry(): ClipEntry? = null
            override suspend fun setClipEntry(clipEntry: ClipEntry?) = Unit
        }
        runDesktopComposeUiTest(width = 800, height = 1280) {
            setContent { CompositionLocalProvider(LocalClipboard provides clipboard) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("Settings")
            click("Routine")
            click("Copy the message")
            waitFor { tries == 1 }
            waitForIdle()
            assertTrue(!shows("Message copied"))
            busy = false
            click("Copy the message")
            waitFor("Message copied")
            assertTrue("OuiLearn-routine:" in system.getData(DataFlavor.stringFlavor) as String)
        }
    }

    @Test
    fun routinesAreSavedUsedRenamedAndDeleted() = withApp { app ->
        app.uses(Routine(name = "Mine", items = listOf(RoutineItem(RoutineKind.LeOuLa, 5))))
        fun saved() = runBlocking { app.container.settings.current() }.savedRoutines.map { it.name }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            waitFor("My routines")
            waitFor("Ready to use, for A1")
            click("Three texts a week")
            waitFor("New routine")
            waitFor("Mon, Wed")
            waitFor("Fri")
            click("Save for later")
            waitFor { saved() == listOf("Three texts a week") }
            click("Verbs every day")
            click("Use it instead of “Mine”")
            waitFor { app.routine.name == "Verbs every day" }
            assertEquals(listOf("Mine", "Three texts a week"), saved())
            // Two taps to go back.
            click("Mine")
            waitFor("Use it beside “Verbs every day”")
            for (other in listOf("Save for later", "New routine")) assertTrue(onAllNodes(hasText(other) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isEmpty(), other)
            click("Use it instead of “Verbs every day”")
            waitFor { app.routine.name == "Mine" }
            assertEquals(listOf("Verbs every day", "Three texts a week"), saved())

            click("More for Verbs every day")
            click("Rename")
            val field = onAllNodes(hasSetTextAction()).onFirst()
            field.performTextClearance()
            field.performTextInput("Evenings")
            click("Save")
            waitFor { saved() == listOf("Evenings", "Three texts a week") }
            click("More for Evenings")
            click("Delete")
            waitFor("Routine deleted")
            waitFor { saved() == listOf("Three texts a week") }
            click("Undo")
            waitFor { saved() == listOf("Evenings", "Three texts a week") }
        }
    }

    /** The code leaves a link out of a name, since it can come from anyone. The learner's own keeps it. */
    @Test
    fun aSavedRoutineNamedByALinkIsStillThatOne() = withApp { app ->
        val name = "www.example.org week 3"
        runBlocking { app.container.routines.save(Routine(name = name, items = listOf(RoutineItem(RoutineKind.LeOuLa, 5)))) }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            // The routine in use is as a new one would be, so this only leads back to it.
            click("New routine")
            waitFor("Add a step")
            assertTrue(!shows("Routine changed"))
            click("Change")
            click(name)
            waitFor("Use this routine")
            assertTrue(!shows("Save for later"))
            click("Use this routine")
            waitFor { app.routine.name == name }
            assertEquals(listOf<String?>(null), runBlocking { app.container.settings.current() }.savedRoutines.map { it.name })
        }
    }

    @Test
    fun withTwentySavedNothingIsLost() = withApp { app ->
        runBlocking { repeat(Routine.MAX_SAVED) { app.container.routines.save(Routine(name = "R$it")) } }
        runDesktopComposeUiTest(width = 412, height = 2400) {
            setContent { Screens(app, launch = Launch.Received(RoutineCode.write(trip)), onLaunchHandled = {}) }
            waitFor("My routines has room for 20. Delete one to make room for another.")
            assertTrue(!shows("Save for later"))
            onAllNodes(hasText("Use this routine")).onFirst().assertIsNotEnabled()
            // Its steps can still be added.
            click("Add to mine")
            waitFor { app.routine.items.size == 4 }
            assertEquals(20, runBlocking { app.container.settings.current() }.savedRoutines.size)
        }
    }

    @Test
    fun aReminderNamesWhatIsLeft() = withApp { app ->
        fun says(french: Boolean) = runBlocking { trip.items.map { app.container.reminderItem(ItemStatus(it, 0), french) } }
        assertEquals(listOf("Flashcard reviews: 25", "Passé composé: 10", "Food and cooking: 10", "the lesson “Take the train”"), says(french = false))
        app.languages.setLanguage(AppLanguage.French)
        val french = says(french = true)
        assertEquals("Passé composé\u00a0: 10", french[1])
        assertTrue(french[3].startsWith("la leçon «\u00a0"), french[3])
    }

    @Test
    fun aReminderNamesThreeStepsAndCountsTheRest() = withApp { app ->
        fun says(steps: Int, french: Boolean) = runBlocking { app.container.reminderText((trip.items + trip.items).take(steps).map { ItemStatus(it, 0) }, french) }
        val three = "Flashcard reviews: 25, Passé composé: 10, Food and cooking: 10"
        assertEquals("Still to do today: $three", says(3, french = false))
        assertEquals("Still to do today: ${three.replace(", ", "; ")}; and 1 more step", says(4, french = false))
        assertEquals("Still to do today: ${three.replace(", ", "; ")}; and 5 more steps", says(8, french = false))
        app.languages.setLanguage(AppLanguage.French)
        assertTrue(says(4, french = true).endsWith("\u00a0; et encore 1 étape"), says(4, french = true))
        assertTrue(says(8, french = true).endsWith("\u00a0; et encore 5 étapes"), says(8, french = true))
    }

    @Test
    fun everyTenseCanBeAStep() = withApp { app ->
        for (tense in VerbTense.entries) {
            val item = RoutineItem(RoutineKind.Conjugation, 10, tense.name)
            assertEquals(item, item.sanitized())
            assertTrue(runBlocking { app.container.reminderItem(ItemStatus(item, 0), french = false) }.endsWith(": 10"))
        }
    }

    private fun DesktopComposeUiTest.texts(): List<String> =
        onAllNodes(hasText("", substring = true)).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } }

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil("“$text” shows", 30_000) { shows(text) }

    private fun DesktopComposeUiTest.shows(text: String): Boolean =
        onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(condition: () -> Boolean) = waitUntil(timeoutMillis = 30_000, condition = condition)

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction()
        waitUntil("“$name” can be clicked", 30_000) { inFront(button).fetchSemanticsNodes().isNotEmpty() }
        inFront(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) = withDesktopApp(english = EnglishChoice.UK, test = test)
}
