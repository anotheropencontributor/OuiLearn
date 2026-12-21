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
import org.junit.Assume.assumeTrue

/** Speech stopped while the app still reads what the speech command prints. */
class DesktopSpeakerTest {
    @Test
    fun stoppingSpeechMidwayThrowsNothing() {
        assumeTrue(File("/bin/sh").canExecute())
        // A stand-in for eSpeak NG that keeps talking until it is stopped.
        val voice = Files.createTempFile("voice", ".sh").toFile().apply {
            writeText("#!/bin/sh\nexec yes parle\n")
            setExecutable(true)
            deleteOnExit()
        }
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
