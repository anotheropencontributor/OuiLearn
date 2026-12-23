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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.ui.components.ChoiceMenu
import kotlin.test.Test
import kotlin.test.assertEquals

/** The arrow keys in a menu of choices start from the one in use, or from the first with none in use. */
@OptIn(ExperimentalTestApi::class)
class ChoiceMenuTest {
    @Test
    fun arrowsStartFromTheChoiceInUse() = assertEquals("third", picked(inUse = "second"))

    @Test
    fun arrowsStartFromTheFirstWithNoneInUse() = assertEquals("second", picked(inUse = "none"))

    /** What the down arrow and Enter choose in a menu opened with the keyboard. */
    private fun picked(inUse: String): String? {
        var picked: String? = null
        runDesktopComposeUiTest(width = 400, height = 400) {
            setContent {
                var open by remember { mutableStateOf(false) }
                Box {
                    TextButton(onClick = { open = true }) { Text("Menu") }
                    ChoiceMenu(open, { open = false }, listOf("first", "second", "third"), inUse, label = { it }, onSelect = { picked = it })
                }
            }
            onNodeWithText("Menu").requestFocus()
            onNodeWithText("Menu").performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            listOf(Key.DirectionDown, Key.Enter).forEach { key ->
                onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
                waitForIdle()
            }
        }
        return picked
    }
}
