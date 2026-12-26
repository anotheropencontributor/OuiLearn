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
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.FewerNew
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyMode
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.platform.nowMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The question whether to learn fewer new words a day, over Today in the whole app. */
@OptIn(ExperimentalTestApi::class)
class FewerNewTest {
    private val question = "Fewer new words a day?"
    private val day = 86_400_000L

    private val DesktopApp.settings: Settings get() = runBlocking { container.settings.current() }

    /** Six words learned six days ago and due since, one more on each of the days between, and with [today] one today. */
    private fun DesktopApp.studied(today: Boolean = true) = runBlocking {
        val s = settings
        for ((ago, count) in listOf(6 to 6, 3 to 1, 1 to 1, 0 to if (today) 1 else 0)) {
            var at = nowMillis() - ago * day
            container.study.buildQueue(s, mode = StudyMode.NewOnly, now = at).take(count).forEach { new ->
                var card = new
                while (card.state != CardState.Review) card = container.study.grade(card, Rating.Good, s, 2_000, at++).first
            }
        }
    }

    /** At A1, and past the days of the plan for the first weeks. */
    private fun behind(s: Settings) = s.copy(firstDays = false, dailyGoal = 5, newPerDay = 15, maxReviewsPerDay = 3, startLevel = Level.A1, declinedOffers = setOf("first-weeks"))

    private fun DesktopComposeUiTest.isNotAsked() {
        waitFor("New words are paused until", substring = true)
        repeat(20) { waitForIdle(); mainClock.advanceTimeBy(200) }
        assertFalse(shows(question))
    }

    @Test
    fun keepingTheNumberIsFinal() = withApp { app ->
        app.studied()
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor(question)
            assertTrue(shows("daily maximum of 3", substring = true) && shows("With 8 new words a day instead of 15", substring = true))
            click("Keep 15")
            waitUntil(timeoutMillis = 30_000) { FewerNew.KEY in app.settings.declinedOffers }
            isNotAsked()
        }
        assertEquals(15, app.settings.newPerDay)
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            isNotAsked()
        }
    }

    @Test
    fun aYesChangesTheNumberInSettings() = withApp { app ->
        app.studied()
        runDesktopComposeUiTest(width = 1280, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor(question)
            click("Change to 8")
            waitUntil(timeoutMillis = 30_000) { app.settings.newPerDay == 8 }
            isNotAsked()
        }
        assertEquals(setOf("first-weeks", FewerNew.KEY), app.settings.declinedOffers)
    }

    /** Today itself leads to Settings before the first answer of the day. */
    @Test
    fun whoeverLowersTheNumberIsntAsked() = withApp { app ->
        app.studied(today = false)
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Change this")
            waitFor("New cards per day")
            onAllNodes(hasContentDescription("New cards per day")).onFirst().performSemanticsAction(SemanticsActions.SetProgress) { it(10f) }
            waitUntil(timeoutMillis = 30_000) { FewerNew.KEY in app.settings.declinedOffers }
            assertEquals(10, app.settings.newPerDay)
        }
        app.studied()
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            isNotAsked()
        }
    }

    /** It never comes before the day's first answers, and a visit to Today asks one thing. */
    @Test
    fun itWaitsForAnAnswerAndForOtherQuestions() {
        withApp { app ->
            app.studied(today = false)
            runDesktopComposeUiTest(width = 412, height = 867) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                isNotAsked()
            }
        }
        withApp({ behind(it).copy(startLevel = Level.A2) }) { app ->
            app.studied()
            runBlocking { app.container.study.untriaged(app.settings, limit = 12).forEach { app.container.study.setFlag(it, Flag.Mastered, app.settings) } }
            runDesktopComposeUiTest(width = 412, height = 867) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                click("Keep checking them")
                waitUntil(timeoutMillis = 30_000) { "known-A1" in app.settings.declinedOffers }
                isNotAsked()
                click("Browse")
                click("Today")
                waitFor(question)
            }
        }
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

    private fun withApp(change: (Settings) -> Settings = ::behind, test: (DesktopApp) -> Unit) = withDesktopApp({ change(pastSetup(it)) }, test = test)
}
