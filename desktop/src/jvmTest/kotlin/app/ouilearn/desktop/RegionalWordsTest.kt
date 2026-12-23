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
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.deck.Region
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.Launch
import java.nio.file.Files
import java.util.Locale
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout

/** Two words for one thing have a card each, and the page of one opens the other. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class RegionalWordsTest {
    @Test
    fun aWordsPageOpensTheOtherRegionsWord() = withApp(Region.France) { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.LookUp("fin de semaine"), onLaunchHandled = {}) }
            // Both have the same meaning in the list, so each says where it is used.
            waitFor("France")
            waitFor("Québec")
            click("fin de semaine")
            // The card is the word it teaches, also where the learner's own word is another.
            waitFor("une fin de semaine")
            click("week-end")
            waitFor("un week-end")
            waitFor("Qu’est-ce que tu fais ce week-end")
            click("Back")
            waitFor("une fin de semaine")
        }
    }

    @Test
    fun aWordsPageNamesTheRegionalWordsThatPointToIt() = withApp(Region.Quebec) { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.LookUp("voiture"), onLaunchHandled = {}) }
            click("voiture")
            waitFor("une voiture")
            click("char")
            waitFor("un char")
        }
    }

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) {
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        fun shown() = onAllNodes(button).fetchSemanticsNodes().isNotEmpty()
        waitUntil(name, timeoutMillis = 30_000) {
            if (!shown()) { val _ = runCatching { onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(button) } }
            shown()
        }
        val _ = runCatching { onAllNodes(button).onFirst().performScrollTo() }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(region: Region, test: (DesktopApp) -> Unit) {
        // Past setup the pages have a lifecycle, which checks that it is on the main thread; the
        // test runs its composition off the Swing thread.
        Dispatchers.setMain(InPlace)
        val before = Locale.getDefault()
        val app = DesktopApp(Files.createTempDirectory("ouilearn").toFile(), "test")
        try {
            app.languages.defaultOnFirstSetup()
            app.languages.setLanguage(AppLanguage.English)
            app.start()
            runBlocking {
                withTimeout(180_000) { app.container.deckReady.first { it } }
                app.container.settings.update { it.copy(onboarded = true, tutorialSeen = true, animations = false, firstDays = false, region = region) }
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
