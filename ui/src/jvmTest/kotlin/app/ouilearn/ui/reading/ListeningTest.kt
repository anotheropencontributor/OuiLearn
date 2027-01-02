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
import app.ouilearn.core.reading.HeardPlace
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.ui.platform.Said
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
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
    private val time = TestTimeSource()
    private val listening = Listening(voice, settings, scope, time)
    private val text = listOf("un", "deux", "trois")

    /** A voice that reads a paragraph until the test says how it ended. */
    private class Voice : Speaker {
        override val speaking = MutableStateFlow<String?>(null)
        /** The speed of each reading that began, oldest first. */
        val speeds = MutableStateFlow(emptyList<Float>())
        override val lastSaid = MutableStateFlow<Said?>(null)
        private var end = CompletableDeferred<SpeechEnd>()

        override fun say(text: String, settings: Settings) = Unit

        override fun stop() = Unit

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit): SpeechEnd {
            speeds.value += settings.speechRate
            texts.forEachIndexed { i, text ->
                end = CompletableDeferred()
                onStart(i)
                lastSaid.value = null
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
    fun aLineOfStarsIsPassedOver() = runBlocking {
        listening.start(listOf("un", "* * *", "trois"), from = 0)
        voice.says("un")
        voice.ends()
        voice.says("trois")
        assertEquals(2, listening.state.value?.at)
        // Asked for by itself, there is nothing to hear.
        listening.start(listOf("un", "* * *", "trois"), from = 1, single = true)
        val _ = shows { it?.at == 1 && !it.playing && !it.quiet }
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
    fun aSingleParagraphPausesAtItsEndAndPlayReadsAllTheRest() = runBlocking {
        val finished = async { listening.finished.first() }
        listening.start(text, from = 0, single = true)
        voice.says("un")
        listening.pause()
        shows { it?.playing == false }
        // Paused in the middle, it is still the only one.
        listening.play()
        voice.begins(2)
        voice.says("un")
        voice.ends()
        shows { it == ListeningUi(0, playing = false, char = 2, single = true) }
        listening.play()
        voice.says("deux")
        voice.ends()
        voice.says("trois")
        voice.ends()
        withTimeout(30_000) { finished.await() }
        assertNull(listening.state.value)
    }

    @Test
    fun theLastParagraphByItselfIsNotTheEndOfTheText() = runBlocking {
        listening.start(text, from = 2, single = true)
        voice.says("trois")
        voice.ends()
        val end = ListeningUi(2, playing = false, char = 5, single = true)
        shows { it == end }
        listening.play()
        voice.begins(2)
        voice.says("trois")
        voice.ends()
        shows { it == end }
        // Going elsewhere after it reads on from there as usual.
        listening.moveTo(0)
        assertEquals(ListeningUi(0, playing = false), listening.state.value)
    }

    /** Three sentences, which begin at 0, 21, and 42. */
    private val long = "Il pleut sur Québec. Le chat dort au lit. Nous mangeons une tarte."

    /** A voice that says which word it is at, as on a phone. */
    @Test
    fun aNewSpeedGoesOnFromTheSentenceBeingReadAndIsKept() = runBlocking {
        listening.start(listOf(long, "deux"), from = 0)
        voice.begins(1)
        voice.says(long)
        voice.lastSaid.value = Said(long, 30)
        assertEquals(HeardPlace(0, 30), listening.place())
        listening.followSpeed()
        assertEquals(1, voice.speeds.value.size, "the speed it has")
        listening.setSpeed(0.8f)
        voice.begins(2)
        voice.says(long.drop(21))
        assertEquals(HeardPlace(0, 21), listening.place())
        voice.lastSaid.value = Said(long.drop(21), 24)
        assertEquals(HeardPlace(0, 45), listening.place())
        listening.pause()
        assertEquals(ListeningUi(0, playing = false, char = 42), listening.state.value)
        listening.setSpeed(1.2f)
        withTimeout(30_000) { settings.settings.first { it.textRate == 1.2f } }
        assertEquals(2, voice.speeds.value.size, "paused, it stays so")
        listening.play()
        voice.says(long.drop(42))
        voice.ends()
        voice.says("deux")
        assertEquals(ListeningUi(1, playing = true), listening.state.value)
        listening.close()
        assertEquals(listOf(0.6f, 0.8f, 1.2f), voice.speeds.value, "a beginner's first speed, then theirs")
        assertEquals(1f, settings.current().speechRate)
    }

    /** Beside a text on a wide window, the speed can also be set from the page's (i). */
    @Test
    fun aSpeedSetElsewhereIsTakenFromTheSentenceBeingRead() = runBlocking {
        listening.start(listOf(long), from = 0)
        voice.says(long)
        voice.lastSaid.value = Said(long, 30)
        listening.place()
        voice.lastSaid.value = null
        settings.update { it.copy(textRate = 1.4f) }
        listening.followSpeed()
        voice.says(long.drop(21))
        assertEquals(listOf(0.6f, 1.4f), voice.speeds.value)
        listening.pause()
        settings.update { it.copy(textRate = 1f) }
        listening.followSpeed()
        assertEquals(ListeningUi(0, playing = false, char = 21), listening.state.value)
    }

    /** One that says nothing, as on a computer: the bar goes by the time, and a pause leaves room for a wrong guess. */
    @Test
    fun withoutWordsThePlaceIsWorkedOutFromTheTime() = runBlocking {
        settings.update { it.copy(textRate = 1f) }
        listening.start(listOf(long, long), from = 0)
        voice.says(long)
        assertEquals(HeardPlace(0), listening.place())
        time += 2.seconds
        assertEquals(HeardPlace(0, 32), listening.place())
        time += 60.seconds
        assertEquals(HeardPlace(0, long.length), listening.place(), "it waits at the end")
        time += (-60).seconds
        listening.pause()
        assertEquals(ListeningUi(0, playing = false), listening.state.value, "not sure to be past the first")
        listening.play()
        voice.begins(2)
        withTimeout(30_000) { voice.speaking.first { it == long } }
        time += 8.seconds
        voice.ends()
        shows { it?.at == 1 }
        time += 2.seconds
        assertTrue(listening.place().char in 20..27, "it has learned that this voice is slower: ${listening.place()}")
    }

    @Test
    fun aPlaceOnTheBarIsReadFromThereToTheEnd() = runBlocking {
        listening.start(listOf("un", long), from = 0)
        voice.says("un")
        listening.moveTo(HeardPlace(1, 21))
        voice.says(long.drop(21))
        assertEquals(ListeningUi(1, playing = true, char = 21), listening.state.value)
        listening.pause()
        listening.moveTo(HeardPlace(0))
        assertEquals(ListeningUi(0, playing = false), listening.state.value)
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
        assertEquals("Québec est une ville. Elle a 400 ans.", Speaker.paragraph("Québec est une ville[1]. Elle a 400 ans[2][13]."))
        assertEquals("", Speaker.paragraph("—  * * *"))
        assertEquals("Un café (ou un thé) au +33 6, puis on verra…", Speaker.paragraph("[…] Un café (ou un thé) au +33 6, puis on verra…"))
    }
}
