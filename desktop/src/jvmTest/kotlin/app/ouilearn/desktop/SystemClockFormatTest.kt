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
import kotlin.test.assertNull

class SystemClockFormatTest {
    @Test
    fun windowsReadsTheShortTimeFormat() {
        val reply = { format: String -> "\r\nHKEY_CURRENT_USER\\Control Panel\\International\r\n    sShortTime    REG_SZ    $format\r\n\r\n" }
        assertEquals(true, SystemClockFormat.windows(reply("HH:mm")))
        assertEquals(false, SystemClockFormat.windows(reply("h:mm tt")))
        // A literal in quotes is text, not the hour.
        assertEquals(true, SystemClockFormat.windows(reply("HH 'h' mm")))
        assertNull(SystemClockFormat.windows(null))
        assertNull(SystemClockFormat.windows("ERROR: The system was unable to find the specified registry key or value."))
    }

    @Test
    fun macReadsTheTwentyFourHourSwitch() {
        assertEquals(true, SystemClockFormat.mac("1\n", null))
        assertEquals(false, SystemClockFormat.mac("0\n", "1\n"))
        // Neither set: the clock goes by the region.
        assertNull(SystemClockFormat.mac(null, null))
    }

    @Test
    fun gnomeReadsTheClockFormat() {
        assertEquals(true, SystemClockFormat.gnome("'24h'\n"))
        assertEquals(false, SystemClockFormat.gnome("'12h'\n"))
        assertNull(SystemClockFormat.gnome(null))
    }

    @Test
    fun eachSystemIsAskedInItsOwnWay() {
        val asked = mutableListOf<List<String>>()
        val run = { command: List<String> -> asked += command; null }
        val portal = { _: String, _: String -> error("Only the Flatpak asks the portal") }
        SystemClockFormat.read(null, "Windows 11", "", false, run, portal)
        SystemClockFormat.read(null, "Mac OS X", "", false, run, portal)
        SystemClockFormat.read(null, "Linux", "ubuntu:GNOME", false, run, portal)
        // KDE's clock follows the region, and GNOME's setting there would only be its default.
        assertNull(SystemClockFormat.read(null, "Linux", "KDE", false, run, portal))
        assertEquals(listOf(windowsProgram("reg.exe"), "defaults", "defaults", "gsettings"), asked.map { it.first() })
        assertEquals(true, SystemClockFormat.read(null, "Linux", "GNOME", false, { "'24h'" }, portal))
    }

    @Test
    fun theFlatpakAsksThePortalNotItsOwnSettings() {
        // gsettings in the sandbox would give the schema's default, 24 hours.
        val run = { _: List<String> -> "'24h'" }
        assertEquals(false, SystemClockFormat.read(null, "Linux", "GNOME", true, run) { namespace, key ->
            assertEquals("org.gnome.desktop.interface" to "clock-format", namespace to key)
            "12h"
        })
        assertNull(SystemClockFormat.read(true, "Linux", "GNOME", true, run) { _, _ -> null })
        assertNull(SystemClockFormat.read(true, "Linux", "KDE", true, run) { _, _ -> "12h" })
    }

    @Test
    fun aQuestionThatGoesUnansweredKeepsTheLastAnswer() {
        val slow = { _: List<String> -> throw IOException("reg didn't answer in time") }
        assertEquals(true, SystemClockFormat.read(true, "Windows 11", "", false, slow) { _, _ -> null })
        assertEquals(false, SystemClockFormat.read(false, "Mac OS X", "", false, slow) { _, _ -> null })
        assertEquals(true, SystemClockFormat.read(true, "Linux", "GNOME", true, slow) { _, _ -> throw IOException("no bus") })
        // A switch that isn't set is an answer: the region decides again.
        assertNull(SystemClockFormat.read(true, "Windows 11", "", false, { null }) { _, _ -> null })
    }
}
