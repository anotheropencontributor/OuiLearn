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
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlinx.coroutines.runBlocking

/** The ratings come up where Show answer was, under a finger that may tap once more. */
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

    private companion object {
        const val CARD = "lx-chien-noun"
    }
}
