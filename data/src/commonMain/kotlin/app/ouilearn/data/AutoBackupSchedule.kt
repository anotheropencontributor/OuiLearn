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

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** The rules of the daily automatic backup that the screens show: how many it keeps, and when it is late. */
object AutoBackupSchedule {
    /** How many daily backups the folder keeps; older ones are deleted. */
    const val KEEP = 7

    private const val PREFIX = "ouilearn-auto-"
    private const val EXTENSION = ".ouilearn"

    /** The name of the automatic backup made on [day]: `ouilearn-auto-2026-12-16.ouilearn`. */
    fun fileName(day: LocalDate): String = "$PREFIX$day$EXTENSION"

    /** Whether a file in the folder is one of the automatic backups, going by its name. */
    fun isBackup(name: String): Boolean = name.startsWith(PREFIX) && name.endsWith(EXTENSION)

    /** The automatic backups in a folder listing beyond the newest [KEEP], oldest first; other files are never touched. */
    fun outdated(names: List<String>, today: LocalDate = LocalDate.fromEpochDays(todayEpochDay())): List<String> =
        outdated(names, today) { it }

    /**
     * The same for [files] that each have a [name]. One dated after tomorrow was made while the clock
     * was set ahead, here or on another device that shares the folder. It counts as older than the
     * rest: seven of them would otherwise push out each new backup as soon as it was written. One
     * dated tomorrow can come from a time zone further east.
     */
    fun <T> outdated(files: List<T>, today: LocalDate, name: (T) -> String): List<T> {
        val tomorrow = today.plus(1, DateTimeUnit.DAY).toString()
        fun ahead(file: T) = name(file).removePrefix(PREFIX).take(tomorrow.length) > tomorrow
        return files.filter { isBackup(name(it)) }
            .sortedWith(compareBy<T> { !ahead(it) }.thenBy { name(it) })
            .dropLast(KEEP)
    }

    /**
     * Whether a daily job due at [next] was scheduled while the clock was set ahead. Such a job is
     * never more than a day away, or 25 hours when the clocks change, and would otherwise wait until
     * the date the clock once showed.
     */
    fun isStranded(next: Long, now: Long): Boolean = next - now > 25 * 60 * 60 * 1000L + 60 * 1000L

    /**
     * Days since the last automatic backup, when that is more than two: a daily run that waits for
     * a charged battery can slip a day, but not three.
     */
    fun daysLate(lastBackup: Long, now: Long = nowMillis()): Int {
        val days = ((now - lastBackup) / (24 * 60 * 60 * 1000L)).toInt()
        return if (days > 2) days else 0
    }
}
