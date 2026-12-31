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
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.MessageHost
import app.ouilearn.ui.components.showNow
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.NoteMessages
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.note_deleted
import app.ouilearn.ui.res.today_taken_off
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** The short messages at the foot of a page: one at a time, each on the page it is about. */
@OptIn(ExperimentalTestApi::class)
class MessagesTest {
    private var page by mutableStateOf(0)
    private val ofPage = SnackbarHostState()
    private lateinit var scope: CoroutineScope

    private fun pages(test: DesktopComposeUiTest.(OpenNotes) -> Unit) = withDesktopApp { app ->
        val notes = OpenNotes(app.container)
        runDesktopComposeUiTest(width = 412, height = 800) {
            setContent {
                scope = rememberCoroutineScope()
                val holder = rememberSaveableStateHolder()
                CompositionLocalProvider(LocalAppServices provides app.container, LocalOpenNotes provides notes) {
                    OuiLearnTheme(Settings()) {
                        holder.SaveableStateProvider(page) { NoteMessages { Box(Modifier.fillMaxSize()) { MessageHost(remember { ofPage }) } } }
                    }
                }
            }
            test(notes)
        }
    }

    private fun DesktopComposeUiTest.count(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().size

    private fun DesktopComposeUiTest.goTo(next: Int) {
        page = next
        waitForIdle()
        mainClock.advanceTimeBy(300)
    }

    @Test
    fun aChangeThatLeadsToAnotherPageIsSaidOnBothAndNoFurther() = pages { notes ->
        mainClock.autoAdvance = false
        notes.say(Res.string.note_deleted) {}
        mainClock.advanceTimeBy(300)
        assertEquals(1, count("Note deleted"))
        goTo(1)
        assertEquals(1, count("Note deleted"))
        // Back where it was said, as after a new week that opened.
        goTo(0)
        assertEquals(1, count("Note deleted"))
        goTo(2)
        assertEquals(0, count("Note deleted"))
        assertEquals(null, notes.message.value)
    }

    @Test
    fun aMessageThatWasReadStaysBehind() = pages { notes ->
        mainClock.autoAdvance = false
        notes.say(Res.string.note_deleted) {}
        mainClock.advanceTimeBy(1_500)
        assertEquals(1, count("Note deleted"))
        goTo(1)
        assertEquals(0, count("Note deleted"))
        goTo(0)
        assertEquals(0, count("Note deleted"))
    }

    @Test
    fun undoGoesWithWhatItWouldTakeBack() = pages { notes ->
        mainClock.autoAdvance = false
        val fits = MutableStateFlow(true)
        notes.say(Res.string.today_taken_off, fits, Res.string.nav_today) {}
        mainClock.advanceTimeBy(300)
        assertEquals(1, count("Today is off Today"))
        fits.value = false
        mainClock.advanceTimeBy(500)
        assertEquals(0, count("Today is off Today"))
    }

    @Test
    fun theNewestOfSeveralIsTheOnlyOne() = pages { notes ->
        mainClock.autoAdvance = false
        repeat(3) {
            scope.launch { ofPage.showNow("Copied") }
            mainClock.advanceTimeBy(300)
        }
        assertEquals(1, count("Copied"))
        notes.say(Res.string.note_deleted) {}
        mainClock.advanceTimeBy(500)
        assertEquals(1, count("Note deleted"))
        assertEquals(0, count("Copied"))
        scope.launch { ofPage.showNow("Copied") }
        mainClock.advanceTimeBy(500)
        assertEquals(1, count("Copied"))
        assertEquals(0, count("Note deleted"))
        // None of the first three waits its turn.
        mainClock.advanceTimeBy(5_000)
        assertEquals(0, count("Copied"))
        assertEquals(null, notes.message.value)
    }
}
