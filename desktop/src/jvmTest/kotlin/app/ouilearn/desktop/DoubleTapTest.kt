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
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import app.ouilearn.core.deck.Level
import app.ouilearn.ui.gender.GenderDrillScreen
import app.ouilearn.ui.triage.TriageScreen
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** What comes up in a round under a finger that taps twice is seen before it is pressed. */
@OptIn(ExperimentalTestApi::class)
class DoubleTapTest : RoundTests() {
    /** Taps twice on the button that shows [text], the second time over whatever has come up there, and waits for the page to come to rest. */
    private fun DesktopComposeUiTest.tapTwice(text: String, across: Float) {
        val at = onAllNodes(hasText(text) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot.let { Offset(it.left + it.width * across, it.center.y) }
        mainClock.autoAdvance = false
        onRoot().performTouchInput { click(at) }
        mainClock.advanceTimeBy(100)
        onRoot().performTouchInput { click(at) }
        mainClock.advanceTimeBy(100)
        mainClock.autoAdvance = true
        waitForIdle()
    }

    @Test
    fun theEndOfARoundIsSeen() {
        val endings = runBlocking { container.content.genderFile().endings.size }
        play({ GenderDrillScreen(onBack = {}, infinite = false, endingsMode = true) }, width = 412, height = 915) {
            waitUntil(timeoutMillis = 60_000) { shows("1 of $endings") }
            repeat(endings) { asked ->
                press("Masculine")
                waitForIdle()
                // To the left, where the end page has a button too.
                if (asked < endings - 1) press("Next") else tapTwice("Next", across = 0.25f)
                waitForIdle()
            }
            assertTrue(shows("Another round"), "${texts()}")
            press("Another round")
            waitForIdle()
            assertTrue(shows("1 of $endings"))
        }
    }

    /** The four choices stay in place from word to word. */
    @Test
    fun theNextWordToSortIsSeen() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.B1) } }
        play({ TriageScreen(onClose = {}, onPickWords = {}) }, width = 412, height = 915) {
            waitUntil(timeoutMillis = 60_000) { shows("Learn it") }
            waitForIdle()
            val at = onAllNodes(hasText("Learn it") and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot.center
            val first = texts()
            fun sorted(count: Int) = texts().any { it.startsWith("$count ") && "sorted" in it }
            mainClock.autoAdvance = false
            onRoot().performTouchInput { click(at) }
            // The mark is saved off this thread, which the clock of the page doesn't wait for.
            waitUntil(timeoutMillis = 30_000) { mainClock.advanceTimeByFrame(); sorted(1) }
            onRoot().performTouchInput { click(at) }
            mainClock.advanceTimeBy(100)
            mainClock.autoAdvance = true
            repeat(5) {
                waitForIdle()
                Thread.sleep(50)
            }
            assertTrue(sorted(1) && texts() != first, "${texts()}")
            onRoot().performTouchInput { click(at) }
            waitUntil(timeoutMillis = 30_000) { sorted(2) }
        }
    }

    /** The bar stays as it is, so two quick taps on Undo take back two words. */
    @Test
    fun undoTakesQuickTaps() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.B1) } }
        play({ TriageScreen(onClose = {}, onPickWords = {}) }, width = 412, height = 915) {
            waitUntil(timeoutMillis = 60_000) { shows("Learn it") }
            fun sorted(count: Int) = texts().any { it.startsWith("$count ") && "sorted" in it }
            repeat(3) { before ->
                waitForIdle()
                press("Learn it")
                waitUntil(timeoutMillis = 30_000) { sorted(before + 1) }
            }
            waitForIdle()
            val undo = onNode(hasContentDescription("Undo") and hasClickAction())
            mainClock.autoAdvance = false
            undo.performTouchInput { click() }
            waitUntil(timeoutMillis = 30_000) { mainClock.advanceTimeByFrame(); sorted(2) }
            // The button is let go of a few frames after the word is back.
            mainClock.advanceTimeBy(50)
            undo.performTouchInput { click() }
            mainClock.autoAdvance = true
            waitUntil(timeoutMillis = 30_000) { sorted(1) }
        }
    }
}
