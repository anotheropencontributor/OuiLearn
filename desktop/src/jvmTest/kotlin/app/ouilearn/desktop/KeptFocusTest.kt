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
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.KeptFocus
import app.ouilearn.ui.components.keepsFocus
import app.ouilearn.ui.components.rememberKeptFocus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalTestApi::class)
class KeptFocusTest {
    /** A key pressed while the page still looks for the button used to stop the search on the button below. */
    @Test
    fun aKeyPressedMeanwhileLeavesTheFocusOnNoOtherButton() = runDesktopComposeUiTest(width = 300, height = 300) {
        var there by mutableStateOf(true)
        lateinit var kept: KeptFocus
        lateinit var scope: CoroutineScope
        setContent {
            kept = rememberKeptFocus()
            scope = rememberCoroutineScope()
            Column(Modifier.size(300.dp).keepsFocus(kept)) {
                if (there) Box(Modifier.size(100.dp, 40.dp).testTag("left").clickable {})
                Box(Modifier.size(200.dp, 60.dp).testTag("below").clickable {})
            }
        }
        onNodeWithTag("left").performSemanticsAction(SemanticsActions.RequestFocus)
        onNodeWithTag("left").assertIsFocused()
        runOnIdle { kept.keep() }
        there = false
        waitForIdle()
        var looks = 0
        var found: Boolean? = null
        runOnIdle { scope.launch { found = kept.giveBack { ++looks < 3 } } }
        waitUntil { found != null }
        assertEquals(3, looks)
        onNodeWithTag("below").assertIsNotFocused()
    }
}
