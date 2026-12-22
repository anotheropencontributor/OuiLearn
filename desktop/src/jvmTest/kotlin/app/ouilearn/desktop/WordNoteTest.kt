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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.ui.entry.EntryNote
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
}
