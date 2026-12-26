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

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SystemMotionTest {
    private val noPortal = { _: String, _: String -> error("Only the Flatpak asks the portal") }

    @Test
    fun windowsReadsTheSwitchForAnimationsInWindows() {
        val reply = { mask: String -> "\r\nHKEY_CURRENT_USER\\Control Panel\\Desktop\r\n    UserPreferencesMask    REG_BINARY    $mask\r\n\r\n" }
        assertTrue(SystemMotion.windows(reply("9E1E078012000000")))
        assertFalse(SystemMotion.windows(reply("9012038010000000")))
        // Nothing to go by leaves them on.
        assertTrue(SystemMotion.windows(null))
        assertTrue(SystemMotion.windows(reply("9E1E")))
    }

    @Test
    fun aMacAndGnomeSayItInWords() {
        fun mac(answer: String?) = SystemMotion.read(true, "Mac OS X", "", false, { answer }, noPortal)
        assertFalse(mac("1\n"))
        assertTrue(mac("0\n"))
        assertTrue(mac(null))
        fun gnome(answer: String?) = SystemMotion.read(true, "Linux", "ubuntu:GNOME", false, { answer }, noPortal)
        assertFalse(gnome("false\n"))
        assertTrue(gnome("true\n"))
        assertFalse(SystemMotion.read(true, "Linux", "GNOME", true, { "true" }) { namespace, key ->
            assertEquals("org.gnome.desktop.interface" to "enable-animations", namespace to key)
            "false"
        })
        assertTrue(SystemMotion.read(true, "Linux", "KDE", false, { "false" }, noPortal))
    }

    @Test
    fun aQuestionThatGoesUnansweredKeepsTheLastAnswer() {
        val slow = { _: List<String> -> throw IOException("reg didn't answer in time") }
        assertFalse(SystemMotion.read(false, "Windows 11", "", false, slow, noPortal))
        assertTrue(SystemMotion.read(true, "Mac OS X", "", false, slow, noPortal))
    }

    @Test
    fun onlyAMacIsAskedForVoiceOver() {
        assertTrue(voiceOverRuns(false, "Mac OS X") { "812\n" })
        assertFalse(voiceOverRuns(true, "Mac OS X") { null })
        assertTrue(voiceOverRuns(true, "Mac OS X") { throw IOException("pgrep didn't answer in time") })
        assertFalse(voiceOverRuns(false, "Windows 11") { error("not asked") })
    }
}
