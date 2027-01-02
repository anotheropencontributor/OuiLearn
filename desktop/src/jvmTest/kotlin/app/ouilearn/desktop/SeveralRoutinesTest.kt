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
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The learner's own routine and those of their classes, in use at the same time in the whole app. */
@OptIn(ExperimentalTestApi::class)
class SeveralRoutinesTest {
    private val DesktopApp.settings get() = runBlocking { container.settings.current() }
    private val DesktopApp.today get() = runBlocking { container.routine.now()!!.today }

    private fun item(kind: RoutineKind, target: Int = 5, of: String? = null) = RoutineItem(kind, target, of)
    private val own = Routine(items = listOf(RoutineItem(RoutineKind.Reviews), item(RoutineKind.LeOuLa, 10), item(RoutineKind.Expressions)))
    private val club = Routine(name = "Club", items = listOf(item(RoutineKind.LeOuLa, 15), item(RoutineKind.SmallWords)))

    /** Two weeks that began seven days ago, or [ahead] days later than that. */
    private fun evening(app: DesktopApp, ahead: Int = 0) = (app.today - 7 + ahead).let { start ->
        Course("Evenings", listOf(CourseWeek(1, start, "Food", listOf(item(RoutineKind.LinkingWords))), CourseWeek(2, start + 7, "Travel", listOf(item(RoutineKind.LinkingWords), item(RoutineKind.LeOuLa, 20)))))
    }

    private fun DesktopApp.uses(vararg beside: Routine) = runBlocking {
        container.settings.update { it.copy(routine = own) }
        for (routine in beside) checkNotNull(container.routines.useBeside(routine))
    }

    private val others = arrayOf(
        Routine(name = "Verbs", items = listOf(item(RoutineKind.Conjugation))),
        Routine(name = "Evenings", items = listOf(item(RoutineKind.LinkingWords), item(RoutineKind.LeOuLa, 5))),
        Routine(name = "Exam", items = listOf(item(RoutineKind.Mistakes, 1), item(RoutineKind.LeOuLa, 20))),
    )

    private fun DesktopApp.usesWeek(course: Course, week: Int) = runBlocking { checkNotNull(container.routines.useBeside(course.week(week)!!.toUse(course.name, container.courses.keep(course).id))) }

    @Test
    fun aMessageGoesBesideTheRoutineInUse() = withApp { app ->
        app.uses()
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(RoutineCode.write(club)), onLaunchHandled = {}) }
            waitFor("Use it instead of your routine")
            waitFor("With all of them, your fullest day has 3 steps, not counting flashcards.")
            click("Use it beside your routine")
            waitFor("Now in use")
            waitFor { app.settings.routinesInUse.map { it.name } == listOf(null, "Club") }
            click("Undo")
            waitFor { app.settings.besideRoutines.isEmpty() }
            assertEquals(own.items, app.settings.routine.items)
            assertEquals(emptyList(), app.settings.savedRoutines)
        }
    }

    @Test
    fun aSixthRoutineWaitsUntilOneIsPaused() = withApp { app ->
        app.uses(club, *others)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(RoutineCode.write(Routine(name = "Sixth", items = listOf(item(RoutineKind.Constructions))))), onLaunchHandled = {}) }
            waitFor("You’re using 5 routines, the most there can be. Pause one in My routines to use this one.")
            onAllNodes(hasText("Use it beside your routines")).onFirst().assertIsNotEnabled()
            assertTrue(texts().none { "instead of" in it })
            click("Save for later")
            waitFor { app.settings.savedRoutines.any { it.name == "Sixth" } }
            assertEquals(5, app.settings.routinesInUse.size)
        }
    }

    /** What one asks for counts for the others, each step stands there once, and the card says whose it is. */
    @Test
    fun theCardOnTodayHasTheStepsOfAll() = withApp { app ->
        app.uses(club)
        runBlocking { repeat(12) { app.container.activityProgress.recordGenderRight() } }
        for (width in listOf(412, 1440)) runDesktopComposeUiTest(width = width, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Active routines")
            waitFor { texts().any { "12 of 15" in it } }
            waitFor { texts().any { "Both your routines" in it || "Your routine and Club" in it } }
            assertTrue(texts().any { it == "0 of 3 done" }, "${texts()}")
        }
    }

    /** The card has a line for the next step of each, which two of them have in common here. A step says how many ask for it, or on the routine page which ones. */
    @Test
    fun fiveRoutinesEachHaveALineOnToday() = withApp { app ->
        app.uses(club, *others)
        for (width in listOf(412, 1440)) runDesktopComposeUiTest(width = width, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("4 of your routines")
            for (step in listOf("Le or la?", "Conjugation", "Linking words", "Common mistakes")) waitFor(step)
            waitFor("2 more steps")
            click("Active routines")
            waitFor { texts().any { "also in Club, Evenings, and Exam" in it } }
        }
    }

    @Test
    fun theRoutinePageShowsOneAtATimeAndChangesOnlyThatOne() = withApp { app ->
        app.uses(club)
        for (width in listOf(412, 1440)) runDesktopComposeUiTest(width = width, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            waitFor("For all active routines")
            waitFor { texts().any { "also in Club" in it } }
            assertTrue(!shows("Small words"))
            click("Club")
            waitFor("Small words")
            waitFor { texts().any { "also in your own routine" in it } }
            click("Small words")
            click("Remove this step")
            waitFor { app.settings.besideRoutines.single().items.map { it.kind } == listOf(RoutineKind.LeOuLa) }
            assertEquals(own.items, app.settings.routine.items)
            click("Undo")
            waitFor { app.settings.besideRoutines.single().items.size == 2 }
        }
    }

    @Test
    fun oneIsPutFirstRenamedPausedAndTakenBack() = withApp { app ->
        app.uses(club)
        fun names() = app.settings.routinesInUse.map { it.name }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            waitFor("Active routines")
            click("More for Club")
            click("Put first")
            waitFor { names() == listOf("Club", null) }
            // The page follows a moment after the save, and until then the menu is that of the second place.
            waitFor { texts().indexOf("Club") < texts().indexOf("Your routine") }
            click("More for Club")
            click("Rename")
            onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("Library")
            click("Save")
            waitFor { names() == listOf("Library", null) }
            click("More for Library")
            click("Pause")
            waitFor("Paused, and kept in My routines")
            waitFor { names() == listOf(null) }
            assertEquals(listOf<String?>("Library"), app.settings.savedRoutines.map { it.name })
            click("Undo")
            waitFor { names() == listOf("Library", null) }
            assertEquals(emptyList(), app.settings.savedRoutines)
        }
    }

    /** Putting one first gives it and the one before it each other's numbers. The page behind keeps to the one it had. */
    @Test
    fun thePageKeepsToTheRoutineThatIsPutFirst() = withApp { app ->
        app.uses(club, *others)
        fun first() = app.settings.routinesInUse.first().name
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Club")
            waitFor("Small words")
            click("Change")
            click("More for Club")
            click("Put first")
            waitFor { first() == "Club" }
            click("Back")
            waitFor("Small words")
            // And when it is another that goes before it.
            click("Change")
            click("More for Verbs")
            click("Put first")
            waitFor { first() == "Verbs" }
            click("Back")
            waitFor("Small words")
            click("More options")
            click("Pause")
            waitFor { app.settings.routinesInUse.none { it.name == "Club" } }
            waitFor("Conjugation")
            click("Undo")
            waitFor("Small words")
        }
    }

    /** A new name must not make the page lose the routine once another is put before it. */
    @Test
    fun thePageKeepsToARoutineThatWasRenamed() = withApp { app ->
        app.uses(club)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            waitFor("Expressions and idioms")
            click("More options")
            click("Rename")
            onNode(hasSetTextAction()).performTextReplacement("Evening plan")
            click("Save")
            waitFor { app.settings.routine.name == "Evening plan" }
            waitFor("Evening plan")
            click("Change")
            click("More for Club")
            click("Put first")
            waitFor { app.settings.routine.name == "Club" }
            click("Back")
            waitFor("Expressions and idioms")
        }
    }

    /** The name is that of all its weeks, so the next one doesn't bring the old name back. */
    @Test
    fun aWeekIsRenamedWithItsWholeRoutine() = withApp { app ->
        app.uses(club)
        app.usesWeek(evening(app), 1)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Evenings")
            waitFor("Linking words")
            click("More options")
            click("Rename")
            onNode(hasSetTextAction()).performTextReplacement("Night class")
            click("Save")
            waitFor { app.settings.besideRoutines.last().name == "Night class" }
            waitFor { runBlocking { app.container.courses.all() }.single().course.name == "Night class" }
            click("Use week 2")
            waitFor { app.settings.besideRoutines.last().let { it.week == 2 && it.name == "Night class" } }
        }
    }

    /** The routine page has a way back to fewer, and My routines says why there can't be a new one. */
    @Test
    fun oneIsPausedFromItsOwnPage() = withApp { app ->
        app.uses(club, *others)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            waitFor("You’re using 5 routines, the most there can be. Pause one to use another.")
            onAllNodes(hasText("New routine") and hasClickAction()).onFirst().assertIsNotEnabled()
            click("Back")
            click("Club")
            waitFor("Small words")
            click("More options")
            click("Pause")
            waitFor("Paused, and kept in My routines")
            waitFor { app.settings.routinesInUse.map { it.name } == listOf(null, "Verbs", "Evenings", "Exam") }
            waitFor { shows("Expressions and idioms") }
            click("Undo")
            waitFor { app.settings.routinesInUse.map { it.name } == listOf(null, "Club", "Verbs", "Evenings", "Exam") }
        }
    }

    /** Once read, a message doesn't come up again on the next page. */
    @Test
    fun aMessageStaysWithItsPage() = withApp { app ->
        app.uses(club, *others)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            for (name in listOf("Club", "Verbs")) {
                click("More for $name")
                click("Pause")
                waitFor { app.settings.routinesInUse.none { it.name == name } }
                waitFor("Paused, and kept in My routines")
            }
            assertEquals(1, onAllNodes(hasText("Undo")).fetchSemanticsNodes().size)
            mainClock.advanceTimeBy(1_500)
            assertTrue(shows("Undo"))
            click("Back")
            waitFor("For all active routines")
            mainClock.advanceTimeBy(1_500)
            assertTrue(!shows("Undo") && !shows("Paused, and kept in My routines"))
            click("Back")
            click("Today")
            waitFor("Active routines")
            mainClock.advanceTimeBy(1_500)
            assertTrue(!shows("Undo"))
        }
    }

    /** A step that is put back goes into the routine it was in, whatever its number is by then. */
    @Test
    fun aStepComesBackIntoItsOwnRoutine() = withApp { app ->
        app.uses(club)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Club")
            click("Small words")
            click("Remove this step")
            waitFor { app.settings.besideRoutines.single().items.size == 1 }
            runBlocking { app.container.routines.putFirst(1) }
            click("Undo")
            waitFor { app.settings.routine.items.size == 2 }
            assertEquals(club.items.map { it.step }, app.settings.routine.items.map { it.step })
            assertEquals(own.items.map { it.step }, app.settings.besideRoutines.single().items.map { it.step })
        }
    }

    @Test
    fun aNewWeekTakesThePlaceOfItsOwnLastOne() = withApp { app ->
        app.uses(club)
        app.usesWeek(evening(app), 1)
        for (width in listOf(360, 1440)) runDesktopComposeUiTest(width = width, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Week 2 has started")
            waitFor { texts().any { "Evenings" in it } }
            assertEquals(1, onAllNodes(hasText("Use week 2") or hasContentDescription("Use week 2")).fetchSemanticsNodes().size)
            click("Use week 2")
            waitFor { app.settings.besideRoutines.map { it.week } == listOf(null, 2) }
            assertEquals(own.items, app.settings.routine.items)
            click("Undo")
            waitFor { app.settings.besideRoutines.map { it.week } == listOf(null, 1) }
        }
    }

    /** The teacher sends the plan again, and it takes the place of the one it was, wherever that is. */
    @Test
    fun aNewerCopyOfOneTakesItsPlaceAndLeavesTheOthers() = withApp { app ->
        app.uses(club)
        val course = evening(app).let { it.copy(weeks = it.weeks.map { week -> week.copy(start = Routine.mondayFor(app.today) + 7 * (week.number - 2)) }) }
        app.usesWeek(course, 1)
        val newer = course.copy(weeks = course.weeks.map { it.copy(items = it.items + item(RoutineKind.Mistakes)) })
        val message = runBlocking { app.container.courses.message(newer, whole = true) }.first
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.Received(message), onLaunchHandled = {}) }
            waitFor("Use week 2")
            assertTrue(texts().none { "beside" in it || "instead of" in it }, "${texts()}")
            click("Use week 2")
            waitFor { app.settings.besideRoutines.map { it.week } == listOf(null, 2) }
            assertEquals(RoutineKind.Mistakes, app.settings.besideRoutines.last().items.last().kind)
            assertEquals(own.items, app.settings.routine.items)
            assertEquals(1, runBlocking { app.container.courses.all() }.size)
        }
    }

    /** Kept while it is still to come, it is offered on its first day and goes beside the others. */
    @Test
    fun aRoutineThatStartsGoesBesideTheOthers() = withApp { app ->
        app.uses(club)
        val id = runBlocking { app.container.courses.keep(evening(app, ahead = 8)).id }
        runBlocking { app.container.courses.start(id, app.today) }
        runDesktopComposeUiTest(width = 412, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Evenings starts today")
            click("Use week 1")
            waitFor("Now in use")
            waitFor { app.settings.routinesInUse.map { it.name } == listOf(null, "Club", "Evenings") }
            assertTrue(!shows("Evenings starts today"))
        }
    }

    @Test
    fun aRoutineWhoseLastWeekIsOverIsPutAway() = withApp { app ->
        app.uses()
        app.usesWeek(evening(app, ahead = -7), 2)
        for (width in listOf(412, 1440)) runDesktopComposeUiTest(width = width, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("The last week is over")
            click("Put away")
            waitFor { app.settings.besideRoutines.isEmpty() }
            assertEquals(1, runBlocking { app.container.courses.all() }.size)
            waitFor("Your routine")
            click("Undo")
            waitFor { app.settings.besideRoutines.map { it.week } == listOf(2) }
        }
    }

    /** With flashcards alone in all of them, **Add** leads to the learner's own, also when a class comes first. */
    @Test
    fun aStepAddedFromTodayGoesToTheLearnersOwnRoutine() = withApp { app ->
        val cards = listOf(RoutineItem(RoutineKind.Reviews))
        runBlocking { app.container.settings.update { it.copy(routine = Routine(items = cards)) } }
        app.usesWeek(Course("Evenings", listOf(CourseWeek(1, null, null, listOf(RoutineItem(RoutineKind.NewWords))))), 1)
        runBlocking { app.container.routines.putFirst(1) }
        assertEquals(listOf("Evenings", null), app.settings.routinesInUse.map { it.name })
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Add a step")
            click("Le or la?")
            waitFor("A step in your routine")
            click("Save")
            waitFor { app.settings.besideRoutines.single().items.any { it.kind == RoutineKind.LeOuLa } }
            assertEquals(1, app.settings.routine.items.size)
        }
    }

    /** Two without a name have numbers on every page, and the one left alone has none. */
    @Test
    fun routinesWithoutANameAreNumbered() = withApp { app ->
        app.uses(club.copy(name = null))
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor { texts().any { "Your routine 1" in it } && texts().any { "Your routine 2" in it } }
            click("Settings")
            click("Routine")
            waitFor { texts().any { "also in Your routine 2" in it } }
            click("Your routine\u00A02")
            waitFor("Small words")
            click("Add a step")
            waitFor("Linking words")
            waitForIdle()
            // The line is there from the first frames, or the page would move down as it slides in.
            mainClock.autoAdvance = false
            inFront(hasText("Linking words") and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            repeat(3) { mainClock.advanceTimeByFrame() }
            onNode(hasText("A step in “Your routine\u00A02”")).assertExists()
            mainClock.autoAdvance = true
            click("Back")
            click("Close")
            click("Change")
            click("More for Your routine\u00A02")
            click("Pause")
            waitFor { app.settings.besideRoutines.isEmpty() }
            waitFor("Your routine")
            assertTrue(texts().none { "Your routine 1" in it }, "${texts()}")
        }
    }

    /** The page would stand for the first routine then, and **Save** would put the step into none. */
    @Test
    fun theStepPageOfARoutineTakenOutOfUseCloses() = withApp { app ->
        app.uses(club)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Club")
            waitFor("Small words")
            click("Add a step")
            click("Linking words")
            waitFor("A step in “Club”")
            runBlocking { app.container.routines.pause(1) }
            waitFor { !shows("Save") && shows("Expressions and idioms") }
            assertEquals(own.items, app.settings.routine.items)
        }
    }

    private fun DesktopComposeUiTest.texts(): List<String> =
        onAllNodes(hasText("", substring = true)).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text.replace('\u00A0', ' ') } }

    private fun DesktopComposeUiTest.waitFor(text: String) =
        try {
            waitUntil("“$text” shows", 30_000) { shows(text) }
        } catch (e: Throwable) {
            throw AssertionError("“$text” doesn’t show. Shown: ${texts()}", e)
        }

    private fun DesktopComposeUiTest.shows(text: String): Boolean =
        onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(condition: () -> Boolean) =
        try {
            waitUntil(timeoutMillis = 30_000, condition = condition)
        } catch (e: Throwable) {
            throw AssertionError("Shown: ${texts()}", e)
        }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil("“$name” can be clicked", 30_000) { inFront(button).fetchSemanticsNodes().isNotEmpty() }
        inFront(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }, EnglishChoice.UK, test = test)
}
