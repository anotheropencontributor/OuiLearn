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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.ui.settings.PasswordDialog
import kotlin.test.Test
import kotlin.test.assertEquals

/** Enter in the box for a backup's password goes on, like the button under it. */
@OptIn(ExperimentalTestApi::class)
class PasswordEnterTest {
    @Test
    fun enterGoesOnOnceSomethingIsTyped() = runDesktopComposeUiTest(width = 600, height = 500) {
        val given = mutableListOf<String>()
        setContent { PasswordDialog(wrong = false, onDismiss = {}) { given += it.concatToString() } }
        val field = onNode(hasSetTextAction())
        field.requestFocus()
        field.performKeyInput { pressKey(Key.Enter) }
        assertEquals(emptyList(), given)
        field.performTextInput("bonjour")
        field.performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf("bonjour"), given)
    }
}
