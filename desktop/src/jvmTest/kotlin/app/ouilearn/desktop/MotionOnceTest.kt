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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.AnswerButton
import app.ouilearn.ui.components.Confetti
import app.ouilearn.ui.components.KeyHandlers
import app.ouilearn.ui.components.LocalKeyHandlers
import app.ouilearn.ui.components.rememberArrival
import app.ouilearn.ui.components.rememberEntrance
import app.ouilearn.ui.components.rememberGrowth
import app.ouilearn.ui.study.StudyScreen
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** What moves to show something new does so once, and not again on what is already known. */
@OptIn(ExperimentalTestApi::class)
class MotionOnceTest : RoundTests() {
    @Test
    fun aBlockGoesOnFromWhereItWas() = goesOn { rememberEntrance(0) }

    @Test
    fun anAnswerGoesOnFromWhereItWas() = goesOn { rememberArrival("question 3") }

    @Test
    fun aChartGoesOnFromWhereItWas() = goesOn { rememberGrowth() }

    /** Leaves a page while something on it still moves, and comes back to it. */
    private fun goesOn(progress: @Composable () -> State<Float>) = runDesktopComposeUiTest(width = 100, height = 100) {
        var there by mutableStateOf(true)
        var now = -1f
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalAnimations provides true) {
                val kept = rememberSaveableStateHolder()
                if (there) kept.SaveableStateProvider("page") { now = progress().value }
            }
        }
        repeat(8) { mainClock.advanceTimeByFrame() }
        val left = now
        assertTrue(left > 0.2f && left < 1f, "on its way at $left")
        there = false
        repeat(2) { mainClock.advanceTimeByFrame() }
        now = -1f
        there = true
        mainClock.advanceTimeByFrame()
        assertTrue(now >= left, "back at $now after $left")
        mainClock.advanceTimeBy(3_000)
        assertEquals(1f, now)
        there = false
        repeat(2) { mainClock.advanceTimeByFrame() }
        there = true
        mainClock.advanceTimeByFrame()
        assertEquals(1f, now)
    }

    /** The right answer's colour must not fade out on a choice of the next question, which would give a wrong one away as the right one. */
    @Test
    fun theNextQuestionStartsWithPlainChoices() = runDesktopComposeUiTest(width = 200, height = 60) {
        var answered by mutableStateOf(true)
        var ground = Color.Unspecified
        setContent {
            OuiLearnTheme(Settings(animations = true)) {
                ground = MaterialTheme.colorScheme.background
                Box(Modifier.fillMaxSize().background(ground)) {
                    AnswerButton({}, answered, right = answered, wrong = false, modifier = Modifier.fillMaxWidth().height(56.dp)) {}
                }
            }
        }
        fun middle() = onRoot().captureToImage().toPixelMap()[100, 28]
        waitForIdle()
        assertTrue(middle() != ground, "the right answer has its colour")
        mainClock.autoAdvance = false
        answered = false
        mainClock.advanceTimeByFrame()
        assertEquals(ground, middle())
        // It still blends in when that question is answered.
        answered = true
        mainClock.advanceTimeByFrame()
        assertEquals(ground, middle())
        mainClock.advanceTimeBy(1_000)
        assertTrue(middle() != ground)
    }

    /** What was celebrated without animations isn't made up for once they are on. */
    @Test
    fun confettiDoesNotWaitForAnimations() = runDesktopComposeUiTest(width = 200, height = 200) {
        var animate by mutableStateOf(false)
        setContent { CompositionLocalProvider(LocalAnimations provides animate) { Box(Modifier.fillMaxSize()) { Confetti("goal") } } }
        waitForIdle()
        mainClock.autoAdvance = false
        animate = true
        mainClock.advanceTimeBy(600)
        assertTrue(!moves())
    }

    /** One card ends the session and reaches the day's goal. */
    @Test
    fun theGoalAndTheEndShareTheirConfetti() {
        runBlocking { container.settings.update { it.copy(animations = true, newPerDay = 1, dailyGoal = 1, celebrations = true) } }
        val keys = KeyHandlers()
        val focus = FocusRequester()
        play({
            CompositionLocalProvider(LocalKeyHandlers provides keys) {
                Box(Modifier.onPreviewKeyEvent(keys::handle).focusRequester(focus).focusTarget()) { StudyScreen(topic = null, onClose = {}, onOpenEntry = {}) }
            }
        }) {
            waitUntil(timeoutMillis = 60_000) { shows("Show answer") }
            waitForIdle()
            press("Show answer")
            waitForIdle()
            mainClock.autoAdvance = false
            runOnUiThread { focus.requestFocus() }
            onRoot().performKeyInput { pressKey(Key.Four) }
            waitUntil(timeoutMillis = 30_000) {
                mainClock.advanceTimeByFrame()
                shows("Done")
            }
            mainClock.advanceTimeBy(600)
            assertTrue(moves(), "confetti falls")
            // The goal's message goes after four seconds, and its confetti has ended by then.
            mainClock.advanceTimeBy(3_900)
            repeat(6) {
                assertTrue(!moves(), "confetti falls again")
                mainClock.advanceTimeBy(200)
            }
        }
    }

    private fun DesktopComposeUiTest.moves(): Boolean {
        fun picture() = onRoot().captureToImage().toPixelMap().buffer.copyOf()
        val before = picture()
        mainClock.advanceTimeBy(100)
        return !before.contentEquals(picture())
    }
}
