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

import app.ouilearn.data.Settings
import app.ouilearn.ui.platform.SpeechEnd
import java.io.File
import java.nio.file.Files
import java.util.Collections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue

/** The speech commands, played by shell scripts that stand in for them. */
class DesktopSpeakerTest {
    private fun script(text: String): File {
        assumeTrue(File("/bin/sh").canExecute())
        return Files.createTempFile("voice", ".sh").toFile().apply {
            writeText("#!/bin/sh\n$text\n")
            setExecutable(true)
            deleteOnExit()
        }
    }

    private fun waitFor(what: () -> Boolean) {
        val end = System.nanoTime() + 30_000_000_000L
        while (!what() && System.nanoTime() < end) Thread.sleep(10)
        assertTrue(what())
    }

    /** Speech Dispatcher's cancel goes for whatever is being read when it arrives. */
    @Test
    fun aWordTappedWhileAnotherIsReadIsNotSilencedByItsCancel() {
        val log = Files.createTempFile("voice", ".log").toFile().apply { deleteOnExit() }
        val voice = script(
            """
            if [ "${'$'}1" = --cancel ]; then sleep 0.3; echo cancel >> "$log"; exit; fi
            read -r text
            echo "${'$'}text" >> "$log"
            exec sleep 60
            """.trimIndent(),
        )
        val speaker = DesktopSpeaker({ SpeechEngine.SpeechDispatcher(voice.path) })
        try {
            speaker.speak("chat", Settings())
            waitFor { log.readLines() == listOf("chat") }
            speaker.speak("chien", Settings())
            waitFor { log.readLines().size == 3 }
            assertEquals(listOf("chat", "cancel", "chien"), log.readLines())
            // The command can write its line before the app has marked the word.
            waitFor { speaker.speaking.value == "chien" }
        } finally {
            speaker.stop()
        }
    }

    @Test
    fun theSameWordTappedAgainStopsAndACommandThatFailsEndsTheReading() {
        // Made here: the speaker asks for its voice on another thread, where a computer without /bin/sh can't skip the test.
        val voice = SpeechEngine.ESpeak(script("cat > /dev/null; exec sleep 60").path)
        val speaker = DesktopSpeaker({ voice })
        speaker.speak("chat", Settings())
        // Even before the command has started.
        speaker.speak("chat", Settings())
        Thread.sleep(200)
        assertNull(speaker.speaking.value)

        val failing = DesktopSpeaker({ SpeechEngine.ESpeak(script("exit 3").path) })
        assertEquals(SpeechEnd.NoVoice, runBlocking { failing.read(listOf("mot ".repeat(50_000)), Settings()) {} })
        assertNull(failing.speaking.value)
    }

    @Test
    fun aTextIsReadOnePartAfterTheOtherUntilAWordIsTapped() = runBlocking {
        val log = Files.createTempFile("voice", ".log").toFile().apply { deleteOnExit() }
        val speaker = DesktopSpeaker({ SpeechEngine.ESpeak(script("cat >> \"$log\"; echo >> \"$log\"").path) })
        val started = mutableListOf<Int>()
        assertEquals(SpeechEnd.Finished, speaker.read(listOf("un (deux)", "trois"), Settings()) { started += it })
        assertEquals(listOf(0, 1), started)
        // As written: a story keeps what stands in brackets.
        assertEquals(listOf("un (deux)", "trois"), log.readLines())

        val slow = DesktopSpeaker({ SpeechEngine.ESpeak(script("cat > /dev/null; exec sleep 60").path) })
        val end = async(Dispatchers.Default) { slow.read(listOf("un", "deux"), Settings()) {} }
        waitFor { slow.speaking.value == "un" }
        slow.speak("chat", Settings())
        assertEquals(SpeechEnd.Stopped, withTimeout(30_000) { end.await() })
        waitFor { slow.speaking.value == "chat" }

        val left = async(Dispatchers.Default) { slow.read(listOf("un", "deux"), Settings()) {} }
        waitFor { slow.speaking.value == "un" }
        left.cancelAndJoin()
        assertNull(slow.speaking.value)
    }

    @Test
    fun aComputerWithoutAFrenchVoiceSaysSo() = runBlocking {
        suspend fun end(engine: SpeechEngine?) = DesktopSpeaker({ engine }).read(listOf("un"), Settings()) {}
        assertEquals(SpeechEnd.NoVoice, end(null))
        assertEquals(SpeechEnd.NoVoice, end(SpeechEngine.Say(france = null, canada = null)))
        // What the Windows command says once it has looked.
        assertEquals(SpeechEnd.NoVoice, end(SpeechEngine.ESpeak(script("exit 3").path)))
        assertEquals(SpeechEnd.Failed, end(SpeechEngine.ESpeak(script("exit 1").path)))
        assertEquals(SpeechEnd.Failed, end(SpeechEngine.ESpeak("/nowhere/espeak-ng")))
    }

    /** The page says so, as nothing else shows that a tap on a word came to nothing. */
    @Test
    fun aWordThatStaysUnreadSaysWhy() = runBlocking {
        val log = Files.createTempFile("voice", ".log").toFile().apply { deleteOnExit() }
        suspend fun why(engine: SpeechEngine?): SpeechEnd {
            val speaker = DesktopSpeaker({ engine })
            val heard = async(Dispatchers.Unconfined) { speaker.unread.first() }
            speaker.speak("chat", Settings())
            return withTimeout(30_000) { heard.await() }.also { assertNull(speaker.speaking.value) }
        }
        assertEquals(SpeechEnd.NoVoice, why(null))
        assertEquals(SpeechEnd.NoVoice, why(SpeechEngine.Say(france = null, canada = null)))
        assertEquals(SpeechEnd.NoVoice, why(SpeechEngine.ESpeak(script("exit 3").path)))
        assertEquals(SpeechEnd.Failed, why(SpeechEngine.ESpeak(script("exit 1").path)))
        assertEquals(SpeechEnd.Failed, why(SpeechEngine.ESpeak("/nowhere/espeak-ng")))

        // One that is read, or stopped, has nothing to say.
        val speaker = DesktopSpeaker({ SpeechEngine.ESpeak(script("cat >> \"$log\"; echo >> \"$log\"; exec sleep 0.2").path) })
        val told = mutableListOf<SpeechEnd>()
        val listening = launch(Dispatchers.Unconfined) { speaker.unread.collect { told += it } }
        speaker.speak("chat", Settings())
        waitFor { speaker.speaking.value == "chat" }
        waitFor { speaker.speaking.value == null }
        speaker.speak("chien", Settings())
        waitFor { speaker.speaking.value == "chien" }
        speaker.stop()
        Thread.sleep(300)
        listening.cancel()
        assertEquals(emptyList(), told)
    }

    /** Speech Dispatcher is there and its server isn't. */
    @Test
    fun eSpeakReadsWhereSpeechDispatcherCannot() = runBlocking {
        val log = Files.createTempFile("voice", ".log").toFile().apply { deleteOnExit() }
        val espeak = SpeechEngine.ESpeak(script("cat >> \"$log\"; echo >> \"$log\"").path)
        val dispatcher = script("echo tried >> \"$log\"; exit 1").path
        val speaker = DesktopSpeaker({ SpeechEngine.SpeechDispatcher(dispatcher, espeak) })
        assertEquals(SpeechEnd.Finished, speaker.read(listOf("un", "deux"), Settings()) {})
        assertEquals(listOf("tried", "un", "deux"), log.readLines())
        val alone = DesktopSpeaker({ SpeechEngine.SpeechDispatcher(dispatcher) })
        assertEquals(SpeechEnd.Failed, alone.read(listOf("un"), Settings()) {})
    }

    /** eSpeak NG also plays where there is no PulseAudio, and Siwis is back as soon as there is sound for it. */
    @Test
    fun missingSoundReplacesSiwisForOneTextOnly() = runBlocking {
        val log = Files.createTempFile("voice", ".log").toFile().apply { deleteOnExit() }
        val espeak = SpeechEngine.ESpeak(script("echo eSpeak >> \"$log\"").path)
        // A Speech Dispatcher that doesn't start in between doesn't make the change last either.
        val computers = SpeechEngine.SpeechDispatcher(script("exit 1").path, espeak)
        val silent = DesktopSpeaker({ SpeechEngine.Siwis(script("echo Siwis >> \"$log\"; exit 4").path, computers) })
        assertEquals(SpeechEnd.Finished, silent.read(listOf("un", "deux"), Settings()) {})
        assertEquals(listOf("Siwis", "eSpeak", "Siwis", "eSpeak"), log.readLines())
        log.writeText("")
        val broken = DesktopSpeaker({ SpeechEngine.Siwis(script("echo Siwis >> \"$log\"; exit 1").path, espeak) })
        assertEquals(SpeechEnd.Finished, broken.read(listOf("un", "deux"), Settings()) {})
        assertEquals(listOf("Siwis", "eSpeak", "eSpeak"), log.readLines())
        // Windows can refuse to start Siwis' program.
        log.writeText("")
        val refused = DesktopSpeaker({ SpeechEngine.Siwis("/no/such/voice", espeak) })
        assertEquals(SpeechEnd.Finished, refused.read(listOf("un", "deux"), Settings()) {})
        assertEquals(listOf("eSpeak", "eSpeak"), log.readLines())
        val alone = DesktopSpeaker({ SpeechEngine.Siwis(script("exit 4").path) })
        assertEquals(SpeechEnd.Failed, alone.read(listOf("un"), Settings()) {})
    }

    /** Stopping the program doesn't silence Speech Dispatcher, which reads on until it is told. */
    @Test
    fun aVoiceThatStandsInIsSilencedToo() = runBlocking {
        val log = Files.createTempFile("voice", ".log").toFile().apply { deleteOnExit() }
        val dispatcher = SpeechEngine.SpeechDispatcher(script("echo \"${'$'}1\" >> \"$log\"; [ \"${'$'}1\" = --cancel ] || exec sleep 20").path)
        val speaker = DesktopSpeaker({ SpeechEngine.Siwis(script("exit 4").path, dispatcher) })
        speaker.say("un", Settings())
        withTimeout(10_000) { while ("--pipe-mode" !in log.readText()) delay(20) }
        speaker.stop()
        withTimeout(10_000) { while ("--cancel" !in log.readText()) delay(20) }
    }

    @Test
    fun theVoiceChosenInSettingsReadsFromTheNextWordOn() = runBlocking {
        val log = Files.createTempFile("voice", ".log").toFile().apply { deleteOnExit() }
        val siwis = SpeechEngine.Siwis(script("echo Siwis >> \"$log\"").path)
        var computers = SpeechEngine.ESpeak(script("echo computer >> \"$log\"").path, siwis)
        val speaker = DesktopSpeaker({ if (it) computers else siwis })
        suspend fun read(computerVoice: Boolean) =
            assertEquals(SpeechEnd.Finished, speaker.read(listOf("un"), Settings(computerVoice = computerVoice)) {})
        for (choice in listOf(false, true, false)) read(choice)
        // One that fails gives way to Siwis.
        computers = SpeechEngine.ESpeak(script("exit 1").path, siwis)
        read(true)
        assertEquals(listOf("Siwis", "computer", "Siwis", "Siwis"), log.readLines())

        assertTrue(speaker.offersComputerVoice())
        for (only in listOf(siwis, SpeechEngine.ESpeak("espeak-ng"), SpeechEngine.WindowsSpeech(), null)) {
            assertFalse(DesktopSpeaker({ only }).offersComputerVoice(), "$only")
        }
    }

    /** The learner adds a voice as the page says, comes back, and tries again. */
    @Test
    fun aVoiceAddedWhileTheAppRunsIsFound() = runBlocking {
        val voice = SpeechEngine.ESpeak(script("cat > /dev/null").path)
        for (before in listOf(null, SpeechEngine.Say(france = null, canada = null))) {
            var installed: SpeechEngine? = before
            var looks = 0
            val speaker = DesktopSpeaker({ installed.also { looks++ } })
            assertEquals(SpeechEnd.NoVoice, speaker.read(listOf("un"), Settings()) {})
            installed = voice
            assertEquals(SpeechEnd.Finished, speaker.read(listOf("un", "deux"), Settings()) {})
            // Once found, it isn't looked for with every word.
            assertEquals(2, looks)
        }
    }

    /** Stopped while the app still reads what the speech command prints. */
    @Test
    fun stoppingSpeechMidwayThrowsNothing() {
        // A stand-in for eSpeak NG that keeps talking until it is stopped.
        val voice = script("exec yes parle")
        val thrown = Collections.synchronizedList(mutableListOf<Throwable>())
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> thrown += e }
        try {
            val speaker = DesktopSpeaker({ SpeechEngine.ESpeak(voice.path) })
            repeat(200) {
                speaker.speak("bonjour $it", Settings())
                Thread.sleep(5)
            }
            speaker.stop()
            Thread.sleep(500)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
        assertEquals(emptyList(), thrown.map { it.toString() })
    }
}
