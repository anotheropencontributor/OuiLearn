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

package app.ouilearn.data

import java.io.File
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** When Today says how long the app hasn't been updated, and what a wrong clock does to it. */
class UpdateReminderTest {
    private val file = File(tempDir(), "update_reminder.json")

    /** Opened from its file each time, as after a restart. */
    private fun reminder(version: String = "2.3.0") = UpdateReminder(FileKeyValueStore(file.path), version)

    private fun due(day: String, version: String = "2.3.0") = reminder(version).due(LocalDate.parse(day))

    private fun say(day: String) = reminder().said(LocalDate.parse(day))

    @Test
    fun itComesAfterAMonthAndThenOnceAMonth() {
        assertNull(due("2027-01-15"))
        assertNull(due("2027-02-14"))
        assertEquals(1, due("2027-02-15"))
        assertEquals("until it is said", 1, due("2027-02-20"))
        say("2027-02-20")
        assertNull(due("2027-02-20"))
        assertNull(due("2027-03-19"))
        assertEquals(2, due("2027-03-20"))
        say("2027-03-20")
        assertEquals("after a long time away", 14, due("2028-03-30"))
    }

    @Test
    fun itIsLateAMonthAfterItWasDue() {
        fun late(day: String) = reminder().isLate(LocalDate.parse(day))
        assertNull(due("2027-01-15"))
        assertFalse(late("2027-03-14"))
        assertTrue(late("2027-03-15"))
        say("2027-03-15")
        assertFalse(late("2027-05-14"))
        assertTrue(late("2027-05-15"))
    }

    @Test
    fun anUpdateStartsTheCountAgain() {
        assertNull(due("2027-01-15"))
        assertEquals(3, due("2027-04-20"))
        say("2027-04-20")
        assertNull(due("2027-05-30", version = "2.4.0"))
        assertNull(due("2027-06-29", version = "2.4.0"))
        assertEquals(1, due("2027-06-30", version = "2.4.0"))
    }

    @Test
    fun aClockSetTooEarlyCountsForNothing() {
        assertNull(due("1970-01-01"))
        assertNull("nothing was noted then", due("2027-01-15"))
        assertEquals(1, due("2027-02-15"))
        assertNull(due("2020-01-01"))
        assertEquals("and nothing was lost", 1, due("2027-02-15"))
    }

    @Test
    fun aVersionFirstOpenedWithTheClockAheadCountsFromTheRightDay() {
        assertNull(due("2031-06-01"))
        assertNull(due("2027-01-15"))
        assertEquals(1, due("2027-02-15"))
    }

    @Test
    fun saidWithTheClockAheadItWaitsAMonth() {
        assertNull(due("2027-01-15"))
        say("2031-06-01")
        assertNull(due("2027-03-01"))
        assertNull(due("2027-03-31"))
        assertEquals(2, due("2027-04-01"))
    }

    @Test
    fun aDamagedDayStartsTheCountAgain() {
        assertNull(due("2027-01-15"))
        FileKeyValueStore(file.path).edit { putString(UpdateReminder.KEY_SINCE, "yesterday") }
        assertNull(due("2027-04-15"))
        assertEquals(1, due("2027-05-15"))
    }
}
