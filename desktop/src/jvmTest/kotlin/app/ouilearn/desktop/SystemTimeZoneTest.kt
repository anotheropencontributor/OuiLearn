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

import java.time.ZoneId
import java.util.TimeZone
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.TimeZone as KotlinTimeZone

class SystemTimeZoneTest {
    private val saved: TimeZone = TimeZone.getDefault()
    private val savedProperty: String? = System.getProperty("user.timezone")

    @AfterTest
    fun restore() {
        SystemTimeZone.pinForTest(null)
        if (savedProperty == null) System.clearProperty("user.timezone") else System.setProperty("user.timezone", savedProperty)
        TimeZone.setDefault(saved)
    }

    /** The zone Java would find now, from a fresh start: what a computer moved to [stale] has meanwhile. */
    private fun systemZone(): String {
        System.clearProperty("user.timezone")
        TimeZone.setDefault(null)
        return TimeZone.getDefault().id
    }

    @Test
    fun aRunningAppTakesUpTheSystemsTimeZone() {
        val system = systemZone()
        val stale = if (system == "Pacific/Kiritimati") "Pacific/Pago_Pago" else "Pacific/Kiritimati"
        TimeZone.setDefault(TimeZone.getTimeZone(stale))
        SystemTimeZone.pinForTest(false)
        assertTrue(SystemTimeZone.refresh())
        assertEquals(system, TimeZone.getDefault().id)
        // What the study day and the reminders read.
        assertEquals(ZoneId.of(system), ZoneId.systemDefault())
        assertEquals(system, KotlinTimeZone.currentSystemDefault().id)
        assertFalse(SystemTimeZone.refresh())
    }

    @Test
    fun aTimeZoneGivenAtStartIsKept() {
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
        SystemTimeZone.pinForTest(true)
        assertFalse(SystemTimeZone.refresh())
        // Nor before main has looked, as in the other tests.
        SystemTimeZone.pinForTest(null)
        assertFalse(SystemTimeZone.refresh())
        assertEquals("Pacific/Kiritimati", TimeZone.getDefault().id)
    }

    @Test
    fun startNotesWhetherJavaWasGivenATimeZone() {
        System.setProperty("user.timezone", "Europe/Paris")
        SystemTimeZone.noteStart()
        assertFalse(SystemTimeZone.refresh())
        System.clearProperty("user.timezone")
        SystemTimeZone.noteStart()
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
        assertTrue(SystemTimeZone.refresh())
    }
}
