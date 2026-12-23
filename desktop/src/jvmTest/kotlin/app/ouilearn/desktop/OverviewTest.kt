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
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.data.StudyDirections
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.Launch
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

/**
 * The overview beside a page that is read: on a wide window a text and a lesson show theirs in a
 * panel, the text column leaves out what the panel holds, and the page's own list stays the first
 * thing that scrolls. On a narrow window the page is as on a phone.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class OverviewTest {
    private val text = "Petites annonces"
    private val about = "About this text"
    private val glossary = "Words to know"
    private val lesson = "Say hello and goodbye"
    private val outline = "In this lesson"
    private val panel = "Show the overview"
    private val aim = "Greet people and take your leave politely."
    private val answer = "Show answer"
    private val goal = "Daily goal"
    private val fold = "Show only the daily goal"
    private val round = "Question 1 of 20"
    private val folded = "Goal:"

    @Test
    fun aWideWindowShowsTheOverviewBesideTheText() = withApp { app ->
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openText()
            waitFor(about)
            // Once, in the panel, and no longer at the end of the text.
            assertEquals(1, onAllNodesWithText(glossary).fetchSemanticsNodes().size)
            // The text's list is still the first that scrolls, ahead of the panel.
            val scrolling = onAllNodes(hasScrollAction()).fetchSemanticsNodes()
            assertEquals(2, scrolling.size)
            onAllNodes(hasScrollAction()).onFirst().assert(hasScrollToIndexAction())

            leaveToLearn()
            openLesson()
            waitFor(outline)
            // A part in the panel brings its section to the top of the lesson and is marked as the open one.
            val part = hasText("In conversation") and isSelectable()
            onNode(part).performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Play the conversation").fetchSemanticsNodes().isNotEmpty() }
            onNode(part).assertIsSelected()

            // The button in the top bar sets the panel aside: the lesson stays as it was, without
            // the head a narrow page has, and is the only thing that scrolls.
            click(panel)
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(outline).fetchSemanticsNodes().isEmpty() }
            assertEquals(1, onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
            assertTrue(onAllNodesWithText(aim).fetchSemanticsNodes().isEmpty())
            // It stays aside through the lesson's questions and back from them.
            val start = hasText("Practi", substring = true) and hasClickAction()
            onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(start)
            onAllNodes(start).onFirst().performClick()
            waitFor("Question 1 of", substring = true)
            assertTrue(onAllNodes(hasContentDescription(panel)).fetchSemanticsNodes().isEmpty())
            click("Close")
            waitFor(panel)
            assertTrue(onAllNodesWithText(outline).fetchSemanticsNodes().isEmpty())
            click(panel)
            waitFor(outline)
            waitFor(aim)

            // A text with its panel set aside has its glossary back at the end, and not its note.
            leaveToLearn()
            click("Reading")
            openText()
            click(panel)
            waitFor(glossary, inList = true)
            assertTrue(onAllNodesWithText(about).fetchSemanticsNodes().isEmpty())
            // It is set aside for the visit only: the text opens with its overview again.
            click("Back")
            openText()
            waitFor(about)
        }
    }

    @Test
    fun aScreenReaderMeetsThePanelBetweenTheTopBarAndTheText() = withApp { app ->
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openText()
            waitFor(about)
            assertPanelSortedWithTheText()

            leaveToLearn()
            openLesson()
            waitFor(outline)
            assertPanelSortedWithTheText()

            // A situation's panel sits straight in its Scaffold, beside the top bar.
            // A lesson links to it once it is done.
            click("Mark as done")
            waitFor("Saying hello", inList = true)
            click("Saying hello")
            waitFor("in your cards", substring = true)
            assertPanelSortedWithTheText()
        }
    }

    @Test
    fun aNarrowWindowKeepsThePhonePage() = withApp { app ->
        runDesktopComposeUiTest(width = 800, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openText()
            waitFor("Did you understand?", inList = true)
            assertTrue(onAllNodesWithText(about).fetchSemanticsNodes().isEmpty())
            assertEquals(1, onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)

            leaveToLearn()
            openLesson()
            waitFor("Key phrases")
            assertTrue(onAllNodesWithText(outline).fetchSemanticsNodes().isEmpty())
            // Without room for a panel there is nothing to hide, so no button.
            assertTrue(onAllNodes(hasContentDescription(panel)).fetchSemanticsNodes().isEmpty())
        }
    }

    @Test
    fun aStudyCardKeepsToTheMiddleWithItsSessionInTheCorner() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 810) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Study", substring = true)
            waitFor(answer)
            waitFor(goal)
            // The card's column is as far from the page's right edge as from the tabs on its left.
            val page = onNode(hasContentDescription("Close")).fetchSemanticsNode().boundsInRoot.left
            val button = bounds(answer)
            assertEquals(button.left - page, 1440f - button.right, 20f)
            // The panel stands in the room to the right of the column, down in the corner.
            val session = bounds(goal)
            assertTrue(session.left > button.right && session.top > 405f, "the overview is in the bottom right corner: $session")
            // It keeps the page's 20 dp margin at the window's edge, as at its foot: its arrow is centred
            // in the 24 dp at the end of the panel's 20 dp padding.
            val arrow = onNode(hasContentDescription(fold)).fetchSemanticsNode().boundsInRoot
            assertEquals(1440f - 20f - 20f - 12f, arrow.center.x, 4f)

            // It counts the cards left, so the bar doesn't. The bar has no button to set it aside: its own arrow folds it.
            assertTrue(onAllNodesWithText("left", substring = true).fetchSemanticsNodes().size == 1)
            assertTrue(onAllNodes(hasContentDescription(panel)).fetchSemanticsNodes().isEmpty())

            // With bigger text the column grows only as far as leaves the panel its room.
            runBlocking { app.container.settings.update { it.copy(uiTextScale = 1.4f) } }
            waitUntil(timeoutMillis = 10_000) { bounds(answer).width > button.width }
            waitFor(goal)
            val grown = bounds(answer)
            assertEquals(grown.left - page, 1440f - grown.right, 20f)
            assertTrue(bounds(goal).left > grown.right, "the overview stays clear of the card")
        }
    }

    @Test
    fun aShortWideWindowLeavesTheCardItsHeight() = withApp { app ->
        runDesktopComposeUiTest(width = 900, height = 420) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Study", substring = true)
            waitFor(answer)
            // As short as a phone on its side: the button stands on the page with the 12 dp the shaded
            // bar gave it, not with a taller page's 32 dp.
            assertEquals(420f - 12f, bounds(answer).bottom, 2f)
            // With no room for the panel, the hairline under the top bar shows how far the session is,
            // across the page and not only the card's 640 dp column.
            val bars = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).fetchSemanticsNodes()
            assertTrue(bars.any { it.boundsInRoot.width > 700f }, "a progress line across the page: ${bars.map { it.boundsInRoot }}")
            // Once a long card scrolls, its fade under the bar leaves the line whole, not only at the column's sides.
            val line = bars.first { it.boundsInRoot.width > 700f }.boundsInRoot
            click(answer)
            onRoot().performMouseInput {
                moveTo(Offset(450f, 250f))
                scroll(4f)
            }
            waitForIdle()
            mainClock.advanceTimeBy(1_000)
            val shot = onRoot().captureToImage().toPixelMap()
            val page = shot[20, line.bottom.toInt() + 4]
            val drawn = (line.top.toInt() until line.bottom.toInt()).filter { shot[20, it] != page }
            assertTrue(drawn.isNotEmpty(), "the line shows beside the column")
            assertTrue(drawn.all { shot[450, it] == shot[20, it] }, "the line runs on over the scrolled card")
        }
    }

    @Test
    fun aShortWindowWithRoomForThePanelKeepsTheFoldedPanelLevelWithTheButtons() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 560) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Study", substring = true)
            waitFor(answer)
            waitFor(goal)
            click(fold)
            waitFor(folded, substring = true)
            // The buttons keep a tall page's margin here, which the folded panel is placed level with.
            val line = onAllNodesWithText(folded, substring = true).onFirst().fetchSemanticsNode().boundsInRoot
            assertEquals(bounds(answer).center.y, line.center.y + 7f, 4f)
        }
    }

    @Test
    fun theStudyOverviewFoldsDownToTheGoalAndStaysFolded() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 810) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Study", substring = true)
            waitFor(answer)
            waitFor(goal)
            val button = bounds(answer)

            // Folded, the panel keeps the goal's count and bar, and the top bar takes over the cards left.
            click(fold)
            waitFor(folded, substring = true)
            waitFor("left", substring = true)
            assertTrue(onAllNodesWithText(goal).fetchSemanticsNodes().isEmpty())
            assertEquals(button, bounds(answer))
            // It stands level with the button under the card. The line has the bar 8 dp under it,
            // 6 dp thick, so the middle of the two is 7 dp below the line's own.
            val line = onAllNodesWithText(folded, substring = true).onFirst().fetchSemanticsNode().boundsInRoot
            assertTrue(line.left > button.right, "the folded overview is beside the card: $line")
            assertEquals(button.center.y, line.center.y + 7f, 4f)
            // The page folds at once and the setting is stored behind it.
            waitUntil(timeoutMillis = 10_000) { runBlocking { app.container.settings.settings.first() }.studyOverviewFolded }

            // The next session opens folded too, and the arrow opens the panel again.
            click("Close")
            click("Study", substring = true)
            waitFor(answer)
            waitFor(folded, substring = true)
            click(fold)
            waitFor(goal)
            waitUntil(timeoutMillis = 10_000) { !runBlocking { app.container.settings.settings.first() }.studyOverviewFolded }
        }
    }

    @Test
    fun aTrainerKeepsItsQuestionInTheMiddleWithItsRoundInTheCorner() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 810) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openTrainer()
            waitFor(round)
            // The top bar runs the whole width of the page, so Close is at its edge and not at the column's.
            val back = onNode(hasContentDescription("Close")).fetchSemanticsNode().boundsInRoot
            val choice = onAllNodesWithText("Masculine").onFirst().fetchSemanticsNode().boundsInRoot
            assertTrue(choice.left - back.left > 200f, "Close is at the page's edge: $back, the column starts at ${choice.left}")
            // The round's place is in the corner panel, and the bar has no button for the panel.
            val place = bounds(round)
            assertTrue(place.left > 720f && place.top > 405f, "the round is in the bottom right corner: $place")
            assertTrue(onAllNodes(hasContentDescription(panel)).fetchSemanticsNodes().isEmpty())
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun aPageInAColumnHasItsBarAcrossThePageAndScrollsFromItsSides() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 810) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Le or la", substring = true)
            waitFor("Or start one of these")
            // Back is at the page's edge, and the page keeps to a column in the middle.
            val back = onNode(hasContentDescription("Back")).fetchSemanticsNode().boundsInRoot
            val mode = bounds("Or start one of these")
            assertTrue(mode.left - back.left > 100f, "Back is at the page's edge: $back, the column starts near ${mode.left}")
            // The wheel scrolls the page from the empty side beside the column, as from the column itself.
            onRoot().performMouseInput {
                moveTo(Offset(1400f, 500f))
                scroll(3f)
            }
            waitForIdle()
            val scrolled = bounds("Or start one of these")
            assertTrue(scrolled.top < mode.top, "the page scrolled from its side: ${mode.top} to ${scrolled.top}")
        }
    }

    @Test
    fun aTrainerOnANarrowWindowKeepsThePhonePage() = withApp { app ->
        runDesktopComposeUiTest(width = 800, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openTrainer()
            waitFor("Masculine")
            assertTrue(onAllNodesWithText(round).fetchSemanticsNodes().isEmpty())
        }
    }

    @Test
    fun aStudyCardOnANarrowWindowKeepsThePhonePage() = withApp { app ->
        runDesktopComposeUiTest(width = 800, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Study", substring = true)
            waitFor(answer)
            waitFor("left", substring = true)
            assertTrue(onAllNodesWithText(goal).fetchSemanticsNodes().isEmpty())
            assertTrue(onAllNodes(hasContentDescription(panel)).fetchSemanticsNodes().isEmpty())
        }
    }

    @Test
    fun biggerTextTakesMoreOfAWideWindow() = withApp { app ->
        runDesktopComposeUiTest(width = 1920, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openText()
            waitFor(about)
            val (text, panel) = scrollWidths()
            runBlocking { app.container.settings.update { it.copy(uiTextScale = 1.4f) } }
            waitUntil(timeoutMillis = 10_000) { scrollWidths().first() > text }
            // The window has room for both, so the text's column and the panel grow with the letters.
            val (bigText, bigPanel) = scrollWidths()
            assertEquals(text * 1.4f, bigText, 2f)
            assertEquals(panel * 1.4f, bigPanel, 2f)
        }
        // A window with no room to spare gives it to the text, and the panel keeps its width.
        var usual = 0f
        runBlocking { app.container.settings.update { it.copy(uiTextScale = 1f) } }
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openText()
            waitFor(about)
            usual = scrollWidths().last()
            runBlocking { app.container.settings.update { it.copy(uiTextScale = 1.4f) } }
            waitForIdle()
            assertEquals(usual, scrollWidths().last(), 0.5f)
        }
    }

    /** On a phone on its side the question can take the whole page, and the answer opened below its edge. */
    /** One under the other and in pairs, where a card also has to be as tall as the one beside it. */
    @Test
    fun largeTextFitsTheCardsOfASituation() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(uiTextScale = 1.4f) } }
        for (width in listOf(360, 2080)) {
            app.container.lessonProgress.mark("a1-greetings", done = false)
            runDesktopComposeUiTest(width = width, height = 3600) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                click("Learn")
                openLesson()
                // A lesson links to its situations once it is done.
                click("Mark as done")
                waitFor("Saying hello", inList = true)
                click("Saying hello")
                val add = hasText("Add to my cards") and hasClickAction()
                waitUntil(timeoutMillis = 30_000) { onAllNodes(add).fetchSemanticsNodes().isNotEmpty() }
                val buttons = onAllNodes(add).fetchSemanticsNodes()
                assertTrue(buttons.size > 4, "only ${buttons.size} cards")
                assertTrue(buttons.all { it.size.height >= 48 }, "cut short at $width: ${buttons.map { it.size }}")
            }
        }
    }

    @Test
    fun aCardsAnswerComesIntoViewOnAShortWindow() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(directions = StudyDirections.EnglishToFrench, uiTextScale = 1.4f) } }
        runDesktopComposeUiTest(width = 740, height = 360) {
            setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
            click(answer, substring = true)
            val listen = hasContentDescription("Listen") and hasClickAction()
            waitUntil(timeoutMillis = 10_000) { onAllNodes(listen).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            // The button stands beside the French word.
            onAllNodes(listen).onFirst().assertIsDisplayed()
            assertTrue(onAllNodes(listen).onFirst().fetchSemanticsNode().boundsInRoot.height >= 24f)
        }
    }

    /**
     * A screen reader sorts the panel by its place in the order ([SemanticsProperties.TraversalIndex])
     * among what shares its traversal group. That group must hold the page's text and not its top
     * bar, or a panel read first would come before Back and the title.
     */
    private fun DesktopComposeUiTest.assertPanelSortedWithTheText() {
        val panel = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.TraversalIndex), useUnmergedTree = true)
            .fetchSemanticsNodes().single()
        val group = generateSequence(panel.parent) { it.parent }
            .first { it.config.getOrNull(SemanticsProperties.IsTraversalGroup) == true }
        val inside = descendants(group)
        assertTrue(inside.none { it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains("Back") == true }, "the top bar is sorted apart")
        assertTrue(inside.any { it !in descendants(panel) && SemanticsActions.ScrollBy in it.config }, "the text is sorted with the panel")
    }

    private fun descendants(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap { descendants(it) }

    /** How wide the text's list and the panel beside it are, in that order. */
    private fun DesktopComposeUiTest.scrollWidths(): List<Float> =
        onAllNodes(hasScrollAction()).fetchSemanticsNodes().map { it.boundsInRoot.width }

    private fun DesktopComposeUiTest.waitFor(text: String, inList: Boolean = false, substring: Boolean = false) {
        if (inList) onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText(text))
        waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText(text, substring) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun DesktopComposeUiTest.bounds(text: String) = onAllNodesWithText(text).onFirst().fetchSemanticsNode().boundsInRoot

    private fun DesktopComposeUiTest.click(name: String, substring: Boolean = false) {
        val button = (hasContentDescription(name) or hasText(name, substring)) and hasClickAction()
        waitUntil(timeoutMillis = 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(button).onFirst().performClick()
    }

    /** Learn opens on Lessons; Reading lists the texts at the learner's level, A1 for a new one. */
    private fun DesktopComposeUiTest.openText() {
        click("Learn")
        click("Reading")
        waitFor(text)
        click(text)
        waitFor("Show the English")
    }

    private fun DesktopComposeUiTest.leaveToLearn() {
        click("Back")
        click("Lessons")
    }

    /** Le or la? from Today's shortcuts, and a round of twenty nouns. */
    private fun DesktopComposeUiTest.openTrainer() {
        click("Le or la", substring = true)
        waitFor("Or start one of these")
        click("Start")
    }

    private fun DesktopComposeUiTest.openLesson() {
        // A new learner's first lesson is the next one, which opens with its button.
        waitFor(lesson)
        click("Start the lesson")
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
