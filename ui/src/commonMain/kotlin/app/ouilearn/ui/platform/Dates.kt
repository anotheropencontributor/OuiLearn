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
import androidx.compose.runtime.remember
import app.ouilearn.ui.components.interfaceLocale
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/** How long a weekday's name is: "Monday", "Mon" or "M" in English. */
enum class DayNameStyle { Full, Short, Narrow }

/** The ways the screens write a date, each in the interface language. */
enum class DateStyle {
    /** "Dec 14": chart labels. */
    DayMonth,

    /** "December 14" or "14 December", in the locale's own order: read through [rememberDayAndMonth]. */
    DayFullMonth,

    /** "Sun, Dec 14": the calendar's selected day. */
    WeekdayDayMonth,

    /** "Sunday 14 December" or "Sunday, December 14", with a capital letter: a note's name, read through [rememberFullDay]. */
    FullDay,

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

/** Writes dates in [style] by the platform's own patterns, none of which has « 1er » for the first of a month in French. */
@Composable
internal expect fun rememberDatePattern(style: DateStyle): (LocalDate) -> String

/** Writes dates in [style], with « 1er janv. » for the first of a month in French; remembered, so lists can use it for every row. */
@Composable
fun rememberDateFormatter(style: DateStyle): (LocalDate) -> String {
    val write = rememberDatePattern(style)
    val french = interfaceLocale().language == "fr"
    return remember(write, french) {
        { date -> if (french && date.day == 1) write(date).replaceFirst(FIRST, "1er") else write(date) }
    }
}

/** The day, which nothing but a weekday stands before, and not the end of a year. */
private val FIRST = Regex("\\b1(?=\\s)")

/** Writes a day and its month in full, for a sentence: "14 December", "December 14", and « 1er janvier ». */
@Composable
fun rememberDayAndMonth(): (LocalDate) -> String = rememberDateFormatter(DateStyle.DayFullMonth)

/** The same with a short month, for lists: "14 Dec", and « 1er févr. ». */
@Composable
fun rememberShortDayAndMonth(): (LocalDate) -> String = rememberDateFormatter(DateStyle.DayMonth)

/** Writes a weekday with its date in full, « Vendredi 1er janvier » for the first of a month in French. */
@Composable
fun rememberFullDay(): (LocalDate) -> String {
    val write = rememberDateFormatter(DateStyle.FullDay)
    return remember(write) { { date -> write(date).replaceFirstChar { it.uppercaseChar() } } }
}

/** True when the device shows times on a 24-hour clock. */
@Composable
internal expect fun deviceIs24HourClock(): Boolean

/**
 * Whether times are written on a 24-hour clock: as the device does, but always in French, where
 * « 7:00 p.m. » is English. Many people in Québec have a computer in English and the app in French.
 */
@Composable
fun is24HourClock(): Boolean = deviceIs24HourClock() || interfaceLocale().language == "fr"

/** Writes a time of day by the platform's own patterns, which write « 07 h 00 » in Québec. */
@Composable
internal expect fun rememberTimePattern(is24Hour: Boolean): (minutes: Int) -> String

/**
 * Writes a time of day, given in minutes after midnight, on the clock [is24Hour] asks for ("7:30 PM"
 * or "19:30"); remembered, so a slider's label can use it.
 */
@Composable
fun rememberTimeFormatter(is24Hour: Boolean): (minutes: Int) -> String {
    val write = rememberTimePattern(is24Hour)
    val quebec = is24Hour && interfaceLocale().let { it.language == "fr" && it.region == "CA" }
    return if (quebec) ::quebecTime else write
}

/** « 19 h », « 7 h 30 », « 17 h 05 »: as the OQLF writes times, with spaces that don't break. */
internal fun quebecTime(minutes: Int): String {
    val hour = (minutes / 60).coerceIn(0, 23)
    val minute = (minutes % 60).coerceIn(0, 59)
    return if (minute == 0) "$hour\u00a0h" else "$hour\u00a0h\u00a0${minute.toString().padStart(2, '0')}"
}

/** A time of day, [minutes] after midnight, on the clock [is24Hour] asks for. */
@Composable
fun timeOfDay(minutes: Int, is24Hour: Boolean = is24HourClock()): String = rememberTimeFormatter(is24Hour)(minutes)

/** [fraction] (0.85) as a percentage in the interface language ("85%", "85 %"). */
@Composable
expect fun percent(fraction: Double): String
