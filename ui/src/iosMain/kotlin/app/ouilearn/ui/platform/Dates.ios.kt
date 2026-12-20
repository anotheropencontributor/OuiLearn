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
import app.ouilearn.ui.currentInterfaceTag
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterMediumStyle
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSLocale
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterPercentStyle
import platform.Foundation.NSTimeZone
import platform.Foundation.currentLocale
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeZoneForSecondsFromGMT

@Composable
actual fun dayName(day: DayOfWeek, style: DayNameStyle): String {
    val formatter = rememberFormatter()
    val names = when (style) {
        DayNameStyle.Full -> formatter.standaloneWeekdaySymbols
        DayNameStyle.Short -> formatter.shortStandaloneWeekdaySymbols
        DayNameStyle.Narrow -> formatter.veryShortStandaloneWeekdaySymbols
    }
    // Foundation's lists start on Sunday.
    return names[day.isoDayNumber % 7] as String
}

@Composable
actual fun weekStart(): DayOfWeek {
    val locale = interfaceLocale()
    return remember(locale) {
        val calendar = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)
        calendar.locale = locale
        // NSCalendar counts from Sunday (1) to Saturday (7).
        DayOfWeek((calendar.firstWeekday.toInt() + 5) % 7 + 1)
    }
}

@Composable
actual fun rememberDateFormatter(style: DateStyle): (LocalDate) -> String {
    val locale = interfaceLocale()
    return remember(style, locale) {
        val formatter = NSDateFormatter()
        formatter.locale = locale
        formatter.timeZone = UTC
        when (style) {
            DateStyle.DayMonth -> formatter.setLocalizedDateFormatFromTemplate("MMMd")
            DateStyle.WeekdayDayMonth -> formatter.setLocalizedDateFormatFromTemplate("EEEMMMd")
            DateStyle.MonthYear -> formatter.setLocalizedDateFormatFromTemplate("LLLLyyyy")
            DateStyle.Medium -> {
                formatter.dateStyle = NSDateFormatterMediumStyle
                formatter.timeStyle = NSDateFormatterNoStyle
            }
        }
        val write: (LocalDate) -> String = { date ->
            // Noon on the day, in UTC as the formatter reads it, so no time zone moves it to another day.
            val text = formatter.stringFromDate(NSDate.dateWithTimeIntervalSince1970(date.toEpochDays() * 86_400.0 + 43_200.0))
            if (style == DateStyle.MonthYear) text.replaceFirstChar { it.uppercaseChar() } else text
        }
        write
    }
}

@Composable
actual fun is24HourClock(): Boolean = remember {
    // The device's own clock setting: a 12-hour clock puts an AM or PM marker in the hour template.
    NSDateFormatter.dateFormatFromTemplate("j", 0uL, NSLocale.currentLocale)?.contains('a') != true
}

@Composable
actual fun rememberTimeFormatter(is24Hour: Boolean): (minutes: Int) -> String {
    val locale = interfaceLocale()
    return remember(is24Hour, locale) {
        val formatter = NSDateFormatter()
        formatter.locale = locale
        formatter.timeZone = UTC
        // The locale's own pattern for the chosen clock, as on Android, rather than its AM/PM default.
        val template = if (is24Hour) "Hm" else "hm"
        formatter.dateFormat = NSDateFormatter.dateFormatFromTemplate(template, 0uL, locale) ?: if (is24Hour) "HH:mm" else "h:mm a"
        val write: (Int) -> String = { minutes ->
            val clamped = (minutes / 60).coerceIn(0, 23) * 60 + (minutes % 60).coerceIn(0, 59)
            formatter.stringFromDate(NSDate.dateWithTimeIntervalSince1970(clamped * 60.0))
        }
        write
    }
}

@Composable
actual fun percent(fraction: Double): String {
    val locale = interfaceLocale()
    val formatter = remember(locale) {
        NSNumberFormatter().apply {
            numberStyle = NSNumberFormatterPercentStyle
            this.locale = locale
        }
    }
    return formatter.stringFromNumber(NSNumber(double = fraction)) ?: "${(fraction * 100).toInt()}%"
}

actual fun dueDate(millis: Long): String {
    val formatter = NSDateFormatter()
    formatter.locale = NSLocale(localeIdentifier = currentInterfaceTag())
    formatter.dateStyle = NSDateFormatterMediumStyle
    formatter.timeStyle = NSDateFormatterNoStyle
    return formatter.stringFromDate(NSDate.dateWithTimeIntervalSince1970(millis / 1000.0))
}

private val UTC = NSTimeZone.timeZoneForSecondsFromGMT(0)

/** The locale the interface is shown in, as Foundation's formatters take it. */
@Composable
private fun interfaceLocale(): NSLocale {
    val tag = LocalLocale.current.toLanguageTag()
    return remember(tag) { NSLocale(localeIdentifier = tag) }
}

@Composable
private fun rememberFormatter(): NSDateFormatter {
    val locale = interfaceLocale()
    return remember(locale) { NSDateFormatter().apply { this.locale = locale } }
}
