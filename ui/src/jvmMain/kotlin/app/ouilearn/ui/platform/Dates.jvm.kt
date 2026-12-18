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
import androidx.compose.ui.platform.LocalLocale
import java.text.NumberFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Date
import java.util.Locale
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

@Composable
actual fun dayName(day: DayOfWeek, style: DayNameStyle): String {
    val text = when (style) {
        DayNameStyle.Full -> TextStyle.FULL
        DayNameStyle.Short -> TextStyle.SHORT
        DayNameStyle.Narrow -> TextStyle.NARROW
    }
    return java.time.DayOfWeek.of(day.isoDayNumber).getDisplayName(text, locale())
}

@Composable
actual fun weekStart(): DayOfWeek = DayOfWeek(WeekFields.of(locale()).firstDayOfWeek.value)

@Composable
actual fun rememberDateFormatter(style: DateStyle): (LocalDate) -> String {
    val locale = locale()
    return remember(style, locale) {
        val formatter = when (style) {
            DateStyle.DayMonth -> DateTimeFormatter.ofPattern("MMM d", locale)
            DateStyle.WeekdayDayMonth -> DateTimeFormatter.ofPattern("EEE, MMM d", locale)
            DateStyle.MonthYear -> DateTimeFormatter.ofPattern("LLLL yyyy", locale)
            DateStyle.Medium -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        }
        val format: (LocalDate) -> String = { date -> java.time.LocalDate.ofEpochDay(date.toEpochDays()).format(formatter) }
        val titled: (LocalDate) -> String = { date -> format(date).replaceFirstChar { it.titlecase(locale) } }
        if (style == DateStyle.MonthYear) titled else format
    }
}

@Composable
actual fun is24HourClock(): Boolean = true

@Composable
actual fun rememberTimeFormatter(is24Hour: Boolean): (minutes: Int) -> String {
    val locale = locale()
    return remember(is24Hour, locale) {
        val format = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale)
        val write: (Int) -> String = { minutes -> LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59)).format(format) }
        write
    }
}

@Composable
actual fun percent(fraction: Double): String = NumberFormat.getPercentInstance().format(fraction)

actual fun dueDate(millis: Long): String = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(Date(millis))

/** The locale the interface is shown in, as Java's formatters take it. */
@Composable
private fun locale(): Locale = Locale.forLanguageTag(LocalLocale.current.toLanguageTag())
