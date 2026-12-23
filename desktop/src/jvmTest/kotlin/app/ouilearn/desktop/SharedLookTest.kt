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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.text.Punctuation
import app.ouilearn.data.Settings
import app.ouilearn.ui.AppLanguage
import java.nio.file.Files
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout

/** What every page shares: words to tap once a question is answered, the way to a mistake's rule and back, the names under a phone's tabs, and a computer's scroll bar. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SharedLookTest {
    private val mistake = "J’ai 20 ans"
    private val rule = "See the rule and its lesson"

    @Test
    fun aRoundKeepsItsPlaceWhileTheLearnerReadsTheRuleOrAWord() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Practice")
            click("Common mistakes")
            click(mistake, substring = true)
            click("Practi", substring = true)
            waitFor("1 of 3")
            // The first question is right, so the round has a place to lose.
            answer(app, right = true)
            assertFalse(shows(rule), "a right answer needs no rule")
            waitForWords()
            press(Key.Enter)
            waitFor("2 of 3")
            assertEquals(emptyList(), wordsToTap(), "words to tap before the answer")

            answer(app, right = false)
            // It comes back at the end, so the round is one question longer.
            waitFor("Not quite")
            waitForWords()
            val words = wordsToTap()

            click(rule)
            waitUntil(timeoutMillis = 30_000) { !shows("2 of 4") }
            assertTrue(texts().any { it.text.startsWith("French uses avoir for age") }, "the mistake’s page")
            click("Back")
            waitFor("2 of 4")
            assertTrue(shows("Not quite"), "the answer is still there")
            waitForWords()
            assertEquals(words, wordsToTap())

            // A look at a word is no answer: the same question is there, and Enter still goes on.
            val _ = wordActions().first().action()
            waitFor("Open the word")
            onAllNodes(hasContentDescription("Close sheet")).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            waitUntil(timeoutMillis = 10_000) { !shows("Open the word") }
            assertTrue(shows("2 of 4"))
            press(Key.Enter)
            waitFor("3 of 4")
            assertEquals(emptyList(), wordsToTap())
        }
    }

    @Test
    fun aPhonesTabsHaveNamesUntilTheyAreSmallOrTheTextIsTooLarge() = withApp { app ->
        runDesktopComposeUiTest(width = 360, height = 800) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            val tab = hasContentDescription("Browse") and isSelectable()
            waitUntil(timeoutMillis = 60_000) { onAllNodes(tab).fetchSemanticsNodes().isNotEmpty() }
            fun height() = onNode(tab).fetchSemanticsNode().boundsInRoot.height
            assertEquals(54f, height(), 0.5f)
            change(app) { it.copy(smallTabs = true) }
            assertEquals(48f, height(), 0.5f)
            change(app) { it.copy(smallTabs = false) }
            assertEquals(54f, height(), 0.5f)
            change(app) { it.copy(uiTextScale = 1.4f) }
            assertEquals(48f, height(), 0.5f)
        }
    }

    @Test
    fun aPhonesTabsWidenForLongerNamesInLargerText() = withApp { app ->
        app.languages.setLanguage(AppLanguage.French)
        runBlocking { app.container.settings.update { it.copy(uiTextScale = 1.15f) } }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            val tab = hasContentDescription("Parcourir") and isSelectable()
            waitUntil(timeoutMillis = 60_000) { onAllNodes(tab).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(54f, onNode(tab).fetchSemanticsNode().boundsInRoot.height, 0.5f)
        }
    }

    @Test
    fun theScrollBarShowsForAMomentAndAlwaysWithHigherContrast() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            waitFor("Lessons")
            mainClock.autoAdvance = false
            mainClock.advanceTimeBy(3_000)
            assertFalse(barShown(), "gone once the page is still")

            onRoot().performMouseInput {
                moveTo(Offset(700f, 500f))
                scroll(2f)
            }
            mainClock.advanceTimeBy(200)
            assertTrue(barShown(), "there while the page scrolls")
            mainClock.advanceTimeBy(3_000)
            assertFalse(barShown(), "gone again")

            onRoot().performMouseInput { moveTo(Offset(1420f, 500f)) }
            mainClock.advanceTimeBy(200)
            assertTrue(barShown(), "there with the mouse near the edge")
            onRoot().performMouseInput { moveTo(Offset(700f, 500f)) }
            mainClock.advanceTimeBy(200)
            assertFalse(barShown())

            mainClock.autoAdvance = true
            change(app) { it.copy(highContrast = true) }
            mainClock.advanceTimeBy(3_000)
            assertTrue(barShown(), "always there with higher contrast")
        }
    }

    /** True when the strip along the window's far edge isn't one plain colour from top to bottom, but for the last bit a fade over it can round away. */
    private fun DesktopComposeUiTest.barShown(): Boolean {
        val shot = onRoot().captureToImage().toPixelMap()
        return (1425 until 1440).any { x -> (120 until 880).map { shot[x, it].luminance() }.let { it.max() - it.min() } > 0.02f }
    }

    /** Answers the question on the page, by choosing or by typing. The round has its own order. */
    private fun DesktopComposeUiTest.answer(app: DesktopApp, right: Boolean) {
        val drills = runBlocking { app.container.content.mistakes() }.mistakes.first { it.id == "age" }.drills
        val asked = drills.first { drill -> texts().any { it.text == Punctuation.typographic(drill.prompt) } }
        if (asked.isChoice) {
            click(Punctuation.typographic(if (right) asked.answer else asked.choices.first { it != asked.answer }))
        } else {
            onAllNodes(hasSetTextAction()).onFirst().performTextInput(if (right) asked.answer else "zzz")
            onAllNodes(hasSetTextAction()).onFirst().performImeAction()
        }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.texts() =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()
            .flatMap { it.config[SemanticsProperties.Text] }

    /** The words a screen reader can open, which are the ones a tap opens. */
    private fun DesktopComposeUiTest.wordActions(): List<CustomAccessibilityAction> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions), useUnmergedTree = true).fetchSemanticsNodes()
            .flatMap { it.config[SemanticsActions.CustomActions] }.filter { it.label.startsWith("Meaning of") }

    private fun DesktopComposeUiTest.wordsToTap() = wordActions().map { it.label }

    private fun DesktopComposeUiTest.waitForWords() = waitUntil(timeoutMillis = 30_000) { wordsToTap().isNotEmpty() }

    private fun DesktopComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.change(app: DesktopApp, to: (Settings) -> Settings) {
        runBlocking { app.container.settings.update(to) }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(timeoutMillis = 30_000) { shows(text) }

    private fun DesktopComposeUiTest.click(name: String, substring: Boolean = false) {
        val button = (hasContentDescription(name) or hasText(name, substring)) and hasClickAction() and !hasSetTextAction()
        waitUntil(timeoutMillis = 30_000) {
            onAllNodes(button).fetchSemanticsNodes().isNotEmpty() || onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty()
        }
        if (onAllNodes(button).fetchSemanticsNodes().isEmpty()) onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(button)
        onAllNodes(button).onFirst().performClick()
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) {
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
