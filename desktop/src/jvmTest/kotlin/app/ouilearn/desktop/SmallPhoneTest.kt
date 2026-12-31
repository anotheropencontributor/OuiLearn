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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import app.ouilearn.core.deck.Level
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.ui.LocalDesktopLanguage
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.routine.FirstWeeksScreen
import app.ouilearn.ui.share.ShareProgressScreen
import app.ouilearn.ui.stats.ProgressPart
import app.ouilearn.ui.stats.ProgressPartScreen
import app.ouilearn.ui.theme.OuiLearnTheme
import app.ouilearn.ui.triage.TriageScreen
import kotlin.test.Test
import kotlin.test.assertTrue

/** On the smallest phone with the largest text, what a page is for stays in reach. */
@OptIn(ExperimentalTestApi::class)
class SmallPhoneTest {
    @Test
    fun theExpressionsKeepTheirSortAndFiltersInSight() = page {
        click("Browse")
        click("Expressions")
        waitFor("Family: All families")
        for (name in listOf("Family: All families", "Kind", "Filters")) {
            val at = onAllNodes(named(name) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
            assertTrue(at.left >= 0f && at.right <= WIDTH && at.width >= 48f, "$name is at $at")
        }
    }

    /** The keyboard takes nearly half of the page. */
    @Test
    fun aListKeepsRoomToWriteOverTheKeyboard() = page(height = 360) {
        click("Browse")
        click("Add a card")
        click("Make cards from a list")
        waitFor("Check the list")
        val field = onAllNodes(hasSetTextAction()).onFirst().fetchSemanticsNode().boundsInRoot
        assertTrue(field.height >= 96f, "the field is at $field")
    }

    /** Four buttons, each with a reminder of what it does, once took the whole page and lay over each other. */
    @Test
    fun easierWordsKeepRoomForTheWord() = easierWords(WIDTH, 640) {
        val buttons = listOf("Learn it", "Not sure", "I know it", "Don’t show again").map { onAllNodes(named(it) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot }
        buttons.zipWithNext { above, below -> assertTrue(below.top >= above.bottom, "$below lies over $above") }
        assertTrue(buttons.last().bottom <= 640f && buttons.first().top >= 260f, "the buttons are at $buttons")
    }

    /** On a tablet they stand two by two, and there is room for what each one does. */
    @Test
    fun easierWordsSayWhatTheButtonsDoOnATablet() = easierWords(800, 1000) { waitFor("First in your new cards") }

    @Test
    fun aPageWithNothingToSortScrollsToItsButton() = alone(WIDTH, SMALLEST, Level.A1, { TriageScreen(onClose = {}, onPickWords = {}) }) {
        waitFor("Nothing to sort")
        onAllNodes(hasText("Done") and hasClickAction()).onFirst().performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aPageWithNothingToShareScrollsToItsEnd() = alone(WIDTH, 300, Level.A1, { ShareProgressScreen(onBack = {}) }) {
        waitFor("Nothing to share yet")
        onAllNodes(hasText("Nothing to share yet")).onFirst().performScrollTo().assertIsDisplayed()
    }

    /** Its two buttons and the line under them once left the plan less than a quarter of the page. */
    @Test
    fun aPlanScrollsOverMostOfThePage() = alone(WIDTH, SMALLEST, Level.A1, { FirstWeeksScreen(onClose = {}) }, routine = Routine(items = listOf(RoutineItem(RoutineKind.LeOuLa, 10)))) {
        waitFor("Use")
        val plan = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes().maxOf { it.boundsInRoot.height }
        assertTrue(plan >= SMALLEST * 0.6f, "the plan has $plan")
        onAllNodes(hasText("beside", substring = true) and hasClickAction()).onFirst().performScrollTo().assertIsDisplayed()
    }

    /** A title with no buttons after it once went to the edge of the screen. */
    @Test
    fun aLongTitleKeepsAMarginAtTheEnd() = alone(WIDTH, SMALLEST, Level.A1, { ProgressPartScreen(ProgressPart.History, onBack = {}, onOpenRoutineItem = {}) }) {
        val title = onAllNodes(hasText("Calendar and reviews")).onFirst().fetchSemanticsNode().boundsInRoot
        assertTrue(WIDTH - title.right >= 12f, "the title is at $title")
    }

    /** A screen reader said "0 reviews" of a day to come, and then its number again. */
    @Test
    fun aDayToComeIsReadOnceByItsDate() = alone(412, 915, Level.A1, { ProgressPartScreen(ProgressPart.History, onBack = {}, onOpenRoutineItem = {}) }) {
        fun said() = onAllNodes(SemanticsMatcher("a day of the calendar") { it.boundsInRoot.height == 48f && it.boundsInRoot.width < 60f && SemanticsProperties.ContentDescription in it.config })
            .fetchSemanticsNodes().filter { SemanticsActions.OnClick !in it.config }.map { it.config[SemanticsProperties.ContentDescription].single() }
        waitUntil(timeoutMillis = 30_000) { said().isNotEmpty() }
        val said = said()
        assertTrue(said.none { "review" in it }, "$said")
        onAllNodes(hasText("28")).fetchSemanticsNodes().let { assertTrue(it.isEmpty(), "the number is read by itself") }
    }

    private fun easierWords(width: Int, height: Int, test: DesktopComposeUiTest.() -> Unit) =
        alone(width, height, Level.C1, { TriageScreen(onClose = {}, onPickWords = {}) }) {
            waitFor("Learn it")
            test()
        }

    private fun alone(width: Int, height: Int, level: Level, screen: @Composable () -> Unit, routine: Routine = Routine(), test: DesktopComposeUiTest.() -> Unit) =
        withDesktopApp({ pastSetup(it).copy(firstDays = false, startLevel = level, routine = routine) }) { app ->
            runDesktopComposeUiTest(width = width, height = height) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 2f), LocalAppServices provides app.container, LocalDesktopLanguage provides app.languages) {
                        OuiLearnTheme(app.container.settingsState.value!!) { screen() }
                    }
                }
                test()
            }
        }

    private fun page(height: Int = 640, test: DesktopComposeUiTest.() -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = WIDTH, height = height) {
            setContent { CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 2f)) { Screens(app, launch = null, onLaunchHandled = {}) } }
            test()
        }
    }

    private fun named(text: String) = hasText(text, substring = true) or hasContentDescription(text, substring = true)

    private fun DesktopComposeUiTest.waitFor(text: String) =
        waitUntil(text, timeoutMillis = 30_000) { onAllNodes(named(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun DesktopComposeUiTest.click(text: String) {
        val target = named(text) and hasClickAction()
        waitUntil(text, timeoutMillis = 30_000) { onAllNodes(target).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(target).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private companion object {
        const val WIDTH = 320
        const val SMALLEST = 568
    }
}
