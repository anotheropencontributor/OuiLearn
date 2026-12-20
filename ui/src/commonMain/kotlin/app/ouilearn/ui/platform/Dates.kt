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

import androidx.compose.runtime.Composable
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/** How long a weekday's name is: "Monday", "Mon" or "M" in English. */
enum class DayNameStyle { Full, Short, Narrow }

/** The ways the screens write a date, each in the interface language. */
enum class DateStyle {
    /** "Dec 14": chart labels. */
    DayMonth,

    /** "Sun, Dec 14": the calendar's selected day. */
    WeekdayDayMonth,

    /** "December 2026", with a capital letter: the calendar's title. */
    MonthYear,

    /** The system's medium date, such as "Dec 14, 2026". */
    Medium,
}

/** [day]'s name in the interface language. */
@Composable
expect fun dayName(day: DayOfWeek, style: DayNameStyle): String

/** The day a week starts on in the interface language's country (Monday in France, Sunday in Canada). */
@Composable
expect fun weekStart(): DayOfWeek

/** Writes dates in [style]; remembered, so lists can use it for every row. */
@Composable
expect fun rememberDateFormatter(style: DateStyle): (LocalDate) -> String

/** True when the device shows times on a 24-hour clock. */
@Composable
expect fun is24HourClock(): Boolean

/**
 * Writes a time of day, given in minutes after midnight, on the clock [is24Hour] asks for ("7:30 PM"
 * or "19:30"); remembered, so a slider's label can use it.
 */
@Composable
expect fun rememberTimeFormatter(is24Hour: Boolean): (minutes: Int) -> String

/** A time of day, [minutes] after midnight, on the clock [is24Hour] asks for. */
@Composable
fun timeOfDay(minutes: Int, is24Hour: Boolean = is24HourClock()): String = rememberTimeFormatter(is24Hour)(minutes)

/** [fraction] (0.85) as a percentage in the interface language ("85%", "85 %"). */
@Composable
expect fun percent(fraction: Double): String

/** The date of [millis] in the device's time zone, in the system's medium style: a card's next review. */
expect fun dueDate(millis: Long): String
