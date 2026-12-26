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

/**
 * The free space the app asks for when it can't open, in megabytes. An update from before 1.1.0 needs
 * nearly all of it, an update of the words about half, and opening alone far less.
 */
const val SPACE_NEEDED_MB = 20

/** The same for a first start, which writes all the words. That takes about 34 MB while it runs. */
const val FIRST_SPACE_NEEDED_MB = 40

/** With less free space than this, an error from the storage is put down to a full device. */
private const val ALMOST_FULL_BYTES = 10_000_000L

/**
 * Returns what [open] makes of the learner's data, or null when the device is too full to open it.
 * Nothing is lost then, and the same call works once there is room. Any other failure is thrown.
 * [freeSpace] is the room left where the data is, in bytes.
 *
 * On a [first] start null also says that the words won't fit. With room for some of them, the learner
 * would otherwise begin with those and never hear that the rest is missing.
 */
fun <T : Any> openUnlessFull(freeSpace: () -> Long, first: Boolean = false, open: () -> T): T? {
    // A place that can't tell its free space says 0, and may have plenty.
    if (first && freeSpace() in 1 until FIRST_SPACE_NEEDED_MB * 1_000_000L) return null
    return try {
        open()
    } catch (e: Exception) {
        if (!isDeviceFull(e, freeSpace())) throw e
        null
    }
}

/**
 * Whether [e] comes from a full device. SQLite has an error for that, but reports an input or output
 * error when there isn't even room for the small file it shares its log through, and can hide the
 * error behind that of a rollback. The [freeSpace] in bytes decides about those.
 */
fun isDeviceFull(e: Throwable, freeSpace: Long): Boolean =
    ProgressWriter.isFull(e) || (freeSpace < ALMOST_FULL_BYTES && ProgressWriter.isStorageFailure(e))
