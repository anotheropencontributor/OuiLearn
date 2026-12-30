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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.ouilearn.ui.components.interfaceLocale
import java.text.NumberFormat
import java.time.LocalTime
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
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
internal actual fun rememberDatePattern(style: DateStyle): (LocalDate) -> String {
    val locale = locale()
    return remember(style, locale) { dateFormatter(style, locale) }
}

internal fun dateFormatter(style: DateStyle, locale: Locale): (LocalDate) -> String {
    val formatter = when (style) {
        DateStyle.DayMonth -> DateTimeFormatter.ofPattern(dayMonthPattern(locale), locale)
        DateStyle.DayFullMonth -> DateTimeFormatter.ofPattern(dayMonthPattern(locale, "MMMM"), locale)
        DateStyle.WeekdayDayMonth ->
            DateTimeFormatter.ofPattern((if (locale.language == "fr") "EEE " else "EEE, ") + dayMonthPattern(locale), locale)
        DateStyle.FullDay -> {
            val pattern = dayMonthPattern(locale, "MMMM")
            DateTimeFormatter.ofPattern((if (pattern.startsWith("d")) "EEEE " else "EEEE, ") + pattern, locale)
        }
        DateStyle.MonthYear -> DateTimeFormatter.ofPattern("LLLL yyyy", locale)
        DateStyle.Medium -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    }
    val format: (LocalDate) -> String = { date -> java.time.LocalDate.ofEpochDay(date.toEpochDays()).format(formatter) }
    val titled: (LocalDate) -> String = { date -> format(date).replaceFirstChar { it.titlecase(locale) } }
    return if (style == DateStyle.MonthYear) titled else format
}

/**
 * The day and month in the locale's own order, "Dec 21" in the US and « 21 déc. » in French, taken
 * from its full date. `DateTimeFormatter.ofLocalizedPattern` does this from Java 19, and the build takes 17.
 */
private fun dayMonthPattern(locale: Locale, month: String = "MMM"): String {
    val full = DateTimeFormatterBuilder.getLocalizedDateTimePattern(FormatStyle.MEDIUM, null, IsoChronology.INSTANCE, locale)
    return if (full.indexOf('d') < full.indexOf('M')) "d $month" else "$month d"
}

/**
 * The computer's own choice of a 12- or 24-hour clock, which the desktop app reads from the system
 * (`SystemClockFormat`), and else the clock of its region. The app sets Java's default locale to the
 * interface language, so the region is the one Java found at start, left in the system properties.
 */
@Composable
internal actual fun deviceIs24HourClock(): Boolean {
    val region = remember { !usesTwelveHourClock(systemFormatLocale()) }
    return SystemClock.twentyFourHour ?: region
}

/** The 12- or 24-hour clock the computer is set to, when the desktop app could read it; null goes by the region. */
object SystemClock {
    var twentyFourHour: Boolean? by mutableStateOf(null)
}

@Composable
internal actual fun rememberTimePattern(is24Hour: Boolean): (minutes: Int) -> String {
    val locale = locale()
    return remember(is24Hour, locale) {
        val format = DateTimeFormatter.ofPattern(timePattern(locale, is24Hour), locale)
        val write: (Int) -> String = { minutes -> LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59)).format(format) }
        write
    }
}

/**
 * The region the system formats times for, such as en-GB for English in Britain. On Linux that is
 * the locale for times, which KDE Plasma's region settings set apart from the language; Java reads
 * only the language's.
 */
internal fun systemFormatLocale(
    os: String = System.getProperty("os.name").orEmpty(),
    env: (String) -> String? = System::getenv,
): Locale {
    if (os == "Linux") posixTimeLocale(env)?.let { return it }
    val language = System.getProperty("user.language.format") ?: System.getProperty("user.language").orEmpty()
    val country = System.getProperty("user.country.format") ?: System.getProperty("user.country").orEmpty()
    return Locale.forLanguageTag(listOf(language, country).filter { it.isNotEmpty() }.joinToString("-"))
}

/** `en_GB.UTF-8` from LC_ALL, LC_TIME, or LANG, whichever comes first, as the system itself takes them; null for C. */
internal fun posixTimeLocale(env: (String) -> String?): Locale? {
    val value = listOf("LC_ALL", "LC_TIME", "LANG").firstNotNullOfOrNull { name -> env(name)?.takeIf { it.isNotBlank() } } ?: return null
    val parts = value.substringBefore('.').substringBefore('@').split('_')
    if (parts[0] == "C" || parts[0] == "POSIX") return null
    return runCatching { Locale.Builder().setLanguage(parts[0]).setRegion(parts.getOrElse(1) { "" }).build() }.getOrNull()
}

/** Whether [locale] writes the time of day with AM and PM: "7:30 PM" in the US, "19:30" in Britain. */
internal fun usesTwelveHourClock(locale: Locale): Boolean =
    shortTimePattern(locale).replace(QUOTED, "").any { it == 'h' || it == 'K' }

/**
 * The interface language's own way of writing a time on the clock asked for ("19 h 30" in Québec),
 * or a plain one when that language uses the other clock.
 */
internal fun timePattern(locale: Locale, is24Hour: Boolean): String {
    val own = shortTimePattern(locale)
    return if (usesTwelveHourClock(locale) != is24Hour) own else if (is24Hour) "HH:mm" else "h:mm a"
}

private fun shortTimePattern(locale: Locale): String =
    DateTimeFormatterBuilder.getLocalizedDateTimePattern(null, FormatStyle.SHORT, IsoChronology.INSTANCE, locale)

private val QUOTED = Regex("'[^']*'")

@Composable
actual fun percent(fraction: Double): String = NumberFormat.getPercentInstance().format(fraction)

/** The locale the interface is shown in, as Java's formatters take it. */
@Composable
private fun locale(): Locale = Locale.forLanguageTag(interfaceLocale().toLanguageTag())
