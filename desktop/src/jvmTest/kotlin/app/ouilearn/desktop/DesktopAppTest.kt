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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.ui.AppLanguage
import java.io.File
import java.nio.file.Files
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout

/**
 * The desktop app from a fresh data folder: the decks install from the bundled files into the
 * database, setup shows, and a new interface language changes the words where they are, keeping
 * the screen's place, also in lists drawn lazily.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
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
                val english = "Learn French words and expressions, and keep them."
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText(english).fetchSemanticsNodes().isNotEmpty() }
                runOnIdle { app.languages.setLanguage(AppLanguage.French) }
                val french = "Apprenez des mots et des expressions en français, et retenez-les."
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText(french).fetchSemanticsNodes().isNotEmpty() }
                assertTrue(onAllNodesWithText(english).fetchSemanticsNodes().isEmpty())
                // Setup's next page, then back to English: setup stays on that page.
                onAllNodes(hasText("Configurer") and hasClickAction()).onFirst().performClick()
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("Votre français").fetchSemanticsNodes().isNotEmpty() }
                runOnIdle { app.languages.setLanguage(AppLanguage.English) }
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("Your French").fetchSemanticsNodes().isNotEmpty() }
            }
        } finally {
            app.container.close()
            Locale.setDefault(before)
        }
    }

    @Test
    fun changesLanguageInListsInPlace() {
        // Past setup the pages have a lifecycle, which checks that it is on the main thread; the
        // test runs its composition off the Swing thread.
        Dispatchers.setMain(Dispatchers.Unconfined)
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
                // Learn opens on Reading; the lessons are the next section.
                waitUntil(timeoutMillis = 30_000) { onAllNodes(hasContentDescription("Lessons") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
                onAllNodes(hasContentDescription("Lessons") and hasClickAction()).onFirst().performClick()
                val lesson = "Say hello and goodbye"
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText(lesson).fetchSemanticsNodes().isNotEmpty() }
                runOnIdle { app.languages.setLanguage(AppLanguage.French) }
                // The lesson cards come from a lazy list, and the page stays on Learn.
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("Dire bonjour et au revoir").fetchSemanticsNodes().isNotEmpty() }
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("Choisies pour vous").fetchSemanticsNodes().isNotEmpty() }
                assertTrue(onAllNodesWithText(lesson).fetchSemanticsNodes().isEmpty())
            }
        } finally {
            app.container.close()
            Locale.setDefault(before)
            Dispatchers.resetMain()
        }
    }

    @Test
    fun theStoreCopyOffersBackupsOnceAfterSetup() {
        Dispatchers.setMain(Dispatchers.Unconfined)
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
                waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(offer).fetchSemanticsNodes().isEmpty() }
            }
            assertEquals(true, app.container.backupOffer?.answered?.value)
            assertTrue(FileKeyValueStore(File(folder, "backup_offer.json").path).boolean("answered", false))
        } finally {
            app.container.close()
            Locale.setDefault(before)
            Dispatchers.resetMain()
        }
    }

    @Test
    fun onlyTheStoreCopyMakesTheOffer() {
        val container = DesktopContainer(Files.createTempDirectory("ouilearn").toFile(), "test")
        try {
            assertNull(container.backupOffer)
        } finally {
            container.close()
        }
    }
}
