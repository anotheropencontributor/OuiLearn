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

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.Launch
import app.ouilearn.ui.components.InterfaceLanguage
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.platform.DateStyle
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.LocalOpenedBackup
import app.ouilearn.ui.platform.dayName
import app.ouilearn.ui.platform.rememberDateFormatter
import app.ouilearn.ui.platform.rememberDayAndMonth
import app.ouilearn.ui.platform.weekStart
import java.io.File
import java.nio.file.Files
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/**
 * The desktop app from a fresh data folder: the decks install from the bundled files into the
 * database, setup shows, and a new interface language changes the words where they are, keeping
 * the screen's place, also in lists drawn lazily.
 */
@OptIn(ExperimentalTestApi::class)
class DesktopAppTest {
    @Test
    fun startsFreshAndChangesLanguage() {
        val before = Locale.getDefault()
        val folder = Files.createTempDirectory("ouilearn").toFile()
        val app = DesktopApp(folder, "test")
        try {
            // As after a first setup, so setup doesn't put the language back to the system's.
            app.languages.defaultOnFirstSetup()
            app.languages.setLanguage(AppLanguage.English)
            app.start()
            runBlocking { withTimeout(180_000) { app.container.deckReady.first { it } } }

            runComposeUiTest {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                val english = "Learn French words a few minutes a day. Each one comes back just before you would forget it."
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText(english).fetchSemanticsNodes().isNotEmpty() }
                runOnIdle { app.languages.setLanguage(AppLanguage.French) }
                val french = "Apprenez des mots français en quelques minutes par jour. Chacun revient juste avant d’être oublié."
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText(french).fetchSemanticsNodes().isNotEmpty() }
                assertTrue(onAllNodesWithText(english).fetchSemanticsNodes().isEmpty())
                // Setup's next page, then back to English: setup stays on that page.
                onAllNodes(hasText("Continuer") and hasClickAction()).onFirst().performClick()
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("Quel est votre niveau de français ?").fetchSemanticsNodes().isNotEmpty() }
                runOnIdle { app.languages.setLanguage(AppLanguage.English) }
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("How much French do you know?").fetchSemanticsNodes().isNotEmpty() }
            }
        } finally {
            app.container.quit()
            Locale.setDefault(before)
        }
    }

    /** The window keeps the locale it opened in, which the dates and numbers must not go by. */
    @Test
    fun datesAndNumbersFollowTheLanguage() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.UK)
            runComposeUiTest {
                var tag by mutableStateOf("en-GB")
                setContent { InterfaceLanguage(tag) { Text("${dayName(DayOfWeek.TUESDAY, DayNameStyle.Full)} ${rememberDayAndMonth()(LocalDate(2027, 1, 1))} ${grouped(1714)} ${weekStart()}") } }
                onNodeWithText("Tuesday 1 January 1,714 MONDAY").assertExists()
                Locale.setDefault(Locale.CANADA_FRENCH)
                tag = "fr-CA"
                waitForIdle()
                onNodeWithText("mardi 1er janvier 1\u202F714 SUNDAY").assertExists()
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    /** « 1er janv. », however the date is written, and « 11 janv. » as it is. */
    @Test
    fun theFirstOfAMonthIsWrittenAsInFrench() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.FRANCE)
            runComposeUiTest {
                var day by mutableStateOf(LocalDate(2027, 1, 1))
                setContent { InterfaceLanguage("fr") { Text(DateStyle.entries.map { rememberDateFormatter(it)(day) }.joinToString()) } }
                onNodeWithText("1er janv., 1er janvier, ven. 1er janv., vendredi 1er janvier, Janvier 2027, 1er janv. 2027").assertExists()
                day = LocalDate(2027, 1, 11)
                waitForIdle()
                onNodeWithText("11 janv., 11 janvier, lun. 11 janv., lundi 11 janvier, Janvier 2027, 11 janv. 2027").assertExists()
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun changesLanguageInListsInPlace() {
        // Past setup the pages have a lifecycle, which checks that it is on the main thread; the
        // test runs its composition off the Swing thread.
        InPlace.useAsMain()
        val before = Locale.getDefault()
        val folder = Files.createTempDirectory("ouilearn").toFile()
        val app = DesktopApp(folder, "test")
        try {
            app.languages.defaultOnFirstSetup()
            app.languages.setLanguage(AppLanguage.English)
            app.start()
            runBlocking {
                withTimeout(180_000) { app.container.deckReady.first { it } }
                app.container.settings.update { it.copy(onboarded = true, tutorialSeen = true) }
            }

            runComposeUiTest {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitUntil(timeoutMillis = 30_000) { onAllNodes(hasContentDescription("Learn") or hasText("Learn")).fetchSemanticsNodes().isNotEmpty() }
                onAllNodes((hasContentDescription("Learn") or hasText("Learn")) and hasClickAction()).onFirst().performClick()
                val lessons = (hasContentDescription("Lessons") or hasText("Lessons")) and hasClickAction()
                waitUntil(timeoutMillis = 30_000) { onAllNodes(lessons).fetchSemanticsNodes().isNotEmpty() }
                onAllNodes(lessons).onFirst().performClick()
                val lesson = "Say hello and goodbye"
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText(lesson).fetchSemanticsNodes().isNotEmpty() }
                runOnIdle { app.languages.setLanguage(AppLanguage.French) }
                // The lesson cards come from a lazy list, and the page stays on Learn.
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("Dire bonjour et au revoir").fetchSemanticsNodes().isNotEmpty() }
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("Prochaine leçon").fetchSemanticsNodes().isNotEmpty() }
                assertTrue(onAllNodesWithText(lesson).fetchSemanticsNodes().isEmpty())
            }
        } finally {
            app.container.quit()
            Locale.setDefault(before)
        }
    }

    @Test
    fun theStoreCopyOffersBackupsOnceAfterSetup() {
        InPlace.useAsMain()
        val before = Locale.getDefault()
        val folder = Files.createTempDirectory("ouilearn").toFile()
        val app = DesktopApp(folder, "test", storeCopy = true)
        val offer = "Keep a copy of your progress"
        try {
            app.languages.defaultOnFirstSetup()
            app.languages.setLanguage(AppLanguage.English)
            app.start()
            runBlocking {
                withTimeout(180_000) { app.container.deckReady.first { it } }
                // As once setup and the tour are done.
                app.container.settings.update { it.copy(onboarded = true, tutorialSeen = true) }
            }

            runComposeUiTest {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText(offer).fetchSemanticsNodes().isNotEmpty() }
                onNodeWithText("Not now").performClick()
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText(offer).fetchSemanticsNodes().isEmpty() }
            }
            assertEquals(true, app.container.backupOffer?.answered?.value)
            assertTrue(FileKeyValueStore(File(folder, "backup_offer.json").path).boolean("answered", false))
        } finally {
            app.container.quit()
            Locale.setDefault(before)
        }
    }

    /** A new computer: the backup is opened with a double-click, and waits for setup and the tour. */
    @Test
    fun theStoreCopysOfferWaitsForAnOpenedBackup() {
        InPlace.useAsMain()
        val before = Locale.getDefault()
        val folder = Files.createTempDirectory("ouilearn").toFile()
        val app = DesktopApp(folder, "test", storeCopy = true)
        val offer = "Keep a copy of your progress"
        val question = "Replace progress on this device?"
        try {
            app.languages.defaultOnFirstSetup()
            app.languages.setLanguage(AppLanguage.English)
            app.start()
            val backup = File(folder, "mine.ouilearn")
            runBlocking {
                withTimeout(180_000) { app.container.deckReady.first { it } }
                app.container.settings.update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true) }
                app.container.backups.export(backup.path, null)
            }
            app.openedBackup.file = backup.path
            runComposeUiTest {
                setContent { CompositionLocalProvider(LocalOpenedBackup provides app.openedBackup) { Screens(app, Launch.Page(4), onLaunchHandled = {}) } }
                fun shows(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
                waitUntil(timeoutMillis = 30_000) { shows(question) }
                waitForIdle()
                assertFalse(shows(offer))
                onNodeWithText("Cancel").performClick()
                waitForIdle()
                onAllNodes(hasText("Browse") and hasClickAction()).onFirst().performClick()
                waitUntil(timeoutMillis = 30_000) { shows(offer) }
            }
        } finally {
            app.container.quit()
            Locale.setDefault(before)
        }
    }

    @Test
    fun onlyTheStoreCopyMakesTheOffer() {
        val container = DesktopContainer(Files.createTempDirectory("ouilearn").toFile(), "test")
        try {
            assertNull(container.backupOffer)
        } finally {
            container.quit()
        }
    }
}
