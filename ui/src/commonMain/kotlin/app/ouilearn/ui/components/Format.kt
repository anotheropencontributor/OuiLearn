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

package app.ouilearn.ui.components

import androidx.compose.runtime.Composable
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.interval_days
import app.ouilearn.ui.res.interval_hours
import app.ouilearn.ui.res.interval_minutes
import app.ouilearn.ui.res.interval_months
import app.ouilearn.ui.res.interval_spoken_days
import app.ouilearn.ui.res.interval_spoken_hours
import app.ouilearn.ui.res.interval_spoken_minutes
import app.ouilearn.ui.res.interval_spoken_months
import app.ouilearn.ui.res.interval_spoken_years
import app.ouilearn.ui.res.interval_years
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.time.Duration
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun formatInterval(interval: Duration): String {
    val minutes = interval.inWholeMinutes
    return when {
        minutes < 60 -> stringResource(Res.string.interval_minutes, minutes.coerceAtLeast(1))
        minutes < 60 * 24 -> stringResource(Res.string.interval_hours, (minutes / 60.0).roundToInt())
        interval.inWholeDays < 31 -> stringResource(Res.string.interval_days, interval.inWholeDays)
        interval.inWholeDays < 365 -> stringResource(Res.string.interval_months, (interval.inWholeDays / 30.4).roundToInt())
        else -> {
            val years = interval.inWholeDays / 365.0
            // The whole years pick the form: French keeps the singular below two (« 1,5 an », « 2,5 ans »).
            pluralStringResource(Res.plurals.interval_years, ((years * 10).roundToLong() / 10).toInt(), oneDecimal(years))
        }
    }
}

/**
 * [interval] in words, for a screen reader, which reads [formatInterval]'s "3 d" letter by letter.
 * It rounds the same way, so the words say what the button shows.
 */
@Composable
fun spokenInterval(interval: Duration): String {
    val minutes = interval.inWholeMinutes
    return when {
        minutes < 60 -> minutes.coerceAtLeast(1).toInt().let { pluralStringResource(Res.plurals.interval_spoken_minutes, it, it) }
        minutes < 60 * 24 -> (minutes / 60.0).roundToInt().let { pluralStringResource(Res.plurals.interval_spoken_hours, it, it) }
        interval.inWholeDays < 31 -> interval.inWholeDays.toInt().let { pluralStringResource(Res.plurals.interval_spoken_days, it, it) }
        interval.inWholeDays < 365 -> (interval.inWholeDays / 30.4).roundToInt().let { pluralStringResource(Res.plurals.interval_spoken_months, it, it) }
        else -> {
            val years = interval.inWholeDays / 365.0
            pluralStringResource(Res.plurals.interval_spoken_years, ((years * 10).roundToLong() / 10).toInt(), oneDecimal(years))
        }
    }
}

/** [value] with one decimal, written with the decimal comma in French ("1,5") and a point otherwise. */
@Composable
private fun oneDecimal(value: Double): String = oneDecimal(value, interfaceLocale().language == "fr")

/** [value] with one decimal: "1,5" when [french], "1.5" otherwise. */
fun oneDecimal(value: Double, french: Boolean): String {
    val tenths = (value * 10).roundToLong()
    return "${tenths / 10}${if (french) "," else "."}${tenths % 10}"
}

/** How fast a voice reads, 1 being normal: "0.8×", « 0,8× ». */
fun speedLabel(speed: Float, french: Boolean): String = oneDecimal(speed.toDouble(), french) + "×"

/** A count with its thousands set apart, as the interface language writes them: "1,714", « 1 714 ». */
@Composable
fun grouped(count: Int): String = grouped(count, interfaceLocale().language == "fr")

/** [count] in groups of three digits: a comma between them, or a narrow no-break space when [french]. */
fun grouped(count: Int, french: Boolean): String {
    val digits = kotlin.math.abs(count.toLong()).toString()
    val text = digits.reversed().chunked(3).joinToString(if (french) "\u202F" else ",").reversed()
    return if (count < 0) "-$text" else text
}
