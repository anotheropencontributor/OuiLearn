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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.EqualButtons
import app.ouilearn.ui.components.TypedAnswer
import app.ouilearn.ui.components.answerField
import app.ouilearn.ui.settings.FeedbackDialog
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AnswerFieldTest {
    @Test
    fun theCursorGoesToTheFieldOfEachQuestion() = runDesktopComposeUiTest {
        var question by mutableIntStateOf(1)
        var answer by mutableStateOf("")
        setContent {
            MaterialTheme {
                Column {
                    OutlinedTextField(answer, { answer = it }, Modifier.testTag("answer").answerField(question, open = true))
                    OutlinedButton(onClick = {}, Modifier.testTag("next")) { Text("Next") }
                }
            }
        }
        onNodeWithTag("answer").assertIsFocused()
        onNodeWithTag("next").requestFocus()
        question = 2
        waitForIdle()
        onNodeWithTag("answer").assertIsFocused()
    }

    /** Compose can't lay out half a million wide letters on one line. */
    @Test
    fun aBookPastedInAFieldOfOneLineIsCut() = runDesktopComposeUiTest(width = 1_440, height = 3_120) {
        val book = "MOT ".repeat(250_000)
        var answer = ""
        var report by mutableStateOf(false)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(4f)) {
                MaterialTheme {
                    Column {
                        if (report) {
                            FeedbackDialog(featureRequest = true, onDismiss = {}, onSend = { _, _ -> })
                        } else {
                            TypedAnswer(key = 1, label = "In French", open = true, onShow = {}) { answer = it }
                        }
                    }
                }
            }
        }
        onNode(hasSetTextAction()).performTextInput(book)
        onNodeWithText("Check").performClick()
        assertEquals(1_000, answer.length)
        report = true
        waitForIdle()
        onAllNodes(hasSetTextAction()).onFirst().performTextInput(book)
        waitForIdle()
    }

    /** A label that breaks into two lines at the button's exact width has room for both. */
    @Test
    fun buttonsSideBySideShowTheirWholeLabels() = runDesktopComposeUiTest(width = 800, height = 300) {
        var width by mutableIntStateOf(300)
        val clipped = mutableSetOf<Int>()
        setContent {
            MaterialTheme {
                EqualButtons(Modifier.width(width.dp)) {
                    listOf("Learn it", "Back in several months").forEach { label ->
                        OutlinedButton(onClick = {}) {
                            Text(label, onTextLayout = { if (it.didOverflowHeight || it.didOverflowWidth) clipped += width })
                        }
                    }
                }
            }
        }
        for (w in 300..460) {
            width = w
            waitForIdle()
        }
        assertEquals(emptySet(), clipped)
    }
}
