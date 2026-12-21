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
import java.io.File
import java.nio.file.Files
import java.util.Collections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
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
        val end = System.nanoTime() + 5_000_000_000L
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
            for text; do :; done
            echo "${'$'}text" >> "$log"
            exec sleep 5
            """.trimIndent(),
        )
        val speaker = DesktopSpeaker(SpeechEngine.SpeechDispatcher(voice.path))
        try {
            speaker.speak("chat", Settings())
            waitFor { log.readLines() == listOf("chat") }
            speaker.speak("chien", Settings())
            waitFor { log.readLines().size == 3 }
            assertEquals(listOf("chat", "cancel", "chien"), log.readLines())
            assertEquals("chien", speaker.speaking.value)
        } finally {
            speaker.stop()
        }
    }

    @Test
    fun theSameWordTappedAgainStopsAndACommandThatFailsEndsTheReading() {
        val speaker = DesktopSpeaker(SpeechEngine.ESpeak(script("cat > /dev/null; exec sleep 5").path))
        speaker.speak("chat", Settings())
        // Even before the command has started.
        speaker.speak("chat", Settings())
        Thread.sleep(200)
        assertNull(speaker.speaking.value)

        val failing = DesktopSpeaker(SpeechEngine.ESpeak(script("exit 3").path))
        failing.speak("mot ".repeat(50_000), Settings())
        Thread.sleep(500)
        assertNull(failing.speaking.value)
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
            val speaker = DesktopSpeaker(SpeechEngine.ESpeak(voice.path))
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
