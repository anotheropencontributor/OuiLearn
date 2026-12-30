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
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.ArrowKeysPage
import app.ouilearn.ui.components.KeyHandlers
import app.ouilearn.ui.components.LocalKeyHandlers
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.PageKeys
import app.ouilearn.ui.components.rememberArrowKeys
import app.ouilearn.ui.components.rememberKeptFocus
import kotlin.test.Test
import kotlin.test.assertEquals

/** Space and Enter after a click on a button that stays, such as Undo above a question with choices. */
@OptIn(ExperimentalTestApi::class)
class ClickedButtonKeysTest {
    private var pressed by mutableIntStateOf(0)
    private var listened by mutableIntStateOf(0)
    private var next by mutableIntStateOf(0)
    private var question by mutableStateOf(true)
    private var choosing by mutableStateOf(true)

    @Test
    fun aQuestionLeavesAClickedButtonAlone() = onPage {
        click()
        press(Key.Spacebar)
        press(Key.Enter)
        assertEquals(1 to 0, pressed to next)
        // Tab goes on from the button, and then its frame says what the keys do.
        press(Key.Tab)
        press(Key.Spacebar)
        assertEquals(1 to 1, pressed to listened)
    }

    @Test
    fun anAnsweredQuestionGoesOn() = onPage {
        choosing = false
        click()
        press(Key.Spacebar)
        click()
        press(Key.Enter)
        assertEquals(2 to 2, pressed to next)
    }

    @Test
    fun aPageWithoutUseForTheKeysLeavesThemToTheButton() = onPage {
        question = false
        click()
        press(Key.Spacebar)
        assertEquals(2 to 0, pressed to next)
    }

    private fun DesktopComposeUiTest.click() {
        onNodeWithText("Undo").performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun onPage(test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 400, height = 300) {
        setContent {
            val keys = remember { PageKeys() }
            val root = remember { FocusRequester() }
            val handlers = remember { KeyHandlers() }
            val arrows = rememberArrowKeys(keys, rememberCoroutineScope(), animate = false)
            SideEffect { keys.dispatch = handlers::handle }
            CompositionLocalProvider(LocalPageKeys provides keys, LocalKeyHandlers provides handlers) {
                Box(
                    Modifier.then(keys.watch).then(keys.modifier)
                        .onKeyEvent { keys.dispatch(it) || arrows.handle(it) }
                        .onFocusChanged {
                            keys.idle = it.isFocused
                            if (!it.hasFocus && keys.byKeys) root.requestFocus()
                        }
                        .focusRequester(root)
                        .focusTarget(),
                ) {
                    ArrowKeysPage(rememberKeptFocus(), keys) {
                        Column {
                            TextButton(onClick = { pressed++ }) { Text("Undo") }
                            TextButton(onClick = { listened++ }) { Text("Listen") }
                            if (question) AnswerKeys(count = 2, choosing = choosing, onChoose = {}, onNext = { next++ })
                        }
                    }
                }
            }
        }
        waitForIdle()
        test()
    }
}
