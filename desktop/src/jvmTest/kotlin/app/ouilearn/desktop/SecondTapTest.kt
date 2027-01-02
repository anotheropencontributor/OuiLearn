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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Buttons that come up where another one was, under a finger that may tap once more. */
@OptIn(ExperimentalTestApi::class)
class SecondTapTest {
    @Test
    fun onlyATapAfterTheAnswerIsReadGradesTheCard() = withDesktopApp { app ->
        runBlocking { app.container.study.prioritise(CARD) }
        fun graded() = runBlocking { app.container.study.cards(CARD).any { it.reps > 0 } }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
            val show = hasText("Show answer") and hasClickAction()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(show).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            // Over where Good comes up. The middle of the button is the gap between Hard and Good.
            val at = onNode(show).fetchSemanticsNode().boundsInRoot.let { Offset(it.left + it.width * 5 / 8, it.center.y) }
            mainClock.autoAdvance = false
            onRoot().performTouchInput { click(at) }
            mainClock.advanceTimeBy(100)
            onRoot().performTouchInput { click(at) }
            mainClock.advanceTimeBy(200)
            mainClock.autoAdvance = true
            waitForIdle()
            assertFalse(graded())
            onRoot().performTouchInput { click(at) }
            waitForIdle()
            waitUntil(timeoutMillis = 30_000) { graded() }
        }
    }

    /** The next card has **Show answer** where the last one had its ratings. */
    @Test
    fun theNextCardIsReadBeforeItsAnswerShows() = withDesktopApp { app ->
        runBlocking { CARDS.forEach { app.container.study.prioritise(it) } }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
            val show = hasText("Show answer") and hasClickAction()
            val good = hasContentDescription("Good", substring = true) and hasClickAction()
            fun there(what: SemanticsMatcher) = onAllNodes(what).fetchSemanticsNodes().isNotEmpty()
            waitUntil(timeoutMillis = 30_000) { there(show) }
            waitForIdle()
            onNode(show).performClick()
            waitForIdle()
            val at = onNode(good).fetchSemanticsNode().boundsInRoot.center
            mainClock.autoAdvance = false
            onRoot().performTouchInput { click(at) }
            // The grade is saved off this thread, which the clock of the page doesn't wait for.
            waitUntil(timeoutMillis = 30_000) { mainClock.advanceTimeByFrame(); there(show) }
            onRoot().performTouchInput { click(at) }
            mainClock.advanceTimeBy(300)
            mainClock.autoAdvance = true
            waitForIdle()
            assertTrue(there(show))
            onRoot().performTouchInput { click(at) }
            waitUntil(timeoutMillis = 30_000) { there(good) }
        }
    }

    /** Every page of setup has its button in the same place. Twice on one is once on the next, and the last page is seen. */
    @Test
    fun aDoubleTapInSetupSkipsNoPage() = withDesktopApp({ it.copy(animations = false) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            // The ratings have a description, with the time on them in words.
            fun named(name: String) = hasText(name) or hasContentDescription(name, substring = true)
            fun tapTwice(button: String, part: Int, next: String) {
                val node = named(button) and hasClickAction()
                waitUntil("“$button” shows", 30_000) { onAllNodes(node).fetchSemanticsNodes().isNotEmpty() }
                waitForIdle()
                val at = onNode(node).fetchSemanticsNode().boundsInRoot.let { Offset(it.left + it.width * part / 8, it.center.y) }
                mainClock.autoAdvance = false
                onRoot().performTouchInput { click(at) }
                mainClock.advanceTimeBy(130)
                onRoot().performTouchInput { click(at) }
                mainClock.advanceTimeBy(300)
                mainClock.autoAdvance = true
                waitUntil("“$next” shows", 30_000) { onAllNodes(named(next)).fetchSemanticsNodes().isNotEmpty() }
                waitForIdle()
                assertTrue(onAllNodes(named(next)).fetchSemanticsNodes().isNotEmpty(), next)
            }
            tapTwice("Continue", part = 4, next = "Try a first card")
            tapTwice("Try a first card", part = 4, next = "Show answer")
            tapTwice("Show answer", part = 5, next = "Good, comes back")
            tapTwice("Good, comes back", part = 4, next = "Go to Today")
            onNode(hasText("Go to Today") and hasClickAction()).performTouchInput { click() }
            waitUntil("Today shows", 30_000) { onAllNodes(hasText("Go to Today")).fetchSemanticsNodes().isEmpty() }
        }
    }

    private companion object {
        const val CARD = "lx-chien-noun"
        val CARDS = listOf(CARD, "lx-chat-noun", "lx-maison-noun")
    }
}
