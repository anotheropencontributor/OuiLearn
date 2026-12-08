/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.data

import app.ouilearn.data.db.DayCount
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val QUARTER_MS = 900_000L

class StudyDay(private val dayStartHour: Int, private val zone: ZoneId = ZoneId.systemDefault()) {

    fun date(time: Long): LocalDate =
        Instant.ofEpochMilli(time).atZone(zone).minusHours(dayStartHour.toLong()).toLocalDate()

    fun start(time: Long): Long = startOf(date(time))

    fun end(time: Long): Long = startOf(date(time).plusDays(1))

    fun startOf(date: LocalDate): Long = date.atStartOfDay(zone).plusHours(dayStartHour.toLong()).toInstant().toEpochMilli()

    /** Adds up quarter-hour review counts by study day, keyed by epoch day. */
    fun byDay(quarters: List<DayCount>): Map<Long, DayCount> =
        quarters.groupBy { date(it.day * QUARTER_MS).toEpochDay() }
            .mapValues { (day, rows) -> DayCount(day, rows.sumOf { it.count }, rows.sumOf { it.millis }) }

    fun dayNumber(date: LocalDate): Long = date.toEpochDay()
}
