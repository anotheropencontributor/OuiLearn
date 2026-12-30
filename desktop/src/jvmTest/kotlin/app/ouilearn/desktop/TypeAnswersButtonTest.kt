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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.Density
import app.ouilearn.data.AnswerMode
import app.ouilearn.ui.Launch
import app.ouilearn.ui.platform.commandIsMeta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The keyboard button beside **Show answer**, which goes over to typing the answers and back. */
@OptIn(ExperimentalTestApi::class)
class TypeAnswersButtonTest {
    private val button = hasContentDescription("Type the answers") and hasClickAction()
    private val back = hasContentDescription("Flip and grade myself") and hasClickAction()
    private val show = hasText("Show answer") and hasClickAction()

    @Test
    fun itStandsBesideShowAnswerAndGoesBothWays() = study(360, 740) { app ->
        beside()
        press(button, hasField = true)
        // The way back stands in its place, right of Check.
        assertTrue(onAllNodes(button).fetchSemanticsNodes().isEmpty())
        val check = onNode(hasText("Check") and hasClickAction()).fetchSemanticsNode().boundsInRoot
        assertTrue(onNode(back).fetchSemanticsNode().boundsInRoot.left >= check.right)
        assertEquals(AnswerMode.Type, runBlocking { app.container.settings.current().answerMode })
        press(back, hasField = false)
        beside()
        assertEquals(AnswerMode.Flip, runBlocking { app.container.settings.current().answerMode })
        // The ratings have the row to themselves.
        onNode(show).performSemanticsAction(SemanticsActions.OnClick)
        waitUntil("the ratings", 30_000) { onAllNodes(hasContentDescription("Good", substring = true) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(button).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun itFitsASmallPhoneWithLargeText() = study(320, 568, font = 2f) { beside() }

    @Test
    fun itsShortcutWorksFromTheFieldToo() = study(1366, 768) {
        beside()
        shortcut()
        waitForField(true)
        onNode(hasSetTextAction()).performTextInput("t")
        shortcut()
        waitForField(false)
    }

    /** Held down, the keys count once. */
    @Test
    fun aHeldShortcutDoesntFlipBackAndForth() = study(1366, 768) {
        for ((repeats, typing) in listOf(1 to true, 2 to false)) {
            onAllNodes(isRoot()).onFirst().performKeyInput {
                withKeyDown(if (commandIsMeta()) Key.MetaLeft else Key.CtrlLeft) {
                    keyDown(Key.T)
                    advanceEventTime(510L + 50 * (repeats - 1))
                    keyUp(Key.T)
                }
            }
            waitForField(typing)
        }
    }

    /** Side by side in the window, and equally tall. */
    private fun DesktopComposeUiTest.beside() {
        val left = onNode(show).fetchSemanticsNode().boundsInRoot
        val right = onNode(button).fetchSemanticsNode().boundsInRoot
        assertTrue(right.left >= left.right && right.right <= onAllNodes(isRoot()).onFirst().fetchSemanticsNode().boundsInRoot.right, "$left and $right")
        assertEquals(left.top to left.bottom, right.top to right.bottom)
        assertTrue(right.width >= 48f && right.height >= 48f, "$right")
    }

    private fun DesktopComposeUiTest.press(which: SemanticsMatcher, hasField: Boolean) {
        onNode(which).performSemanticsAction(SemanticsActions.OnClick)
        waitForField(hasField)
    }

    private fun DesktopComposeUiTest.shortcut() {
        onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(if (commandIsMeta()) Key.MetaLeft else Key.CtrlLeft) { pressKey(Key.T) } }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.waitForField(shown: Boolean) {
        waitUntil("the field: $shown", 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() == shown }
        waitForIdle()
    }

    private fun study(width: Int, height: Int, font: Float = 1f, test: DesktopComposeUiTest.(DesktopApp) -> Unit) = withDesktopApp { app ->
        runDesktopComposeUiTest(width = width, height = height) {
            setContent { CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = font)) { Screens(app, launch = Launch.Study, onLaunchHandled = {}) } }
            waitUntil("the first card", 60_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            test(app)
        }
    }
}
