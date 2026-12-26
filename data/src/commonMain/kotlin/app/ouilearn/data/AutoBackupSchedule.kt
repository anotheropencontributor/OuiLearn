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

    private const val EXTENSION = ".ouilearn"
    private const val TAG_LENGTH = 4
    private const val TAG_SIGNS = "bcdfghjkmnpqrstvwxz23456789"

    /** How the names of the automatic backups start, those of a [beta] apart from the normal app's. Up to 2.0.1 they had no [tag]. */
    fun prefix(beta: Boolean, tag: String = ""): String = backupPrefix(beta) + (if (tag.isEmpty()) "" else "$tag-") + "auto-"

    /**
     * The name of the automatic backup made on [day], such as `ouilearn-k7qm-auto-2026-12-16.ouilearn`.
     * The [tag] tells this device's files from those of another that saves into the same folder. It
     * comes before the day because 2.0.1 and older delete every file whose name starts with `ouilearn-auto-`.
     */
    fun fileName(day: LocalDate, beta: Boolean = false, tag: String = ""): String = "${prefix(beta, tag)}$day$EXTENSION"

    /**
     * A new tag. Without vowels it can't be a word, nor the "beta" in the names of a beta's files. One that
     * starts with a digit stands [alone]: the files without a tag aren't this device's, or must stay.
     */
    fun newTag(alone: Boolean = false): String =
        (listOf(TAG_SIGNS.filter { it.isDigit() == alone }.random()) + List(TAG_LENGTH - 1) { TAG_SIGNS.random() }).joinToString("")

    /** Whether a file in the folder is an automatic backup of any device, going by its name. A beta and the normal app each see only their own. */
    fun isBackup(name: String, beta: Boolean = false): Boolean = name.endsWith(EXTENSION) &&
        (name.startsWith(prefix(beta)) || name.removePrefix(backupPrefix(beta)).let { it != name && it.take(TAG_LENGTH).all(TAG_SIGNS::contains) && it.startsWith("-auto-", TAG_LENGTH) })

    /** The automatic backups in a folder listing beyond the newest [KEEP] of the device with [tag], oldest first; other files are never touched. */
    fun outdated(
        names: List<String>,
        today: LocalDate = LocalDate.fromEpochDays(todayEpochDay()),
        beta: Boolean = false,
        tag: String = "",
    ): List<String> = outdated(names, today, beta, tag) { it }

    /**
     * The same for [files] that each have a [name]. One dated after tomorrow was made while the clock
     * was set ahead, here or on another device that shares the folder. It counts as older than the
     * rest: seven of them would otherwise push out each new backup as soon as it was written. One
     * dated tomorrow can come from a time zone further east.
     *
     * The files without a tag from before this device's first one count as its own until it has [KEEP]
     * with its tag, so they go one by one as new ones come, the last two together. Later ones are left
     * alone: a device that still has 2.0.1 makes those. Once the first ones with a tag are gone, nothing
     * tells what came before them. A tag that stands alone ([newTag]) never counts any of them.
     */
    fun <T> outdated(files: List<T>, today: LocalDate, beta: Boolean = false, tag: String = "", name: (T) -> String): List<T> {
        val tomorrow = today.plus(1, DateTimeUnit.DAY).toString()
        class Dated(val file: T, val day: String, val ahead: Boolean = day.take(tomorrow.length) > tomorrow)
        fun starting(prefix: String) = files.filter { name(it).startsWith(prefix) && name(it).endsWith(EXTENSION) }.map { Dated(it, name(it).removePrefix(prefix)) }

        val own = starting(prefix(beta, tag))
        val first = own.filterNot { it.ahead }.minOfOrNull { it.day }
        val older = if (tag.isEmpty() || tag.first().isDigit() || own.size >= KEEP) emptyList() else starting(prefix(beta)).filter { it.ahead || (first != null && it.day < first) }
        val keep = if (own.size == KEEP - 1) KEEP - 1 else KEEP
        return (own + older).sortedWith(compareBy<Dated> { !it.ahead }.thenBy { it.day }).dropLast(keep).map { it.file }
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
