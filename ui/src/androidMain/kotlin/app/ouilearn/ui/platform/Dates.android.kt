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

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.ouilearn.ui.components.interfaceLocale
import java.text.NumberFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

@Composable
private fun locale(): Locale = interfaceLocale().platformLocale

@Composable
actual fun dayName(day: DayOfWeek, style: DayNameStyle): String {
    val locale = locale()
    val text = when (style) {
        DayNameStyle.Full -> TextStyle.FULL
        DayNameStyle.Short -> TextStyle.SHORT
        DayNameStyle.Narrow -> TextStyle.NARROW
    }
    return remember(day, text, locale) { java.time.DayOfWeek.of(day.isoDayNumber).getDisplayName(text, locale) }
}

@Composable
actual fun weekStart(): DayOfWeek {
    val locale = locale()
    return remember(locale) { DayOfWeek(WeekFields.of(locale).firstDayOfWeek.value) }
}

@Composable
internal actual fun rememberDatePattern(style: DateStyle): (LocalDate) -> String {
    val locale = locale()
    return remember(style, locale) { javaFormatter(style, locale) }
}

internal fun javaFormatter(style: DateStyle, locale: Locale): (LocalDate) -> String {
    val formatter = when (style) {
        // The day and month in the locale's own order: "Dec 21" in the US, « 21 déc. » in French.
        DateStyle.DayMonth -> DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale)
        DateStyle.DayFullMonth -> DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMMd"), locale)
        DateStyle.WeekdayDayMonth -> DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEMMMd"), locale)
        DateStyle.FullDay -> DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd"), locale)
        DateStyle.MonthYear -> DateTimeFormatter.ofPattern("LLLL yyyy", locale)
        DateStyle.Medium -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    }
    return if (style == DateStyle.MonthYear) {
        { date -> java.time.LocalDate.ofEpochDay(date.toEpochDays()).format(formatter).replaceFirstChar { it.titlecase(locale) } }
    } else {
        { date -> java.time.LocalDate.ofEpochDay(date.toEpochDays()).format(formatter) }
    }
}

@Composable
internal actual fun deviceIs24HourClock(): Boolean = DateFormat.is24HourFormat(LocalContext.current)

@Composable
internal actual fun rememberTimePattern(is24Hour: Boolean): (minutes: Int) -> String {
    val locale = locale()
    return remember(is24Hour, locale) {
        // Android's own pattern for the locale, so the clock follows the 24-hour setting rather
        // than the locale's AM/PM default.
        val format = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm"), locale)
        val write: (Int) -> String = { minutes -> LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59)).format(format) }
        write
    }
}

@Composable
actual fun percent(fraction: Double): String = NumberFormat.getPercentInstance().format(fraction)

