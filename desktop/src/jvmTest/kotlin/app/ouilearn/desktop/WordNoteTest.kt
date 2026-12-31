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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import app.ouilearn.ui.entry.EntryNote
import app.ouilearn.ui.entry.ReportDialog
import app.ouilearn.ui.settings.FeedbackDialog
import kotlin.test.Test
import kotlin.test.assertEquals

/** The field for the note on a word, when the database is a moment behind what the page gave it. */
@OptIn(ExperimentalTestApi::class)
class WordNoteTest {
    /** The page's last note is saved, but the field opens before the database has said so. */
    @Test
    fun theOlderNoteIsNotSavedOverTheNewerOne() = runDesktopComposeUiTest {
        var stored by mutableStateOf("a shelf")
        var open by mutableStateOf(true)
        val saved = mutableListOf<String>()
        setContent {
            if (open) EntryNote(stored, unsaved = null, given = "like étage", onSave = { text, _ -> saved += text }, onNoteFocusChanged = {})
        }
        // Longer than the pause in the typing after which the field saves.
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
        assertEquals(emptyList(), saved)
        stored = "like étage"
        waitForIdle()
        onNode(hasSetTextAction()).assertTextContains("like étage")
        open = false
        waitForIdle()
        assertEquals(emptyList(), saved)
    }

    /** Closed in that same moment, it saves nothing either. */
    @Test
    fun closingTheFieldAtOnceSavesNothing() = runDesktopComposeUiTest {
        var open by mutableStateOf(true)
        val saved = mutableListOf<String>()
        setContent {
            if (open) EntryNote("a shelf", unsaved = null, given = "like étage", onSave = { text, _ -> saved += text }, onNoteFocusChanged = {})
        }
        open = false
        waitForIdle()
        assertEquals(emptyList(), saved)
    }

    /** Three thousand short lines are taller than Compose can lay out on a sharp phone. */
    @Test
    fun aLongListPastedInAFieldOpens() = runDesktopComposeUiTest(width = 1_440, height = 3_120) {
        val list = "un mot\n".repeat(5_000)
        var page by mutableStateOf(0)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(4f)) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    when (page) {
                        0 -> EntryNote(list, unsaved = null, given = null, onSave = { _, _ -> }, onNoteFocusChanged = {})
                        1 -> ReportDialog(onDismiss = {}, onSend = { _, _ -> })
                        else -> FeedbackDialog(featureRequest = true, onDismiss = {}, onSend = { _, _ -> })
                    }
                }
            }
        }
        onNode(hasSetTextAction()).assertTextContains("un mot", substring = true)
        page = 1
        waitForIdle()
        onNode(hasSetTextAction()).performTextInput(list)
        page = 2
        waitForIdle()
        onAllNodes(hasSetTextAction()).onLast().performTextInput(list)
        waitForIdle()
    }

    /** Android closes an app that keeps a million characters for later, or hands them to the browser. */
    @Test
    fun aReportTakesNoMoreThanItCanSend() = runDesktopComposeUiTest {
        var feature by mutableStateOf(false)
        val sent = mutableListOf<String>()
        setContent {
            if (feature) FeedbackDialog(featureRequest = true, onDismiss = {}, onSend = { _, text -> sent += text })
            else ReportDialog(onDismiss = {}, onSend = { _, text -> sent += text })
        }
        val book = "a".repeat(1_000_000)
        onAllNodes(isSelectable()).onFirst().performClick()
        onNode(hasSetTextAction()).performTextInput(book)
        onNodeWithText("Continue to GitHub").performClick()
        feature = true
        waitForIdle()
        onAllNodes(hasSetTextAction()).onLast().performTextInput(book)
        onNodeWithText("Continue to GitHub").performClick()
        assertEquals(listOf(5_000, 5_000), sent.map { it.length })
    }
}
