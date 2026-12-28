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

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class CurrentZoneTest {
    private val saved: TimeZone = TimeZone.getDefault()

    @After
    fun restore() = TimeZone.setDefault(saved)

    /** Every name a computer can give Java, short ones such as EST and PST and plain offsets included. */
    @Test
    fun theStudyDayStartsInEveryTimeZoneJavaTakes() {
        val summer = Instant.parse("2026-07-15T12:00:00Z")
        val winter = Instant.parse("2026-01-15T12:00:00Z")
        for (id in TimeZone.getAvailableIDs().toList() + listOf("GMT+05:30", "GMT-03:00")) {
            TimeZone.setDefault(TimeZone.getTimeZone(id))
            for (time in listOf(summer, winter)) {
                val midnight = time.atZone(ZoneId.systemDefault()).truncatedTo(ChronoUnit.DAYS).toInstant()
                assertEquals(id, midnight.toEpochMilli(), StudyDay(dayStartHour = 0).start(time.toEpochMilli()))
            }
        }
    }
}
