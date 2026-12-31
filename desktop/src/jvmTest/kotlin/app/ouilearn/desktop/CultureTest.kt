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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.today.TodayTile
import app.ouilearn.core.today.TodayTiles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The bar about culture in Reading, its page, and what the page adds to Today and to the routine. */
@OptIn(ExperimentalTestApi::class)
class CultureTest {
    private fun settings(app: DesktopApp) = runBlocking { app.container.settings.current() }

    @Test
    fun theBarStaysAsItWasLeft() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Reading")
            waitFor(BAR)
            assertTrue(!shows("See all"))
            click(BAR, substring = true)
            waitFor("See all")
            waitUntil(timeoutMillis = 30_000) { settings(app).cultureOpen }
            click("Lessons")
            click("Reading")
            waitFor("See all")
            click("See all")
            waitFor("How people live")
        }
    }

    /** The rows under the bar keep to its edge at every moment of its opening and closing, and never lie over it. */
    @Test
    fun theRowsUnderTheBarMoveWithIt() = withApp(animations = true) { app ->
        runDesktopComposeUiTest(width = 1366, height = 768) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Reading")
            waitFor(BAR)
            mainClock.advanceTimeBy(2_000)
            waitForIdle()
            val bar = hasText("Culture") and SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)
            fun top() = onAllNodes(hasText("Your texts")).onFirst().fetchSemanticsNode().boundsInRoot.top
            fun inBar() = onAllNodes(hasText("Show answer") or hasText("See all")).fetchSemanticsNodes().filter { it.boundsInRoot.height > 0 }.maxOfOrNull { it.boundsInRoot.bottom } ?: 0f
            mainClock.autoAdvance = false
            for (open in listOf(true, false)) {
                val before = top()
                onAllNodes(bar).onFirst().performSemanticsAction(SemanticsActions.OnClick)
                waitUntil("the fold is saved", timeoutMillis = 30_000) { settings(app).cultureOpen == open }
                repeat(60) {
                    mainClock.advanceTimeByFrame()
                    assertTrue(inBar() <= top(), "frame $it, ${inBar()} is under ${top()}")
                }
                assertTrue(if (open) top() > before else top() < before)
            }
            mainClock.autoAdvance = true
        }
    }

    @Test
    fun itsPageAddsATileAndAStepThatCanBeUndone() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            val before = settings(app)
            assertTrue(before.todayTiles.isEmpty() && before.routine.items.none { it.kind == RoutineKind.Culture })
            click("Learn")
            click("Reading")
            click(BAR, substring = true)
            click("See all")
            click("Add to Today")
            waitUntil(timeoutMillis = 30_000) { settings(app).todayTiles.isNotEmpty() }
            // The tiles that were there stay, and the new one comes after them.
            val shown = TodayTiles.forLevel(before.startLevel, TodayTiles.ON_A_PHONE, notes = true)
            assertEquals((shown + TodayTile.Culture).map { it.name }, settings(app).todayTiles)
            waitUntil(timeoutMillis = 30_000) { !shows("Add to Today") }
            click("Undo")
            waitUntil(timeoutMillis = 30_000) { settings(app).todayTiles.isEmpty() }
            click("Add to your routine")
            waitUntil(timeoutMillis = 30_000) { settings(app).routine.items.any { it.kind == RoutineKind.Culture } }
            assertEquals(before.routine.items, settings(app).routine.items.dropLast(1))
            waitUntil(timeoutMillis = 30_000) { !shows("Add to your routine") }
            click("Undo")
            waitUntil(timeoutMillis = 30_000) { settings(app).routine == before.routine }
        }
    }

    /** In a card as high as the one beside it, a button on the second line was cut away. */
    @Test
    fun bothButtonsShowUnderTheirWordsInLargeText() = withDesktopApp({ pastSetup(it).copy(firstDays = false, animations = false, uiTextScale = 1.5f) }) { app ->
        runDesktopComposeUiTest(width = 760, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Reading")
            click(BAR, substring = true)
            click("See all")
            waitFor("Add to your routine")
            val (day, routine) = listOf("Add to Today", "Add to your routine").map { onAllNodes(hasContentDescription(it) and hasClickAction()).onFirst().fetchSemanticsNode() }
            val joke = onAllNodes(hasText("A joke")).onFirst().fetchSemanticsNode().boundsInRoot
            assertTrue(joke.left > day.boundsInRoot.right, "the cards are side by side")
            val read = onAllNodes(hasText("Read it") and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
            for (button in listOf(day, routine)) {
                assertTrue(button.boundsInRoot.top >= read.bottom, "${button.boundsInRoot} is under $read")
                assertTrue(button.boundsInRoot.height >= button.size.height * 0.8f, "${button.boundsInRoot} of ${button.size}")
            }
        }
    }

    private fun DesktopComposeUiTest.shows(text: String) =
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) { shows(text) }

    private fun DesktopComposeUiTest.click(name: String, substring: Boolean = false) {
        val button = (hasContentDescription(name) or hasText(name, substring)) and hasClickAction() and !hasSetTextAction()
        fun shown() = onAllNodes(button).fetchSemanticsNodes().isNotEmpty()
        waitUntil(name, timeoutMillis = 30_000) {
            if (!shown()) { val _ = runCatching { onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(button) } }
            shown()
        }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(animations: Boolean = false, test: (DesktopApp) -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false, animations = animations) }, test = test)

    private companion object {
        const val BAR = "and a joke"
    }
}
