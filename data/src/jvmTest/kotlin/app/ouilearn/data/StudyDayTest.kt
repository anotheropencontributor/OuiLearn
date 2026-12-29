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

import app.ouilearn.data.db.DayCount
import kotlin.math.roundToInt
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import org.junit.Assert.assertEquals
import org.junit.Test

class StudyDayTest {
    private val zone = TimeZoneContext.System.get("America/Toronto")
    private val day = StudyDay(dayStartHour = 4, zone = zone)

    private fun at(text: String): Long = LocalDateTime.parse(text).toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE).toEpochMilliseconds()

    @Test
    fun aStudyDayStartsAtTheChosenHour() {
        assertEquals(LocalDate(2026, 3, 9), day.date(at("2026-03-10T03:59")))
        assertEquals(LocalDate(2026, 3, 10), day.date(at("2026-03-10T04:00")))
        assertEquals(at("2026-03-10T04:00"), day.start(at("2026-03-10T23:30")))
        assertEquals(at("2026-03-11T04:00"), day.end(at("2026-03-10T23:30")))
        // Just after midnight still belongs to the day before.
        assertEquals(at("2026-03-09T04:00"), day.start(at("2026-03-10T00:30")))
    }

    @Test
    fun theStudyDayAcrossAClockChangeIsAnHourShorterOrLonger() {
        // Toronto's clocks change at 2 AM on 8 March and 1 November 2026, inside the study day before.
        val hour = 3_600_000L
        assertEquals(23 * hour, day.startOf(LocalDate(2026, 3, 8)) - day.startOf(LocalDate(2026, 3, 7)))
        assertEquals(24 * hour, day.startOf(LocalDate(2026, 3, 9)) - day.startOf(LocalDate(2026, 3, 8)))
        assertEquals(25 * hour, day.startOf(LocalDate(2026, 11, 1)) - day.startOf(LocalDate(2026, 10, 31)))
        assertEquals(24 * hour, day.startOf(LocalDate(2026, 11, 2)) - day.startOf(LocalDate(2026, 11, 1)))
    }

    @Test
    fun theDayStartsAtTheChosenHourOnTheClockEvenWhenTheClocksChange() {
        assertEquals(at("2026-03-08T04:00"), day.start(at("2026-03-08T12:00")))
        assertEquals(LocalDate(2026, 3, 8), day.date(at("2026-03-08T04:30")))
        assertEquals(at("2026-11-01T04:00"), day.start(at("2026-11-01T12:00")))
        assertEquals(LocalDate(2026, 10, 31), day.date(at("2026-11-01T03:30")))
        // An hour the clocks skip starts the day at the first moment after it.
        val two = StudyDay(dayStartHour = 2, zone = zone)
        assertEquals(at("2026-03-08T03:00"), two.start(at("2026-03-08T12:00")))
        assertEquals(LocalDate(2026, 3, 7), two.date(at("2026-03-08T01:59")))
    }

    @Test
    fun aCardGivenSomeDaysComesBackOnTheStudyDayTheyName() {
        // Plain days of 24 hours, away from a change of the clocks.
        assertEquals(at("2026-03-13T12:00"), day.after(at("2026-03-10T12:00"), 3))
        // The night of 1 November has 25 hours: 24 after 4:30 on 31 October is 3:30, still 31 October's study day.
        assertEquals(at("2026-11-01T04:00"), day.after(at("2026-10-31T04:30"), 1))
        // The night of 8 March has 23 hours: 24 after 3:30 on 7 March (6 March's study day) is 4:30 on 8 March.
        assertEquals(at("2026-03-08T04:00") - 1, day.after(at("2026-03-07T03:30"), 1))
    }

    @Test
    fun everyIntervalEndsOnTheStudyDayItNames() {
        for (name in listOf("America/Toronto", "Europe/Paris", "Australia/Lord_Howe")) {
            val tz = TimeZoneContext.System.get(name)
            for (hour in listOf(0, 2, 4)) {
                val study = StudyDay(hour, tz)
                var time = LocalDateTime.parse("2026-01-01T00:10").toInstant(tz, TransitionHandler.USE_OFFSET_BEFORE).toEpochMilliseconds()
                val end = LocalDateTime.parse("2027-01-01T00:00").toInstant(tz, TransitionHandler.USE_OFFSET_BEFORE).toEpochMilliseconds()
                while (time < end) {
                    for (days in listOf(1, 2, 30)) {
                        val due = study.after(time, days)
                        assertEquals("$name $hour $time $days", study.dayNumber(time) + days, study.dayNumber(due))
                        // Fsrs reads the last interval back from the two times.
                        assertEquals("$name $hour $time $days", days, ((due - time) / 86_400_000.0).roundToInt())
                    }
                    time += 1_800_000L
                }
            }
        }
    }

    @Test
    fun everyStudyDayFollowsTheOneBefore() {
        for (name in listOf("America/Toronto", "Europe/Paris", "America/St_Johns", "Australia/Lord_Howe", "America/Santiago")) {
            for (hour in 0..23) {
                val study = StudyDay(hour, TimeZoneContext.System.get(name))
                var date = LocalDate(2026, 1, 1)
                while (date.year == 2026) {
                    val start = study.startOf(date)
                    assertEquals("$name $hour $date", date, study.date(start))
                    assertEquals("$name $hour $date", date.minus(1, DateTimeUnit.DAY), study.date(start - 1))
                    date = date.plus(1, DateTimeUnit.DAY)
                }
            }
        }
    }

    @Test
    fun midnightStartMatchesTheCalendar() {
        val midnight = StudyDay(dayStartHour = 0, zone = zone)
        assertEquals(LocalDate(2026, 6, 1), midnight.date(at("2026-06-01T00:00")))
        assertEquals(LocalDate(2026, 5, 31), midnight.date(at("2026-05-31T23:59")))
    }

    @Test
    fun quarterHoursAddUpByStudyDay() {
        val quarter = 900_000L
        fun q(text: String, count: Int, millis: Long) = DayCount(at(text) / quarter, count, millis)
        val totals = day.byDay(
            listOf(
                q("2026-03-10T03:45", 5, 1_000),
                q("2026-03-10T04:00", 2, 300),
                q("2026-03-10T22:15", 3, 700),
            ),
        )
        val before = LocalDate(2026, 3, 9).toEpochDays()
        val on = LocalDate(2026, 3, 10).toEpochDays()
        assertEquals(setOf(before, on), totals.keys)
        assertEquals(DayCount(before, 5, 1_000), totals[before])
        assertEquals(DayCount(on, 5, 1_000), totals[on])
        assertEquals(on, day.dayNumber(LocalDate(2026, 3, 10)))
    }
}
