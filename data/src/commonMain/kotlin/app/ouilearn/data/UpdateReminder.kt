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

package app.ouilearn.data

import kotlinx.datetime.LocalDate
import kotlinx.datetime.monthsUntil

/**
 * How long this device has had the same version, for a copy that no store updates. The app can't look for
 * a newer one, so Today says it once a month instead. The days are kept on this device only.
 *
 * They count from the day this [version] was first opened: a build that anyone can make again has no date in it.
 */
class UpdateReminder(private val prefs: KeyValueStore, private val version: String) {
    /** The months to tell the learner on [today], or null while it isn't time. To call on every visit, as the first one starts the count. */
    fun due(today: LocalDate = LocalDate.fromEpochDays(todayEpochDay())): Int? {
        // The clock is wrong, and will be put right.
        if (today < FIRST_DAY) return null
        val since = day(KEY_SINCE)
        // A day before the first one, or one still to come, is from such a clock too, so the count starts again.
        if (since == null || since !in FIRST_DAY..today || prefs.string(KEY_VERSION) != version) {
            prefs.edit {
                putString(KEY_VERSION, version)
                putString(KEY_SINCE, today.toString())
                remove(KEY_SAID)
            }
            return null
        }
        val said = day(KEY_SAID)
        if (said != null && said > today) {
            said(today)
            return null
        }
        if (said != null && said.monthsUntil(today) < 1) return null
        return since.monthsUntil(today).takeIf { it >= 1 }
    }

    /** Whether it has been [due] for a month already, for a learner who never studies cards and would otherwise not see it. */
    fun isLate(today: LocalDate = LocalDate.fromEpochDays(todayEpochDay())): Boolean =
        (day(KEY_SAID) ?: day(KEY_SINCE))?.let { it.monthsUntil(today) >= 2 } == true

    /** To call once the learner sees it, whatever they then press. */
    fun said(today: LocalDate = LocalDate.fromEpochDays(todayEpochDay())) = prefs.edit { putString(KEY_SAID, today.toString()) }

    fun clear() = prefs.edit { clear() }

    private fun day(key: String): LocalDate? = prefs.string(key)?.let(LocalDate.Formats.ISO::parseOrNull)

    companion object {
        /** Stored, so these must never change. */
        const val KEY_VERSION = "version"
        const val KEY_SINCE = "since"
        const val KEY_SAID = "said"

        /** The first version to count is 2.3.0, which wasn't finished yet on this day. */
        private val FIRST_DAY = LocalDate(2026, 12, 30)
    }
}
