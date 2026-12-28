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

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.toInstant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetDaysTest {
    private val zone = TimeZoneContext.System.get("America/Toronto")

    private fun at(text: String): Long = LocalDateTime.parse(text).toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE).toEpochMilliseconds()

    private fun progress(reviewed: Int = 0, due: Int = 0, fresh: Int = 0, beyond: Int = 0, streak: Streak = Streak(0, 0, false)) =
        TodayProgress(reviewedToday = reviewed, dueNow = due, newAvailable = fresh, newToday = 0, streak = streak, newBeyond = beyond)

    private fun due(count: Int) = Due(count, held = 0, behind = false)

    @Test
    fun theDaysStartAtTheStudyDaysHour() {
        val starts = WidgetDays.starts(at("2026-12-16T02:30"), dayStartHour = 4, zone = zone)
        assertEquals(WidgetDays.DAYS, starts.size)
        // Half past two at night still belongs to the day before.
        assertEquals(at("2026-12-15T04:00"), starts.first())
        assertEquals(at("2026-12-16T04:00"), starts[1])
        assertEquals(at("2026-12-23T04:00"), starts.last())
    }

    @Test
    fun aDayStartsOnTimeAcrossAClockChange() {
        // The clocks go forward on 14 March 2027 in Toronto: that day is an hour short.
        val starts = WidgetDays.starts(at("2027-03-13T12:00"), dayStartHour = 4, zone = zone)
        assertEquals(at("2027-03-14T04:00"), starts[1])
        assertEquals(23 * 3_600_000L, starts[1] - starts[0])
    }

    @Test
    fun todayIsCountedAsTheTodayScreenCountsIt() {
        val settings = Settings(dailyGoal = 20)
        val day = WidgetDays.today(5L, settings, progress(reviewed = 5, due = 8, fresh = 4, streak = Streak(3, 9, false)))
        assertEquals(12, day.left)
        assertEquals(0.25, day.fraction, 0.0001)
        assertEquals(3, day.streak)
        assertFalse(day.goalMet)
        assertEquals(5L, day.from)
    }

    @Test
    fun theGoalBarStopsAtFull() {
        val day = WidgetDays.today(0L, Settings(dailyGoal = 10), progress(reviewed = 14, streak = Streak(1, 1, true)))
        assertEquals(1.0, day.fraction, 0.0001)
        assertTrue(day.goalMet)
    }

    @Test
    fun aLaterDayStartsWithNothingDone() {
        val settings = Settings(dailyGoal = 20, newPerDay = 10)
        val day = WidgetDays.later(1, 9L, settings, progress(reviewed = 20, due = 0, fresh = 0, beyond = 400), dueThen = due(31))
        assertEquals(31, day.due)
        assertEquals(10, day.fresh)
        assertEquals(0, day.reviewed)
        assertEquals(0.0, day.fraction, 0.0001)
        assertFalse(day.goalMet)
    }

    @Test
    fun aLaterDayHasOnlyTheNewCardsThatAreLeft() {
        val settings = Settings(newPerDay = 10)
        assertEquals(3, WidgetDays.later(1, 0L, settings, progress(fresh = 3), dueThen = due(0)).fresh)
        assertEquals(0, WidgetDays.later(1, 0L, settings, progress(), dueThen = due(0)).fresh)
        assertEquals(0, WidgetDays.later(1, 0L, Settings(newPerDay = 0), progress(beyond = 50), dueThen = due(0)).fresh)
    }

    @Test
    fun aStreakLastsOneMoreDayOnlyIfTodaysGoalWasMet() {
        val settings = Settings()
        val met = progress(streak = Streak(6, 6, true))
        val open = progress(streak = Streak(6, 6, false))
        assertEquals(6, WidgetDays.later(1, 0L, settings, met, dueThen = due(0)).streak)
        assertEquals(0, WidgetDays.later(2, 0L, settings, met, dueThen = due(0)).streak)
        assertEquals(0, WidgetDays.later(1, 0L, settings, open, dueThen = due(0)).streak)
    }
}
