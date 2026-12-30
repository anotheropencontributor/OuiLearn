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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordMarker
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.MarkedText
import app.ouilearn.ui.components.MenuAction
import app.ouilearn.ui.components.RightClickMenu
import app.ouilearn.ui.components.SelectableText
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.WordMarks
import kotlin.test.Test
import kotlin.test.assertEquals

/** The mouse additions keep what a click already did: a word in selectable text still opens. */
@OptIn(ExperimentalTestApi::class)
class PointerInputTest {
    @Test
    fun aWordInSelectableTextStillOpensOnAClick() = runComposeUiTest {
        var opened = ""
        setContent {
            SelectableText {
                BasicText(buildAnnotatedString { withLink(LinkAnnotation.Clickable("chat") { opened = "chat" }) { append("chat") } })
            }
        }
        onNodeWithText("chat").performClick()
        runOnIdle { assertEquals("chat", opened) }
    }

    @Test
    fun aRightClickOpensTheMenuAndAnItemRuns() = runComposeUiTest {
        var copied = false
        setContent {
            RightClickMenu(actions = { listOf(MenuAction("Copy the French") { copied = true }) }) {
                Box(Modifier.size(200.dp, 48.dp)) { BasicText("chat") }
            }
        }
        onNodeWithText("chat").performMouseInput { rightClick() }
        onNodeWithText("Copy the French").performClick()
        runOnIdle { assertEquals(true, copied) }
    }

    /** The words of a page can be clicked a moment after it opens, and by then its text may already be being selected. */
    @Test
    fun aTextBeingSelectedCanGetItsWords() = runComposeUiTest {
        var marks by mutableStateOf<WordMarks?>(null)
        setContent {
            SelectableText {
                Column {
                    MarkedText("Le chat dort.", marks, TextStyle.Default, onWord = {})
                    BasicText("The cat is asleep.")
                }
            }
        }
        onNodeWithText("Le chat dort.").performMouseInput {
            moveTo(centerLeft)
            press()
            moveTo(center)
        }
        waitForIdle()
        marks = WordMarks(WordMarker(listOf(MarkWord("chat", "chat", "cat", Level.A1))), null, Level.A1, emptySet(), underline = false)
        waitForIdle()
        onNodeWithText("The cat is asleep.").performMouseInput {
            moveTo(center)
            moveTo(centerRight)
            release()
        }
        onNodeWithText("Le chat dort.").assertExists()
    }

    /** The list of every lesson and text with a word opens from the selectable part of the word's page. */
    @Test
    fun aSheetOpenedFromSelectableTextTakesTheMouseAndAFinger() = runComposeUiTest {
        var opened = 0
        setContent {
            SelectableText {
                AppSheet(onDismissRequest = {}, title = "A sheet") {
                    BasicText("On the sheet")
                    BasicText("A row", Modifier.clickable { opened++ }.padding(16.dp))
                }
            }
        }
        waitForIdle()
        onNodeWithText("On the sheet").performMouseInput { click() }
        onNodeWithText("On the sheet").performTouchInput { longClick() }
        onNodeWithText("A row").performMouseInput { click() }
        runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun theLabelOfAButtonInSelectableTextTakesTheMouse() = runComposeUiTest {
        setContent { SelectableText { Tip("Listen") { Box(Modifier.size(48.dp).testTag("button")) } } }
        onNodeWithTag("button", useUnmergedTree = true).performMouseInput { moveTo(center) }
        onNodeWithText("Listen").performMouseInput { click() }
        waitForIdle()
    }

    @Test
    fun theLabelOfAButtonInSelectableTextTakesAFinger() = runComposeUiTest {
        setContent { SelectableText { Tip("Listen") { Box(Modifier.size(48.dp).testTag("button")) } } }
        onNodeWithTag("button", useUnmergedTree = true).performTouchInput { longClick() }
        onNodeWithText("Listen").performTouchInput { longClick() }
        waitForIdle()
    }
}
