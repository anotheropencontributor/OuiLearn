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

import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.toLocalDateTime

/** The progress there was before a restore, saved at [madeAt], with the number of [words] started by then. */
data class RestoreCopy(val madeAt: Long, val words: Int) {
    internal val file: String get() = "${RestoreCopies.PREFIX}$madeAt-$words${RestoreCopies.EXTENSION}"
}

/** The progress here couldn't be saved before a restore, which therefore didn't begin. Nothing was changed. */
class CopyNotSavedException(cause: Throwable? = null) : Exception(cause)

/**
 * The copies of progress that the app makes by itself before a restore replaces it. They are ordinary backup
 * files without a password, in the [folder] for what stays on this device, beside the database they come from.
 * Their names say all that the list of them shows, so none has to be read for it.
 */
class RestoreCopies(private val folder: String) {
    private val _all = MutableStateFlow(read())

    /** The copies there are, the newest first. */
    val all: StateFlow<List<RestoreCopy>> = _all.asStateFlow()

    internal fun save(words: Int, bytes: ByteArray): RestoreCopy {
        // What a copy that was cut short left behind.
        filesIn(folder).filter { it.startsWith(PREFIX) && !it.endsWith(EXTENSION) }.forEach { deleteFile("$folder/$it") }
        val copy = RestoreCopy(nowMillis(), words)
        writeFile(path(copy), bytes)
        _all.value = read()
        return copy
    }

    internal fun open(copy: RestoreCopy): ByteArray = readFile(path(copy))

    internal fun delete(copy: RestoreCopy) {
        deleteFile(path(copy))
        _all.value = read()
    }

    /**
     * Leaves [KEEP] copies, among them the one just [made], whatever the clock says. Someone who looks for the
     * right one among several backups makes a copy with each, and the first of that day has what they were
     * studying with. So the others of a day go before it.
     */
    internal fun thin(made: RestoreCopy?) {
        while (_all.value.size > KEEP) {
            val oldestFirst = _all.value.reversed()
            val firsts = oldestFirst.distinctBy { it.day }
            val others = oldestFirst.filter { it != made }
            val before = _all.value.size
            delete(others.firstOrNull { it !in firsts } ?: others.first())
            // One that the system won't delete stays until the next restore.
            if (_all.value.size == before) return
        }
    }

    /** Deletes them all, for a learner who erases everything. */
    internal fun clear() {
        filesIn(folder).filter { it.startsWith(PREFIX) }.forEach { deleteFile("$folder/$it") }
        _all.value = read()
    }

    private fun path(copy: RestoreCopy) = "$folder/${copy.file}"

    private fun read(): List<RestoreCopy> = filesIn(folder).mapNotNull(::copyIn).sortedByDescending { it.madeAt }

    private fun copyIn(name: String): RestoreCopy? {
        if (!name.startsWith(PREFIX) || !name.endsWith(EXTENSION)) return null
        val said = name.removePrefix(PREFIX).removeSuffix(EXTENSION).split('-')
        return RestoreCopy(said.first().toLongOrNull() ?: return null, said.last().toIntOrNull() ?: return null).takeIf { it.file == name }
    }

    private val RestoreCopy.day get() = Instant.fromEpochMilliseconds(madeAt).toLocalDateTime(currentZone()).date

    companion object {
        /** How many copies stay. */
        const val KEEP = 5
        internal const val PREFIX = "ouilearn-before-restore-"
        internal const val EXTENSION = ".ouilearn"
    }
}
