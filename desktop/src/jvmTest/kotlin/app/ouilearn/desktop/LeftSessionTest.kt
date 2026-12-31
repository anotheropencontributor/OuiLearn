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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.data.Settings
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.Launch
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking

/** A session left for another tab stays as it was, and isn't heard from there. */
@OptIn(ExperimentalTestApi::class)
class LeftSessionTest {
    private class Heard : Speaker {
        val words = CopyOnWriteArrayList<String>()
        override val speaking = MutableStateFlow<String?>(null)

        override fun say(text: String, settings: Settings) {
            words += text
        }

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = SpeechEnd.Finished

        override fun stop() = Unit
    }

    @Test
    fun itsNextCardIsNotReadOverAnotherPage() = withDesktopApp { app ->
        runBlocking { app.container.study.prioritise(CARD) }
        val heard = Heard()
        val services = object : AppServices by app.container {
            override val speaker = heard
        }
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { AppScreens(services, launch = Launch.Study, onLaunchHandled = {}) }
            waitUntil("the first card is read", 30_000) { heard.words.isNotEmpty() }
            assertEquals(listOf("un chien"), heard.words.map { it.substringBefore(",") })
            waitForIdle()
            onAllNodes((hasText("Learn") or hasContentDescription("Learn")) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            waitUntil("the session is left", 30_000) { onAllNodes(hasText("Show answer")).fetchSemanticsNodes().isEmpty() }
            waitForIdle()
            // The session moves on from a word that is put away, as it does when a card's wait is over.
            runBlocking { app.container.study.mark(CARD, Flag.Mastered, app.container.settings.current()) }
            repeat(20) {
                waitForIdle()
                Thread.sleep(100)
            }
            assertEquals(1, heard.words.size, heard.words.toString())
        }
    }

    @Test
    fun itsNextCardIsNotReadFromTheTray() = withDesktopApp { app ->
        runBlocking { app.container.study.prioritise(CARD) }
        val heard = Heard()
        val services = object : AppServices by app.container {
            override val speaker = heard
        }
        var shown by mutableStateOf(true)
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { StoppedInTray(shown) { AppScreens(services, launch = Launch.Study, onLaunchHandled = {}) } }
            waitUntil("the first card is read", 30_000) { heard.words.isNotEmpty() }
            shown = false
            waitForIdle()
            runBlocking { app.container.study.mark(CARD, Flag.Mastered, app.container.settings.current()) }
            repeat(20) {
                waitForIdle()
                Thread.sleep(100)
            }
            assertEquals(1, heard.words.size, heard.words.toString())
            shown = true
            waitUntil("the next card is read once the window is back", 30_000) { heard.words.size == 2 }
        }
    }

    private companion object {
        const val CARD = "lx-chien-noun"
    }
}
