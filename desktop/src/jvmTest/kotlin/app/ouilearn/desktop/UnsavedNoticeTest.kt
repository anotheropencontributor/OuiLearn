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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.UnsavedNotice
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred

/** The notice over a page while a change can't be saved: what it says, and what Try again does. */
@OptIn(ExperimentalTestApi::class)
class UnsavedNoticeTest {
    private val before = Locale.getDefault()

    @BeforeTest
    fun english() = Locale.setDefault(Locale.UK)

    @AfterTest
    fun restore() = Locale.setDefault(before)

    @Test
    fun saysWhatHappenedUntilItIsSaved() = runComposeUiTest {
        var unsaved by mutableStateOf(false)
        var attempt = CompletableDeferred<Boolean>()
        setContent {
            UnsavedNotice(unsaved, retry = { attempt.await() }) { Box(Modifier.fillMaxSize()) { Text("The page") } }
        }
        onNodeWithText("Try again").assertDoesNotExist()

        unsaved = true
        onNodeWithText("Not saved yet.", substring = true).assertExists()
        onNodeWithText("The page").assertExists()
        onNodeWithText("Try again").assertHeightIsAtLeast(48.dp).performClick()
        onNodeWithText("Try again").assertIsNotEnabled()
        attempt.complete(false)
        onNodeWithText("Still not saved.", substring = true).assertExists()

        attempt = CompletableDeferred(true)
        mainClock.autoAdvance = false
        onNodeWithText("Try again").performClick()
        unsaved = false
        mainClock.advanceTimeBy(500)
        onNodeWithText("Saved").assertExists()
        onNodeWithText("Try again").assertDoesNotExist()
        mainClock.advanceTimeBy(4_000)
        onNodeWithText("Saved").assertDoesNotExist()
        onNodeWithText("The page").assertExists()
    }
}
