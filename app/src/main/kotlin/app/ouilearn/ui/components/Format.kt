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

package app.ouilearn.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.ouilearn.R
import kotlin.math.roundToInt
import kotlin.time.Duration

@Composable
fun formatInterval(interval: Duration): String {
    val minutes = interval.inWholeMinutes
    return when {
        minutes < 60 -> stringResource(R.string.interval_minutes, minutes.coerceAtLeast(1))
        minutes < 60 * 24 -> stringResource(R.string.interval_hours, (minutes / 60.0).roundToInt())
        interval.inWholeDays < 31 -> stringResource(R.string.interval_days, interval.inWholeDays)
        interval.inWholeDays < 365 -> stringResource(R.string.interval_months, (interval.inWholeDays / 30.4).roundToInt())
        else -> stringResource(R.string.interval_years, interval.inWholeDays / 365.0)
    }
}
