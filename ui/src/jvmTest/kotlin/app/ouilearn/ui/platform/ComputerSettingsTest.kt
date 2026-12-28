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
import app.ouilearn.ui.res.voice_steps_flatpak
import app.ouilearn.ui.res.voice_steps_linux
import app.ouilearn.ui.res.voice_steps_linux_command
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

    private fun on(os: String, vararg programs: String) = ComputerSettings(os, { it in programs }, flatpak = false) { opened += it.toString() }

    @Test
    fun windowsAndMacOpenTheirOwnSettings() {
        for ((os, steps) in listOf("Windows 11" to Res.string.voice_steps_windows, "Mac OS X" to Res.string.voice_steps_mac)) {
            val computer = on(os)
            assertTrue(computer.hasSpeechSettings && computer.openSpeechSettings())
            assertEquals(steps, computer.voiceSteps)
        }
        assertEquals(listOf("ms-settings:speech", "x-apple.systempreferences:com.apple.preference.universalaccess?SpokenContent"), opened)
        assertFalse(ComputerSettings("Windows 11", { false }) { throw IOException() }.openSpeechSettings())
    }

    @Test
    fun linuxNamesTheCommandOfItsPackages() {
        for ((program, command) in listOf(
            "apt" to "sudo apt install espeak-ng",
            "dnf" to "sudo dnf install espeak-ng",
            "zypper" to "sudo zypper install espeak-ng",
            "pacman" to "sudo pacman -S espeak-ng",
        )) {
            val computer = on("Linux", program, "spd-say")
            assertEquals(Res.string.voice_steps_linux_command, computer.voiceSteps)
            assertEquals(command, computer.voiceCommand)
        }
        // Pied's voice is reached through spd-say, which Fedora has in a package of its own.
        assertEquals("sudo apt install espeak-ng speech-dispatcher", on("Linux", "apt").voiceCommand)
        assertEquals("sudo dnf install espeak-ng speech-dispatcher-utils", on("Linux", "dnf").voiceCommand)
        assertFalse(on("Linux", "apt").openSpeechSettings())
        assertEquals(emptyList(), opened)
    }

    /** Fedora's systems that are replaced whole have dnf too, which installs nothing there. */
    @Test
    fun otherLinuxesGetNoCommand() {
        for (computer in listOf(on("Linux"), on("Linux", "dnf", "rpm-ostree"))) assertEquals(Res.string.voice_steps_linux, computer.voiceSteps)
        // The Flatpak can't reach the programs of the computer.
        assertEquals(Res.string.voice_steps_flatpak, ComputerSettings("Linux", { true }, flatpak = true) {}.voiceSteps)
    }
}
