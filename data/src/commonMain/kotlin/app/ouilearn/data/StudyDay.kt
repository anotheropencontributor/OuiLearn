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
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

private const val QUARTER_MS = 900_000L
private const val DAY_MS = 86_400_000L

/**
 * The learner's study day, which starts at [dayStartHour] o'clock rather than at midnight, so a
 * review at 1 AM counts for the evening before. Times are milliseconds since 1970.
 *
 * The hour is read on the clock, so on the night the clocks change the day still starts at 4 AM,
 * not an hour early or late: the study day around the change is 23 or 25 hours long instead.
 */
class StudyDay(dayStartHour: Int, private val zone: TimeZone = currentZone()) {
    private val hour = dayStartHour.coerceIn(0, 23)

    fun date(time: Long): LocalDate {
        val local = Instant.fromEpochMilliseconds(time).toLocalDateTime(zone)
        return if (local.hour < hour) local.date.minus(1, DateTimeUnit.DAY) else local.date
    }

    fun start(time: Long): Long = startOf(date(time))

    fun end(time: Long): Long = startOf(date(time).plus(1, DateTimeUnit.DAY))

    /**
     * [days] days of 24 hours after [time], kept inside the study day [days] after [time]'s. A day of
     * 23 or 25 hours, when the clocks change, would otherwise put a card reviewed in the hour after the
     * day starts back in the day it was reviewed, or one reviewed just before a day later.
     */
    fun after(time: Long, days: Int): Long {
        val target = date(time).plus(days, DateTimeUnit.DAY)
        val start = startOf(target)
        return (time + days * DAY_MS).coerceIn(start, startOf(target.plus(1, DateTimeUnit.DAY)) - 1)
    }

    /** When [date]'s study day starts. An hour the clocks skip starts it at the first moment after. */
    fun startOf(date: LocalDate): Long = LocalDateTime(date, LocalTime(hour, 0)).toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE).toEpochMilliseconds()

    /** Adds up quarter-hour review counts by study day, keyed by epoch day. */
    fun byDay(quarters: List<DayCount>): Map<Long, DayCount> =
        quarters.groupBy { dayNumber(date(it.day * QUARTER_MS)) }
            .mapValues { (day, rows) -> DayCount(day, rows.sumOf { it.count }, rows.sumOf { it.millis }) }

    fun dayNumber(date: LocalDate): Long = date.toEpochDays()

    /** The day number (days since 1970-01-01) of the study day [time] falls in. */
    fun dayNumber(time: Long): Long = dayNumber(date(time))
}

/**
 * The current study day and when it started, again each time a new one starts. The day is worked
 * out in the time zone the device is in at each check, so it follows a learner who travels.
 *
 * A delay stops counting while the phone sleeps, so this looks at the clock every minute, and each
 * time [looks] says so, for a learner who opens the app in the morning and would see yesterday.
 */
internal fun studyDays(dayStartHour: Int, clock: () -> Long, looks: Flow<Unit> = emptyFlow()): Flow<Pair<Long, Long>> =
    merge(looks, everyMinute).map {
        val day = StudyDay(dayStartHour)
        val now = clock()
        // Both: across the date line another day can begin at the same moment, as in Samoa and American Samoa.
        day.dayNumber(now) to day.start(now)
    }.distinctUntilChanged()

internal val everyMinute: Flow<Unit> = flow {
    while (true) {
        emit(Unit)
        delay(CHECK_MS)
    }
}

private const val CHECK_MS = 60_000L
