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

package app.ouilearn.ui.platform

import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.voice_steps_linux
import app.ouilearn.ui.res.voice_steps_mac
import app.ouilearn.ui.res.voice_steps_windows
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where each computer sends a learner without a French voice. */
class ComputerSettingsTest {
    private val opened = mutableListOf<String>()

    private fun on(os: String) = ComputerSettings(os) { opened += it.toString() }

    @Test
    fun windowsAndMacOpenTheirOwnSettings() {
        for ((os, steps) in listOf("Windows 11" to Res.string.voice_steps_windows, "Mac OS X" to Res.string.voice_steps_mac)) {
            val computer = on(os)
            assertTrue(computer.hasSpeechSettings && computer.openSpeechSettings())
            assertEquals(steps, computer.voiceSteps)
        }
        assertEquals(listOf("ms-settings:speech", "x-apple.systempreferences:com.apple.preference.universalaccess?SpokenContent"), opened)
        assertFalse(ComputerSettings("Windows 11") { throw IOException() }.openSpeechSettings())
    }

    /** No page is the same on every Linux. */
    @Test
    fun linuxHasNoPageToOpen() {
        val computer = on("Linux")
        assertFalse(computer.hasSpeechSettings || computer.openSpeechSettings())
        assertEquals(Res.string.voice_steps_linux, computer.voiceSteps)
        assertEquals(emptyList(), opened)
    }
}
