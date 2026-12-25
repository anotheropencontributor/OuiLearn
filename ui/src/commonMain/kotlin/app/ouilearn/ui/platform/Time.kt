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

import app.ouilearn.data.appClock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** The time now, in milliseconds since 1970, as the database keeps it. */
fun nowMillis(): Long = appClock.now().toEpochMilliseconds()

/** Today's date on this device's calendar, such as 2026-12-14, for file names. */
fun today(): LocalDate = appClock.todayIn(TimeZone.currentSystemDefault())
