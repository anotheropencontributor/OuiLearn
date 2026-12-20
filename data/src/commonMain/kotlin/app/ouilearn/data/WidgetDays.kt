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

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus

/**
 * The Today widget's numbers for a system that shows a widget from what the app last told it, as
 * iOS does: today's, and the coming days' as they will stand if the app isn't opened before then.
 * The widget turns to the next day's numbers by itself when that study day starts.
 */
object WidgetDays {
    /** Today and the days after it. A learner away for longer keeps seeing the last of them. */
    const val DAYS = 7

    /**
     * A study day from [from] on: [due] cards to review and [fresh] new ones, [reviewed] of the
     * [goal] done, and the streak as it stands that day.
     */
    data class Day(val from: Long, val due: Int, val fresh: Int, val reviewed: Int, val goal: Int, val goalMet: Boolean, val streak: Int) {
        val left: Int get() = due + fresh
        val fraction: Double get() = reviewed.coerceIn(0, goal).toDouble() / goal
    }

    /** When the study day of [now] and each of the following ones starts. */
    fun starts(now: Long, dayStartHour: Int, zone: TimeZone = TimeZone.currentSystemDefault()): List<Long> {
        val studyDay = StudyDay(dayStartHour, zone)
        val today = studyDay.date(now)
        return (0 until DAYS).map { studyDay.startOf(today.plus(it, DateTimeUnit.DAY)) }
    }

    /** Today, as the Today screen and Android's widget count it. */
    fun today(from: Long, settings: Settings, progress: TodayProgress): Day = Day(
        from = from,
        due = progress.dueNow,
        fresh = progress.newAvailable,
        reviewed = progress.reviewedToday,
        goal = settings.dailyGoal.coerceAtLeast(1),
        goalMet = progress.streak.goalMetToday,
        streak = progress.streak.current,
    )

    /**
     * The day [ahead] days after today, with nothing studied in between: the cards due by its end
     * ([dueThen]), a day's new cards while any are left, and a streak that lasts one more day if
     * today's goal was met and is over after that.
     */
    fun later(ahead: Int, from: Long, settings: Settings, progress: TodayProgress, dueThen: Int): Day = Day(
        from = from,
        due = dueThen,
        fresh = minOf(settings.newPerDay, progress.newAvailable + progress.newBeyond).coerceAtLeast(0),
        reviewed = 0,
        goal = settings.dailyGoal.coerceAtLeast(1),
        goalMet = false,
        streak = if (ahead == 1 && progress.streak.goalMetToday) progress.streak.current else 0,
    )
}
