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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.routine.ItemStatus
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.text.VerbTense
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.Launch
import app.ouilearn.ui.routine.reminderItem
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

/** The routine's own pages, and a routine sent from one learner to another, in the whole app. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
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
            waitFor("A step in your routine")
            waitUntil { app.routine.items.size == 2 }
            assertEquals(RoutineItem(RoutineKind.Conjugation, 20, "Imparfait"), app.routine.items.last())
            click("Increase, Right answers")
            waitUntil { app.routine.items.last().target == 25 }
            // Another tense keeps the amount and the place.
            click("Change")
            click("Subjonctif")
            waitUntil { app.routine.items.last() == RoutineItem(RoutineKind.Conjugation, 25, "Subjonctif") }
            waitFor("Subjonctif")
            click("Remove this step")
            waitFor("Step removed")
            waitUntil { app.routine.items.size == 1 }
            click("Undo")
            waitUntil { app.routine.items.size == 2 }
            assertEquals(RoutineItem(RoutineKind.Conjugation, 25, "Subjonctif"), app.routine.items.last())
        }
    }

    @Test
    fun theNumbersOfTheCardsAreThoseOfSettings() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Flashcards")
            click("Increase, Daily goal")
            waitUntil { runBlocking { app.container.settings.current() }.dailyGoal == 30 }
            click("Back")
            waitFor("Daily goal: 30 reviews")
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
            waitFor("Finished")
            click(lesson.title)
            waitUntil { app.routine.items.size == 2 }
            assertEquals(RoutineItem(RoutineKind.NamedLesson, 1, lesson.id, again = true), app.routine.items.last())
            waitFor("${lesson.level.name} · until it’s finished")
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
            click("Use this routine")
            waitFor("Routine changed")
            waitUntil { app.routine.name == "Avant le voyage" }
            assertTrue(app.routine.samePlanAs(trip))
            click("Undo")
            waitUntil { app.routine.name == "Mine" }
            assertEquals(mine.items, app.routine.items)
            assertEquals(emptyList(), runBlocking { app.container.settings.current() }.savedRoutines)
        }
    }

    @Test
    fun aRoutineSharedFromAnotherAppOpensAtOnceAndItsStepsCanBeAdded() = withApp { app ->
        val launch = Launch.shared("Regarde :\n${RoutineCode.write(trip)}")
        assertTrue(launch is Launch.Routine)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = launch, onLaunchHandled = {}) }
            waitFor("New routine")
            waitFor("Take the train")
            click("Add to mine")
            waitFor("Steps added to your routine")
            waitFor("Show my routine")
            waitUntil { app.routine.items.size == 4 }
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
            setContent { Screens(app, launch = Launch.Routine(RoutineCode.write(trip)), onLaunchHandled = {}) }
            click("Do it again, Take the train")
            waitFor("A routine has room for 12 steps. Remove one to add another.")
            assertTrue(!shows("Add to mine"))
            click("Use this routine")
            waitUntil { app.routine.items.any { it.again } }
            waitFor("Show my routine")
            click("Change")
            click("Rename")
            waitFor("Name of the routine")
        }
    }

    @Test
    fun whatIsLeftOutIsSaidAndTheSameRoutineOffersNothing() = withApp { app ->
        val more = trip.copy(items = trip.items + RoutineItem(RoutineKind.NamedText, 1, "a-text-of-later"))
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Routine(RoutineCode.write(more)), onLaunchHandled = {}) }
            waitFor("1 step is left out, because this version of OuiLearn doesn’t have it. Update the app to get it.")
        }
        app.uses(trip)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Routine(RoutineCode.write(trip)), onLaunchHandled = {}) }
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
            waitFor("Go back to “Mine”")
            click("Carry on with the rest")
            waitUntil { app.routine.items.none { it.kind.named } }
            assertEquals(3, app.routine.items.size)
        }
    }

    @Test
    fun aReminderNamesWhatIsLeft() = withApp { app ->
        fun says(french: Boolean) = runBlocking { trip.items.map { app.container.content.reminderItem(ItemStatus(it, 0), french) } }
        assertEquals(listOf("Flashcard reviews: 25", "Passé composé: 10", "Food and cooking: 10", "the lesson “Take the train”"), says(french = false))
        app.languages.setLanguage(AppLanguage.French)
        val french = says(french = true)
        assertEquals("Passé composé\u00a0: 10", french[1])
        assertTrue(french[3].startsWith("la leçon «\u00a0"), french[3])
    }

    @Test
    fun everyTenseCanBeAStep() = withApp { app ->
        for (tense in VerbTense.entries) {
            val item = RoutineItem(RoutineKind.Conjugation, 10, tense.name)
            assertEquals(item, item.sanitized())
            assertTrue(runBlocking { app.container.content.reminderItem(ItemStatus(item, 0), french = false) }.endsWith(": 10"))
        }
    }

    private fun DesktopComposeUiTest.texts(): List<String> =
        onAllNodes(hasText("", substring = true)).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } }

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil("“$text” shows", 30_000) { shows(text) }

    private fun DesktopComposeUiTest.shows(text: String): Boolean =
        onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitUntil(condition: () -> Boolean) = waitUntil(timeoutMillis = 10_000, condition = condition)

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction()
        waitUntil("“$name” can be clicked", 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) {
        // Past setup the pages have a lifecycle, which checks that it is on the main thread; the
        // test runs its composition off the Swing thread.
        Dispatchers.setMain(Dispatchers.Unconfined)
        val before = Locale.getDefault()
        val app = DesktopApp(Files.createTempDirectory("ouilearn").toFile(), "test")
        try {
            app.languages.defaultOnFirstSetup()
            app.languages.setLanguage(AppLanguage.English)
            app.languages.setEnglish(EnglishChoice.UK) {}
            app.start()
            runBlocking {
                withTimeout(180_000) { app.container.deckReady.first { it } }
                app.container.settings.update { it.copy(onboarded = true, tutorialSeen = true, animations = false) }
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
