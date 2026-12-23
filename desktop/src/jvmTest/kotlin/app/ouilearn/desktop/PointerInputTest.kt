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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.MenuAction
import app.ouilearn.ui.components.RightClickMenu
import app.ouilearn.ui.components.SelectableText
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
}
