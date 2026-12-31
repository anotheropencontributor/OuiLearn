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
import androidx.compose.ui.test.runDesktopComposeUiTest
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.FirstWeeksOffer
import app.ouilearn.data.Settings
import app.ouilearn.ui.platform.nowMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The plan for the first two weeks, in the whole app: the one question about it, its page, and its two weeks in use. */
@OptIn(ExperimentalTestApi::class)
class FirstWeeksTest {
    private val question = "A plan for the next two weeks?"
    private val day = 86_400_000L

    private val DesktopApp.settings: Settings get() = runBlocking { container.settings.current() }

    /** Study on each of the days [ago], and all of today's cards with [today]. */
    private fun DesktopApp.studied(vararg ago: Int, today: Boolean = true) = runBlocking {
        val s = settings
        for (n in ago) container.study.buildQueue(s, now = nowMillis() - n * day).take(2).forEach { container.study.grade(it, Rating.Easy, s, 2_000, nowMillis() - n * day) }
        if (today) while (true) container.study.buildQueue(s).ifEmpty { break }.forEach { container.study.grade(it, Rating.Easy, s, 2_000, nowMillis()) }
    }

    private fun small(s: Settings) = s.copy(dailyGoal = 5, newPerDay = 2, startLevel = Level.A1)

    private fun DesktopComposeUiTest.isNotAsked() {
        waitFor("Next for you", substring = true)
        repeat(20) { waitForIdle(); mainClock.advanceTimeBy(200) }
        assertFalse(shows(question))
    }

    @Test
    fun theThirdDayAsksOnceAndNoIsFinal() = withApp(::small) { app ->
        app.studied(3, 2)
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor(question)
            assertTrue(shows("chosen for level A1", substring = true))
            click("No thanks")
            waitUntil(timeoutMillis = 30_000) { !shows(question) }
            waitUntil(timeoutMillis = 30_000) { FirstWeeksOffer.KEY in app.settings.declinedOffers }
        }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            isNotAsked()
            // It is still there for whoever looks for it.
            click("Progress")
            click("See a plan for two weeks")
            waitFor("Start today")
        }
        assertNull(app.settings.routine.course)
    }

    /** A word that an update gave to the other region is asked about under Next for you, and nothing else on that visit. */
    @Test
    fun itWaitsForAnOfferOnThePage() = withApp({ small(it).copy(region = Region.Quebec, studyOtherRegion = false) }) { app ->
        app.studied(3, 2)
        runBlocking { app.container.study.grade(app.container.study.cards("lx-yaourt-noun").first(), Rating.Easy, app.settings, 2_000, nowMillis() - 2 * day) }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitUntil("the offer", 60_000) { assertFalse(shows(question)); shows("Leave it paused") }
            click("Leave it paused")
            waitUntil(timeoutMillis = 30_000) { !shows("Leave it paused") }
            isNotAsked()
            click("Browse")
            click("Today")
            waitFor(question)
        }
    }

    @Test
    fun itStartsTodayAndTheSecondWeekFollows() = withApp(::small) { app ->
        app.studied(3, 2)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor(question)
            click("See the plan")
            waitFor("Two weeks to get going")
            assertTrue(shows("Week 1: Finding a rhythm") && shows("Week 2: A little more"))
            click("Start today")
            waitFor("Routine changed")
            waitUntil(timeoutMillis = 30_000) { app.settings.routine.week == 1 }
            val lesson = app.settings.routine.items.first { it.kind == RoutineKind.NamedLesson }
            val title = runBlocking { app.container.content.lessons().lessons.first { it.id == lesson.of }.title }
            waitFor(title)
            assertFalse(shows(question))
            click("Undo")
            waitUntil(timeoutMillis = 30_000) { app.settings.routine.course == null }
            waitUntil(timeoutMillis = 30_000) { app.settings.savedRoutines.isEmpty() && runBlocking { app.container.courses.all() }.isEmpty() }
        }
    }

    @Test
    fun nobodyIsAskedTooSoonOrWithARoutineOrWithCardsLeft() {
        val cases = listOf<Pair<String, (DesktopApp) -> Unit>>(
            "on the second day" to { app -> app.studied(1) },
            "with cards left" to { app -> app.studied(3, 2, today = false) },
            "with a routine" to { app ->
                app.studied(3, 2)
                runBlocking { app.container.settings.update { it.copy(routine = it.routine.copy(days = setOf(1, 2, 3))) } }
            },
        )
        for ((case, prepare) in cases) withApp(::small) { app ->
            prepare(app)
            runDesktopComposeUiTest(width = 412, height = 867) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                isNotAsked()
            }
            assertEquals(emptySet(), app.settings.declinedOffers, case)
        }
    }

    /** My routines lists it first among those that come with the app, until the learner has it. */
    @Test
    fun myRoutinesHasItUntilItIsKept() = withApp(::small) { app ->
        runDesktopComposeUiTest(width = 1280, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            click("Two weeks to get going")
            click("Start today")
            waitFor("2 weeks · Starts today")
            assertFalse(shows("Flashcards, and on most days a lesson, a text, or some practice"))
        }
    }

    /** Whoever picked a level that was too easy, or finished one, gets the plan of the new level in place of the old. */
    @Test
    fun myRoutinesHasItAgainAtAnotherLevel() = withApp(::small) { app ->
        fun myRoutines(test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 1280, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            test()
        }
        val line = "Flashcards, and on most days a lesson, a text, or some practice"
        myRoutines {
            click("Two weeks to get going")
            click("Start today")
            waitFor("2 weeks · Starts today")
        }
        val easy = app.settings.routine
        runBlocking { app.container.settings.update { it.copy(startLevel = Level.B1) } }
        myRoutines {
            click(line)
            waitFor("You already have a routine with this name.", substring = true)
            click("Start today")
            waitFor("2 weeks · Starts today")
            assertFalse(shows(line))
        }
        val course = runBlocking { app.container.courses.all() }.single()
        assertEquals(course.id, app.settings.routine.course)
        val levels = runBlocking { app.container.content.lessons().lessons.associate { it.id to it.level } }
        assertEquals(setOf(Level.A1), easy.items.mapNotNull { levels[it.of] }.toSet())
        assertEquals(setOf(Level.B1), app.settings.routine.items.mapNotNull { levels[it.of] }.toSet())
    }

    private fun named(text: String, substring: Boolean = false) = hasText(text, substring) or hasContentDescription(text, substring)

    private fun DesktopComposeUiTest.shows(text: String, substring: Boolean = false) =
        onAllNodes(named(text, substring)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String, substring: Boolean = false) = waitUntil("“$text” shows", 60_000) { shows(text, substring) }

    private fun DesktopComposeUiTest.click(text: String) {
        val button = named(text) and hasClickAction()
        waitUntil("“$text” can be clicked", 60_000) { onAllNodes(button).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(change: (Settings) -> Settings, test: (DesktopApp) -> Unit) = withDesktopApp({ change(pastSetup(it)) }, test = test)
}
