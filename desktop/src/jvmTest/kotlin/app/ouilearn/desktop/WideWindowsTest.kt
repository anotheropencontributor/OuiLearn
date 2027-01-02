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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.Settings
import app.ouilearn.core.today.TodayTile
import app.ouilearn.ui.platform.nowMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** What fills a wide window, and what a low one keeps in view. */
@OptIn(ExperimentalTestApi::class)
class WideWindowsTest {
    /** What is open beside the list is where the learner goes on from. */
    @Test
    fun theOpenRowStaysInViewWhenTheWindowGetsLower() = window { _, resize ->
        // A large window has the topics on Browse itself.
        resize(412, 915)
        click("Browse")
        click("Topics")
        resize(1280, 915)
        waitFor("Countries and nationalities")
        // The list is beside the page, left of its middle.
        val rows = onAllNodes(hasClickAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes().map { it.boundsInRoot to it.config[SemanticsProperties.Text].first().text }
        val low = rows.filter { (at, _) -> at.left in 200f..500f && at.bottom < 850f }.maxBy { (at, _) -> at.bottom }.second
        click(low)
        val open = hasText(low) and isSelected() and hasClickAction()
        for (height in listOf(700, 500, 400)) {
            resize(1280, height)
            val row = onNode(open).fetchSemanticsNode()
            val at = row.boundsInRoot
            assertTrue(at.bottom <= height && at.height == row.size.height.toFloat(), "$low is at $at in $height")
        }
    }

    @Test
    fun theWheelScrollsThePageFromTheSidebarAndFromThePanel() = window { _, resize ->
        resize(1280, 900)
        click("Learn")
        click("Lessons")
        click("Start the lesson")
        waitFor("Words in this lesson")
        // The sidebar, the strip beside the panel, the panel, and what is under it.
        for ((x, y) in listOf(40f to 800f, 92f to 400f, 300f to 300f, 300f to 850f)) {
            val before = scrolled()
            waitUntil("the page scrolled from $x, $y", 30_000) {
                onRoot().performMouseInput {
                    moveTo(Offset(x, y))
                    scroll(3f)
                }
                waitForIdle()
                scrolled() > before
            }
        }
    }

    /** The page ends with the choices on one side and the day's ending on the other, and neither has an empty half. */
    @Test
    fun leOuLaFillsBothOfItsColumns() = window { _, resize ->
        resize(1280, 800)
        click("Le or la?")
        waitFor("Or start one of these")
        val card = at("Change")
        val choices = at("Or start one of these")
        assertTrue(choices.top > card.bottom && choices.left < 640f && card.right < 760f, "the choices are under the card: $card, $choices")
        assertTrue(at("An ending and its exceptions").left > choices.right)
    }

    @Test
    fun theTileOfCommonMistakesIsAsHighAsItsNeighbour() = window({ it.copy(todayTiles = listOf(TodayTile.Mistakes.name)) }) { _, resize ->
        resize(1280, 800)
        click("Common mistakes")
        waitFor("Start")
        val tile = onNode(hasText("Le or la?") and hasClickAction()).fetchSemanticsNode().boundsInRoot
        assertTrue(tile.height < 200f, "$tile")
    }

    /** The tile beside the card is as high as the card, whose title has less room over it than its text has under it. */
    @Test
    fun startIsInTheMiddleOfItsCard() = window({ it.copy(todayTiles = listOf(TodayTile.Mistakes.name)) }) { _, resize ->
        resize(1280, 800)
        click("Common mistakes")
        waitFor("Start")
        for (width in listOf(1280, 1000)) {
            resize(width, 800)
            val tile = onNode(hasText("Le or la?") and hasClickAction()).fetchSemanticsNode().boundsInRoot
            val start = onNode(hasText("Start") and hasClickAction()).fetchSemanticsNode().boundsInRoot
            assertTrue(start.top < at("From mistakes", substring = true).bottom, "Start is beside the text at $width")
            assertEquals(tile.center.y, start.center.y, 1f, "at $width")
        }
    }

    /** The blue card would be as tall as both sentences, and half empty. */
    @Test
    fun whatAddsSmallWordsToTheDayIsBesideTheSentences() = window({ it.copy(todayTiles = listOf(TodayTile.SmallWords.name)) }) { _, resize ->
        resize(915, 412)
        click("Small words")
        waitFor("Start")
        val pins = hasContentDescription("Keep in My notes")
        waitUntil("the second sentence", 30_000) { onAllNodes(pins).fetchSemanticsNodes().size == 2 }
        val second = onAllNodes(pins).fetchSemanticsNodes().last().boundsInRoot
        assertTrue(at("Start").bottom < second.bottom + 48f && at("Or one group").top < 412f, "${at("Start")}, $second")
    }

    @Test
    fun theButtonsOfTodaysCardsStandInLineOnceTheDayIsDone() = withDesktopApp({ pastSetup(it).copy(firstDays = false, newPerDay = 3, dailyGoal = 1) }) { app ->
        runBlocking {
            val settings = app.container.settings.current()
            repeat(3) { app.container.study.buildQueue(settings).forEach { app.container.study.grade(it, Rating.Easy, settings, 1_000, nowMillis()) } }
        }
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Done for today")
            waitFor("Start the lesson")
            fun foot(text: String) = onAllNodes(hasText(text) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot.bottom
            assertEquals(foot("Start the lesson"), foot("Learn 5 more"), 1f)
        }
    }

    /** An upright tablet has the height for every topic, which a lower window leaves to their own page. */
    @Test
    fun browseHasEveryTopicOnAnUprightTablet() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        for (height in listOf(1280, 800)) runDesktopComposeUiTest(width = 800, height = height) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            waitFor("Topics")
            waitFor("All words")
            if (height == 1280) {
                waitFor("Shopping and services")
                assertTrue(at("Shopping and services").bottom < height)
            } else {
                assertTrue(onAllNodes(hasText("Shopping and services")).fetchSemanticsNodes().isEmpty())
            }
        }
    }

    /** Without words that keep slipping, the ones being learned are one row, and would leave half of the page empty beside the ways to find a word. */
    @Test
    fun browseHasNoEmptyHalfOverTheTopics() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runBlocking {
            val settings = app.container.settings.current()
            app.container.study.buildQueue(settings).forEach { app.container.study.grade(it, Rating.Good, settings, 1_000, nowMillis()) }
        }
        runDesktopComposeUiTest(width = 1000, height = 1100) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            waitFor("Your words")
            waitFor("Shopping and services")
            assertTrue(at("Find by").top > at("Your words").bottom + 48f)
        }
    }

    private fun DesktopComposeUiTest.at(text: String, substring: Boolean = false): Rect = onAllNodes(hasText(text, substring)).onFirst().fetchSemanticsNode().boundsInRoot

    private fun window(change: (Settings) -> Settings = { it }, test: DesktopComposeUiTest.(DesktopApp, (Int, Int) -> Unit) -> Unit) =
        withDesktopApp({ change(pastSetup(it).copy(firstDays = false)) }) { app ->
            var size by mutableStateOf(DpSize(1280.dp, 915.dp))
            val info = object : WindowInfo {
                override val isWindowFocused = true
                override val containerSize get() = IntSize(size.width.value.toInt(), size.height.value.toInt())
                override val containerDpSize get() = size
            }
            runDesktopComposeUiTest(width = 1280, height = 915) {
                setContent {
                    CompositionLocalProvider(LocalWindowInfo provides info) {
                        Box(Modifier.size(size)) { Screens(app, launch = null, onLaunchHandled = {}) }
                    }
                }
                test(app) { width, height ->
                    size = DpSize(width.dp, height.dp)
                    waitForIdle()
                }
            }
        }

    /** How far down the page is, whichever of its areas scrolls. */
    private fun DesktopComposeUiTest.scrolled(): Float =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes().maxOf { it.config[SemanticsProperties.VerticalScrollAxisRange].value() }

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, 30_000) {
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        fun shown() = onAllNodes(button).fetchSemanticsNodes().isNotEmpty()
        waitUntil(name, 30_000) {
            if (!shown()) { val _ = runCatching { onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(button) } }
            shown()
        }
        val _ = runCatching { onAllNodes(button).onFirst().performScrollTo() }
        onAllNodes(button).onFirst().performClick()
        waitForIdle()
    }
}
