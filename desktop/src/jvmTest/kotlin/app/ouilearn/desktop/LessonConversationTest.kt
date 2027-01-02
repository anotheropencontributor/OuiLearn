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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import app.ouilearn.data.Settings
import app.ouilearn.ui.lessons.LessonScreen
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking

/** A lesson's conversation is read to its end only while nothing else is asked for and its page is there. */
@OptIn(ExperimentalTestApi::class)
class LessonConversationTest : RoundTests() {
    /** Reads until it is told that a text is over, as [end] does. */
    private class Voice : Speaker {
        val read = CopyOnWriteArrayList<String>()
        override val speaking = MutableStateFlow<String?>(null)

        override fun say(text: String, settings: Settings) {
            if (speaking.value == text) return stop()
            read += text
            speaking.value = text
        }

        private var ending: CompletableDeferred<SpeechEnd>? = null

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit): SpeechEnd {
            stop()
            texts.forEachIndexed { i, text ->
                onStart(i)
                val end = CompletableDeferred<SpeechEnd>()
                ending = end
                say(text, settings)
                end.await().let { if (it != SpeechEnd.Finished) return it }
            }
            return SpeechEnd.Finished
        }

        /** Also what a call does, or headphones pulled out. */
        override fun stop() = end(SpeechEnd.Stopped)

        fun end(how: SpeechEnd = SpeechEnd.Finished) {
            speaking.value = null
            ending.also { ending = null }?.complete(how)
        }
    }

    private val voice = Voice()
    private val lesson by lazy { runBlocking { container.content.lessons().lessons.first { it.dialogue.size > 2 } } }
    private val lines by lazy { lesson.dialogue.map { Speaker.speakable(it.fr) } }

    private fun conversation(test: DesktopComposeUiTest.() -> Unit) {
        val services = object : AppServices by container {
            override val speaker = voice
        }
        play({
            CompositionLocalProvider(LocalAppServices provides services) { LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }
        }) {
            scrollPastTheWords(hasText("Play the conversation"))
            press("Play the conversation")
            waitUntil(timeoutMillis = 10_000) { voice.read.size == 1 }
            voice.end()
            waitUntil(timeoutMillis = 10_000) { voice.read.size == 2 }
            assertEquals(lines.take(2), voice.read.toList())
            test()
        }
    }

    /** As long as another line would take to come. */
    private fun DesktopComposeUiTest.waitForAnotherLine() = repeat(10) {
        waitForIdle()
        Thread.sleep(100)
    }

    @Test
    fun itStopsWhenItsPageIsLeft() = conversation {
        leaveAndComeBack()
        assertEquals(null, voice.speaking.value)
        waitForAnotherLine()
        assertEquals(2, voice.read.size, "${voice.read}")
        assertTrue(shows("Play the conversation"))
    }

    @Test
    fun aCallEndsIt() = conversation {
        runOnUiThread { voice.stop() }
        waitForAnotherLine()
        assertEquals(2, voice.read.size, "${voice.read}")
        assertTrue(shows("Play the conversation"))
    }

    @Test
    fun anotherLineIsReadInItsPlace() = conversation {
        onAllNodes(hasContentDescription("Listen") and hasClickAction()).onFirst().performClick()
        waitUntil(timeoutMillis = 10_000) { voice.read.size == 3 }
        val asked = voice.read.last()
        assertNotEquals(lines[1], asked)
        waitForAnotherLine()
        assertEquals(asked, voice.speaking.value)
        voice.end()
        waitForAnotherLine()
        assertEquals(3, voice.read.size, "${voice.read}")
        assertTrue(shows("Play the conversation"))
    }
}
