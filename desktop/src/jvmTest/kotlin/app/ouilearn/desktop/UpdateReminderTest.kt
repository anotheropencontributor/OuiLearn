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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.Settings
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.today.TodayViewModel
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/** The monthly word on Today that this copy hasn't been updated, and its switch in Settings, in the whole app. */
@OptIn(ExperimentalTestApi::class)
class UpdateReminderTest {
    private val title = "Look for an update?"
    private val opened = ArrayList<String>()
    private val browser = object : UriHandler {
        override fun openUri(uri: String) {
            opened += uri
        }
    }

    /** A copy from [mark] whose version was first opened on the day [since], with one card [studied] today. */
    private fun withCopy(mark: String?, studied: Boolean = true, since: kotlinx.datetime.LocalDate = kotlinx.datetime.LocalDate(2027, 1, 15), change: (Settings) -> Settings = { it }, test: (DesktopApp) -> Unit) {
        val before = System.getProperty(PROPERTY)
        if (mark == null) System.clearProperty(PROPERTY) else System.setProperty(PROPERTY, mark)
        try {
            withDesktopApp({ change(pastSetup(it)) }, day = LocalDate.of(2027, 4, 20)) { app ->
                app.container.updateReminder.due(since)
                if (studied) app.study()
                test(app)
            }
        } finally {
            if (before == null) System.clearProperty(PROPERTY) else System.setProperty(PROPERTY, before)
        }
    }

    private fun DesktopApp.study() = runBlocking {
        val s = container.settings.current()
        container.study.grade(container.study.buildQueue(s, now = nowMillis()).first(), Rating.Easy, s, 2_000, nowMillis())
    }

    private fun show(app: DesktopApp, width: Int = 412, height: Int = 867, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = width, height = height) {
        setContent { CompositionLocalProvider(LocalUriHandler provides browser) { Screens(app, launch = null, onLaunchHandled = {}) } }
        test()
    }

    private fun DesktopComposeUiTest.staysAway() {
        waitFor("Edit")
        repeat(20) { waitForIdle(); mainClock.advanceTimeBy(200) }
        assertFalse(shows(title))
    }

    @Test
    fun itLeadsToTheLatestVersionAndComesOnce() = withCopy("msi") { app ->
        show(app) {
            waitFor(title)
            assertTrue(shows("for 3 months", substring = true))
            assertFalse(shows("OuiLearn.exe", substring = true))
            click("See the latest version")
            assertEquals(listOf("https://github.com/anotheropencontributor/OuiLearn/releases/latest"), opened)
            assertFalse(shows(title))
            click("Browse")
            click("Today")
            staysAway()
        }
        show(app) { staysAway() }
    }

    @Test
    fun aPortableCopySaysWhereItsProgressIs() = withCopy("portable-voice") { app ->
        show(app, 1280, 900) {
            waitFor(title)
            assertTrue(shows("next to OuiLearn.exe", substring = true))
            click("Close")
            staysAway()
            assertEquals(emptyList(), opened)
        }
    }

    @Test
    fun aStoreCopyAndAnUnknownOneSayNothing() {
        for (mark in listOf("msix", null)) withCopy(mark) { app ->
            show(app) {
                staysAway()
                click("Settings")
                click("General")
                waitFor("Daily reminder")
                assertFalse(shows("Monthly update reminder"))
            }
        }
    }

    @Test
    fun itWaitsForTheFirstCardOfTheDay() = withCopy("deb", studied = false, since = LAST_MONTH) { app ->
        show(app) {
            staysAway()
            app.study()
            click("Browse")
            click("Today")
            waitFor(title)
        }
    }

    /** On a slow device Today still holds the numbers from before the session as it comes back. */
    @Test
    fun itComesRightAfterASession() = withCopy("deb", studied = false, since = LAST_MONTH) { app ->
        val vm = TodayViewModel(app.container)
        try {
            runBlocking { withTimeout(30_000) { vm.study.first { it != null && !it.loading } } }
            // Longer than those numbers are kept up to date behind another page.
            Thread.sleep(6_000)
            app.study()
            vm.lookForUpdateReminder()
            assertEquals(1, runBlocking { withTimeoutOrNull(10_000) { vm.notUpdated.first { it != null } } })
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    /** Someone who only reads or does lessons always has cards left. */
    @Test
    fun aMonthLateItNoLongerWaitsForACard() = withCopy("deb", studied = false, since = kotlinx.datetime.LocalDate(2027, 2, 20)) { app ->
        show(app) { waitFor(title) }
    }

    @Test
    fun itCanBeTurnedOffInSettings() {
        withCopy("dmg", change = { it.copy(updateReminder = false) }) { app -> show(app) { staysAway() } }
        withCopy("dmg", studied = false, since = LAST_MONTH) { app ->
            show(app) {
                click("Settings")
                click("General")
                click("Monthly update reminder")
                waitUntil(timeoutMillis = 30_000) { !runBlocking { app.container.settings.current() }.updateReminder }
                app.study()
                click("Today")
                staysAway()
            }
        }
    }

    @Test
    fun itWaitsForTheTour() = withCopy("rpm", change = { it.copy(tutorialSeen = false) }) { app ->
        show(app) {
            waitFor("Skip")
            repeat(20) { waitForIdle(); mainClock.advanceTimeBy(200) }
            assertFalse(shows(title))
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

    private companion object {
        const val PROPERTY = "ouilearn.package"

        /** Due, but not so late that it no longer waits for a card. */
        val LAST_MONTH = kotlinx.datetime.LocalDate(2027, 3, 1)
    }
}
