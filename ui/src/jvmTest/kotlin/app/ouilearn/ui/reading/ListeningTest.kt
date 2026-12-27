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

package app.ouilearn.ui.reading

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class ListeningTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private val folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
    private val settings = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
    private val voice = Voice()
    private val listening = Listening(voice, settings, scope)
    private val text = listOf("un", "deux", "trois")

    /** A voice that reads a paragraph until the test says how it ended. */
    private class Voice : Speaker {
        override val speaking = MutableStateFlow<String?>(null)
        /** The speed of each reading that began, oldest first. */
        val speeds = MutableStateFlow(emptyList<Float>())
        private var end = CompletableDeferred<SpeechEnd>()

        override fun say(text: String, settings: Settings) = Unit

        override fun stop() = Unit

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit): SpeechEnd {
            speeds.value += settings.speechRate
            texts.forEachIndexed { i, text ->
                end = CompletableDeferred()
                onStart(i)
                speaking.value = text
                try {
                    val how = end.await()
                    if (how != SpeechEnd.Finished) return how
                } finally {
                    speaking.value = null
                }
            }
            return SpeechEnd.Finished
        }

        /** Waits for reading number [count] to begin. The one before it can have been saying the same words. */
        suspend fun begins(count: Int) = withTimeout(30_000) { speeds.first { it.size == count } }

        suspend fun says(text: String) = withTimeout(30_000) { speaking.first { it == text } }

        fun ends(how: SpeechEnd = SpeechEnd.Finished) = end.complete(how)
    }

    @AfterTest
    fun tearDown() = scope.cancel()

    private suspend fun shows(wanted: (ListeningUi?) -> Boolean) = withTimeout(30_000) { listening.state.first(wanted) }

    @Test
    fun aTextIsReadToItsEndOneParagraphAfterTheOther() = runBlocking {
        val finished = async { listening.finished.first() }
        listening.start(text, from = 1)
        voice.says("deux")
        assertEquals(ListeningUi(1, playing = true), listening.state.value)
        voice.ends()
        voice.says("trois")
        assertEquals(2, listening.state.value?.at)
        voice.ends()
        withTimeout(30_000) { finished.await() }
        assertNull(listening.state.value)
    }

    @Test
    fun aPauseGoesOnFromTheSameParagraph() = runBlocking {
        listening.start(text, from = 0)
        voice.says("un")
        voice.ends()
        voice.says("deux")
        listening.pause()
        withTimeout(30_000) { voice.speaking.first { it == null } }
        assertEquals(ListeningUi(1, playing = false), listening.state.value)
        // Going forward while paused stays paused.
        listening.moveTo(2)
        assertEquals(ListeningUi(2, playing = false), listening.state.value)
        listening.play()
        voice.says("trois")
        listening.moveTo(0)
        voice.says("un")
        assertEquals(ListeningUi(0, playing = true), listening.state.value)
    }

    @Test
    fun slowIsSlowerThanTheLearnersOwnSpeedAndNeverBelowTheSlowest() = runBlocking {
        listening.start(text, from = 0)
        voice.says("un")
        listening.setSlow(true)
        shows { it?.slow == true }
        voice.begins(2)
        settings.update { it.copy(speechRate = 0.6f) }
        listening.play(1)
        voice.says("deux")
        assertEquals(listOf(1f, 0.7f, 0.5f), voice.speeds.value)
        // Closed and opened again on the same visit, it is still slow.
        listening.close()
        listening.start(text, from = 0)
        shows { it?.slow == true && it.at == 0 }
        Unit
    }

    @Test
    fun theMarkOfAPassageLeftOutIsNotRead() = runBlocking {
        listening.start(listOf("[…] Un écho. […] Notre rire (le nôtre)…", "« […] il n’y a rien […]. »"), from = 0)
        voice.says("Un écho. Notre rire (le nôtre)…")
        voice.ends()
        voice.says("« il n’y a rien. »")
        Unit
    }

    @Test
    fun anotherSoundPausesIt() = runBlocking {
        listening.start(text, from = 0)
        voice.says("un")
        voice.ends(SpeechEnd.Stopped)
        shows { it == ListeningUi(0, playing = false) }
        Unit
    }

    @Test
    fun aDeviceThatKeepsItsSoundIsExplained() = runBlocking {
        listening.start(text, from = 0)
        voice.says("un")
        voice.ends(SpeechEnd.Busy)
        shows { it == ListeningUi(0, playing = false, busy = true) }
        listening.play()
        shows { it?.busy == false }
        Unit
    }

    @Test
    fun withoutAVoiceItSaysSo() = runBlocking {
        listening.start(text, from = 0)
        voice.says("un")
        voice.ends(SpeechEnd.NoVoice)
        shows { it?.quiet == true }

        // One that fails at the first word is no voice either; later on, it is only a pause.
        listening.play()
        voice.says("un")
        voice.ends(SpeechEnd.Failed)
        shows { it?.quiet == true }
        listening.play()
        voice.says("un")
        voice.ends()
        voice.says("deux")
        voice.ends(SpeechEnd.Failed)
        shows { it == ListeningUi(1, playing = false) }
        // Pressing Next doesn't forget that it could read.
        listening.play(2)
        voice.says("trois")
        voice.ends(SpeechEnd.Failed)
        shows { it == ListeningUi(2, playing = false) }
        listening.close()
        listening.start(text, from = 0)
        voice.says("un")
        voice.ends(SpeechEnd.Failed)
        shows { it?.quiet == true }
        Unit
    }

    @Test
    fun aParagraphIsReadAsItIsWritten() {
        assertEquals("Un café (ou un thé) au +33 6, puis on verra…", Speaker.paragraph("[…] Un café (ou un thé) au +33 6, puis on verra…"))
    }
}
